"""Integration checks using a local provider stub, never a paid external AI service."""
import base64
import http.server
import json
import threading
import urllib.request
from pathlib import Path

def run_settings_checks(call, check, base, admin, citizen, volunteer):
    seen = []
    class Provider(http.server.BaseHTTPRequestHandler):
        def log_message(self, *_): pass
        def do_POST(self):
            if self.headers.get('Transfer-Encoding','').lower() == 'chunked':
                chunks = []
                while True:
                    size = int(self.rfile.readline().split(b';')[0].strip(), 16)
                    if not size:
                        self.rfile.readline()
                        break
                    chunks.append(self.rfile.read(size))
                    self.rfile.read(2)
                raw = b''.join(chunks)
            else:
                raw = self.rfile.read(int(self.headers['Content-Length']))
            payload = json.loads(raw)
            seen.append((self.headers.get('Authorization'), payload))
            response = {'animal': '猫'} if self.path == '/adapter' else {'choices':[{'message':{'content':'狗'}}]}
            if self.path == '/multi':
                response = {'choices':[{'message':{'content': '```json\n' + json.dumps({'animals':[{'animal':'猫','quantity':1},{'animal':'狗','quantity':2}]}, ensure_ascii=False) + '\n```'}}]}
            if self.path == '/empty':
                response = {'choices':[{'message':{'content':'{"animals":[]}'}}]}
            if self.path == '/invalid-count':
                response = {'choices':[{'message':{'content':'{"animals":[{"animal":"猫","quantity":0}]}'}}]}
            if self.path == '/failure':
                self.send_response(401)
                response = {'message':'secret-provider-error-DO-NOT-LEAK'}
            else:
                self.send_response(200)
            self.send_header('Content-Type', 'application/json')
            self.end_headers()
            self.wfile.write(json.dumps(response, ensure_ascii=False).encode())

    server = http.server.ThreadingHTTPServer(('127.0.0.1', 0), Provider)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    upload_url = None
    try:
        check(call('/admin/settings',token=citizen)[0]==403,'citizen cannot read integration settings')
        check(call('/admin/settings','PUT',{},volunteer)[0]==403,'volunteer cannot change integration settings')
        check(call('/admin/settings/test-ai','POST',{},citizen)[0]==403,'citizen cannot invoke admin AI test')
        initial = call('/admin/settings',token=admin)[1]
        check(initial['version']==0 and not initial['aiKeyConfigured'],'initial config is disabled with no key')
        config = dict(initial, aiEnabled=True, aiProvider='ADAPTER', aiUrl=f'http://127.0.0.1:{server.server_port}/adapter', aiKey='secret-test-key-v1', mapEnabled=True,mapKey='TEST-MAP-KEY-ONE',mapReferer='PawRescueTest',aiTimeout=8)
        status, saved=call('/admin/settings','PUT',config,admin)
        check(status==200 and saved['aiKeyConfigured'] and saved['mapKeyConfigured'],'save integration config')
        check('secret-test-key-v1' not in json.dumps(saved) and 'aiKey' not in saved and saved['aiKeyMasked']=='********','admin read masks AI secret')
        check(call('/admin/settings',token=admin)[1]['aiUrl']==config['aiUrl'],'configuration read back from storage')
        check(call('/admin/settings','PUT',config,admin)[0]==400,'stale config update rejected')
        client=call('/config/client',token=citizen)[1]
        check(client['mapKey']=='TEST-MAP-KEY-ONE' and client['mapEnabled'],'runtime map key delivered to client')
        check(not {'aiKey','aiSecret','aiUrl','aiModel'} & client.keys() and 'secret-test-key-v1' not in json.dumps(client),'client never receives server AI credentials')
        # A valid PNG to exercise the real upload/recognition route.
        png=base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Wl6P1sAAAAASUVORK5CYII=')
        boundary='rescue-settings-test-boundary'
        body=(f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="animal.png"\r\nContent-Type: image/png\r\n\r\n').encode()+png+f'\r\n--{boundary}--\r\n'.encode()
        req=urllib.request.Request(base+'/uploads',data=body,headers={'Authorization':'Bearer '+citizen,'Content-Type':'multipart/form-data; boundary='+boundary},method='POST')
        with urllib.request.urlopen(req) as r: upload_url=json.load(r)['url']
        check(bool(upload_url),'upload image for configuration test')
        result=call('/recognize','POST',{'url':upload_url},citizen)[1]
        check(result.get('animal')=='猫' and seen[-1][0]=='Bearer secret-test-key-v1','citizen recognition uses saved URL and secret')
        check('image' in seen[-1][1],'adapter receives base64 image')
        config=dict(saved,aiKey='',mapKey='',aiTimeout=9)
        status,saved=call('/admin/settings','PUT',config,admin)
        check(status==200 and saved['aiKeyConfigured'] and saved['mapKeyConfigured'],'blank fields retain keys')
        call('/admin/settings/test-ai','POST',{'url':upload_url},admin)
        check(seen[-1][0]=='Bearer secret-test-key-v1','retained key used in next request')
        config=dict(saved,aiKey='secret-test-key-v2',aiProvider='OPENAI_COMPATIBLE',aiModel='test-vision-model',aiUrl=f'http://127.0.0.1:{server.server_port}/vision',mapKey='TEST-MAP-KEY-TWO')
        status,saved=call('/admin/settings','PUT',config,admin)
        result=call('/admin/settings/test-ai','POST',{'url':upload_url},admin)[1]
        check(result.get('animal')=='狗' and seen[-1][0]=='Bearer secret-test-key-v2','provider and key changes take effect without restart')
        check(seen[-1][1]['model']=='test-vision-model' and seen[-1][1]['messages'][0]['content'][1]['image_url']['url'].startswith('data:image/png;base64,'),'vision provider receives configured model and image')
        check(call('/config/client',token=citizen)[1]['mapKey']=='TEST-MAP-KEY-TWO','runtime map key updates without build')
        for path, expected in [('multi', True), ('empty', False), ('invalid-count', False)]:
            status,saved=call('/admin/settings','PUT',dict(saved,aiUrl=f'http://127.0.0.1:{server.server_port}/{path}'),admin)
            result=call('/recognize','POST',{'url':upload_url},citizen)[1]
            check(result['available'] == expected, 'multi-animal recognition response: ' + path)
            if expected:
                check(result['animals']==[{'animal':'猫','quantity':1},{'animal':'狗','quantity':2}], 'AI preserves all species and counts')
        invalid=dict(saved,aiTimeout=100)
        check(call('/admin/settings','PUT',invalid,admin)[0]==400,'reject invalid timeout')
        check(call('/admin/settings',token=admin)[1]['version']==saved['version'],'invalid configuration does not mutate stored value')
        invalid=dict(saved,aiUrl='file:///etc/passwd')
        check(call('/admin/settings','PUT',invalid,admin)[0]==400,'reject non-HTTP AI endpoints')
        status,saved=call('/admin/settings','PUT',dict(saved,aiUrl=f'http://127.0.0.1:{server.server_port}/failure'),admin)
        result=call('/recognize','POST',{'url':upload_url},citizen)[1]
        check(result['available'] is False and 'secret-provider-error' not in json.dumps(result),'provider errors fall back without leaking response content')
        status,saved=call('/admin/settings','PUT',dict(saved,aiEnabled=False,mapEnabled=False,clearAiKey=True,clearMapKey=True),admin)
        check(status==200 and not saved['aiKeyConfigured'] and not saved['mapKeyConfigured'],'explicit clear removes both keys')
        before=len(seen)
        check(call('/recognize','POST',{'url':upload_url},citizen)[1]['available'] is False and len(seen)==before,'disabled AI does not contact provider')
        check(call('/config/client',token=citizen)[1]['mapKey']=='','disabled map key not delivered')
    finally:
        server.shutdown()
        server.server_close()
        if upload_url:
            path=Path(__file__).resolve().parents[1]/'backend/uploads'/upload_url.rsplit('/',1)[1]
            if path.is_file(): path.unlink()
