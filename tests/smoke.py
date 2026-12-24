"""Run against an isolated, in-memory demo server; no third-party Python packages."""
import concurrent.futures
import json
import os
from pathlib import Path
import subprocess
import time
import socket
import urllib.request
import urllib.error
from settings_checks import run_settings_checks
from group_checks import run_group_checks

ROOT = Path(__file__).resolve().parents[1]
with socket.socket() as sock:
    sock.bind(('127.0.0.1', 0))
    PORT = sock.getsockname()[1]
BASE = f'http://127.0.0.1:{PORT}/api'
checks = []

def call(path, method='GET', data=None, token=None):
    headers = {'Content-Type': 'application/json'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    request = urllib.request.Request(BASE + path, data=None if data is None else json.dumps(data).encode(), headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            return response.status, json.load(response)
    except urllib.error.HTTPError as error:
        return error.code, json.loads(error.read())

def check(condition, label):
    assert condition, label
    checks.append(label)
    print('PASS ' + label)

def login(name):
    status, result = call('/auth/login', 'POST', {'username': name, 'password': 'Rescue123!'})
    check(status == 200, 'login: ' + name)
    check('passwordHash' not in result['user'], 'password excluded: ' + name)
    return result['token'], result['user']

def report(token):
    status, result = call('/orders', 'POST', {'animal': '猫', 'quantity': 1, 'description': '自动化测试线索', 'address': '测试救助点', 'contact': '13800000000'}, token)
    check(status == 200 and result['status'] == 'PENDING', 'create pending report')
    return result['id']

def action(oid, token, name, **kwargs):
    return call(f'/orders/{oid}/actions', 'POST', {'action': name, **kwargs}, token)

java = str(Path(os.environ['JAVA_HOME']) / 'bin' / 'java.exe') if os.environ.get('JAVA_HOME') else 'java'
log_path = ROOT / 'tests' / 'server-test.log'
with log_path.open('w', encoding='utf-8') as log:
    process = subprocess.Popen([java, '-jar', str(ROOT / 'backend/target/rescue-server-1.0.0.jar'), f'--server.port={PORT}', '--spring.datasource.url=jdbc:h2:mem:smoke;MODE=MySQL;DB_CLOSE_DELAY=-1', '--rescue.seed=true'], cwd=ROOT / 'backend', stdout=log, stderr=subprocess.STDOUT)
    try:
        for _ in range(90):
            try:
                if call('/health')[0] == 200:
                    # Seed runner completes shortly after the web listener starts.
                    if call('/auth/login', 'POST', {'username':'admin','password':'Rescue123!'})[0] == 200:
                        break
            except Exception:
                pass
            time.sleep(0.5)
        else:
            raise RuntimeError('test server did not become ready: ' + str(log_path))
        check(call('/orders')[0] == 401, 'unauthenticated access rejected')
        admin, au = login('admin')
        citizen, cu = login('citizen')
        volunteer, vu = login('volunteer')
        run_settings_checks(call, check, BASE, admin, citizen, volunteer)
        check(call('/admin/users', token=citizen)[0] == 403, 'citizen cannot access admin API')
        status, other = call('/auth/register', 'POST', {'username':'tester','password':'Rescue123!','name':'测试市民','role':'ADMIN'})
        check(status == 200 and other['role'] == 'CITIZEN', 'registration cannot grant admin role')
        stranger, su = login('tester')
        check(call('/auth/register','POST',{'username':'tester','password':'Rescue123!','name':'重复'})[0] == 409,'duplicate account rejected')
        oid = report(citizen)
        check(call(f'/orders/{oid}', token=stranger)[0] == 403, 'other citizen cannot read private report')
        check(call('/orders', token=stranger)[1] == [], 'list isolation')
        check(action(oid, citizen, 'APPROVE')[0] == 400, 'citizen cannot approve')
        check(action(oid, admin, 'ASSIGN', volunteerId=vu['id'])[0] == 400, 'cannot assign before approval')
        check(action(oid, admin, 'APPROVE')[1]['status'] == 'WAITING', 'admin approval')
        check(action(oid, admin, 'ASSIGN', volunteerId=cu['id'])[0] == 400, 'cannot assign citizen')
        check(action(oid, admin, 'ASSIGN', volunteerId=vu['id'])[1]['status'] == 'ASSIGNED', 'admin assignment')
        check(action(oid, citizen, 'CANCEL', note='撤回')[0] == 400, 'reporter cannot cancel dispatched report')
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            results = list(pool.map(lambda _: action(oid, volunteer, 'ACCEPT'), range(2)))
        check(sum(status == 200 for status, _ in results) == 1, 'concurrent accept succeeds only once')
        check(action(oid, volunteer, 'COMPLETE', note='越过开始')[0] == 400, 'cannot skip start state')
        check(action(oid, volunteer, 'START')[1]['status'] == 'RESCUING', 'start rescue')
        check(action(oid, volunteer, 'PROGRESS', note='已到现场')[0] == 200, 'record progress')
        check(action(oid, volunteer, 'COMPLETE')[0] == 400, 'completion requires result')
        check(action(oid, volunteer, 'COMPLETE', note='安全安置')[1]['status'] == 'COMPLETED', 'complete rescue')
        check(action(oid, admin, 'CANCEL', note='不应取消')[0] == 400, 'completed report is terminal')
        status, detail = call(f'/orders/{oid}', token=citizen)
        check(detail['order']['result'] == '安全安置' and len(detail['events']) == 7, 'result and exactly-once history persisted')
        notices = call('/messages', token=citizen)[1]
        notification = next(n for n in notices if n['orderId'] == oid)
        call(f"/messages/{notification['id']}/read", 'POST', token=stranger)
        check(next(n for n in call('/messages',token=citizen)[1] if n['id']==notification['id'])['isRead']==0,'cannot mark another user message read')
        call(f"/messages/{notification['id']}/read", 'POST', token=citizen)
        check(next(n for n in call('/messages',token=citizen)[1] if n['id']==notification['id'])['isRead']==1,'mark own notification read')
        oid2 = report(citizen)
        action(oid2, admin, 'APPROVE')
        action(oid2, admin, 'ASSIGN', volunteerId=vu['id'])
        check(action(oid2, volunteer, 'DECLINE', note='暂时无法到达')[1]['volunteerId'] is None, 'decline clears assignee')
        check(action(oid2, admin, 'ASSIGN', volunteerId=vu['id'])[0] == 200, 'reassign after decline')
        check(action(oid2, admin, 'UNASSIGN', note='重新安排')[1]['status']=='WAITING','withdraw assignment')
        oid3=report(citizen)
        check(action(oid3, admin, 'REJECT', note='重复线索')[1]['status']=='REJECTED','reject report')
        oid4=report(citizen)
        check(action(oid4, citizen, 'CANCEL', note='误报')[1]['status']=='CANCELLED','withdraw pending report')
        check(call('/me/apply','POST',{'area':'西湖区','skills':'护理','phone':'13800000003'},stranger)[1]['applicationStatus']=='PENDING','apply as volunteer')
        check(call(f"/admin/users/{su['id']}",'POST',{'action':'APPROVE'},admin)[1]['role']=='VOLUNTEER','approve volunteer')
        check(call('/me',token=stranger)[1]['role']=='VOLUNTEER','role updated for existing token')
        check(call('/admin/stats',token=admin)[1]['completed']>=1,'stats reflect completed report')
        run_group_checks(call, check, admin, citizen, volunteer, stranger)
        check(call(f'/admin/orders/{oid}', 'DELETE', token=citizen)[0] == 403, 'citizen cannot delete order')
        pending = report(citizen)
        check(call(f'/admin/orders/{pending}', 'DELETE', token=admin)[0] == 400, 'active order must be cancelled before deletion')
        action(pending, admin, 'CANCEL', note='清理测试')
        check(call(f'/admin/orders/{pending}', 'DELETE', token=admin)[0] == 200, 'admin deletes closed order')
        check(call(f'/orders/{pending}', token=admin)[0] == 404, 'deleted order no longer readable')
        check(not any(n['orderId'] == pending for n in call('/messages',token=citizen)[1]), 'deleted order notifications removed')
        call('/auth/logout','POST',token=stranger)
        check(call('/me',token=stranger)[0]==401,'logout revokes session')
        result={'passed':len(checks),'checks':checks,'database':'isolated H2 in-memory','mysqlVerified':False}
        (ROOT/'tests/results.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
        print(f'ALL {len(checks)} CHECKS PASSED')
    finally:
        process.terminate()
        try:
            process.wait(timeout=10)
        except subprocess.TimeoutExpired:
            process.kill()
