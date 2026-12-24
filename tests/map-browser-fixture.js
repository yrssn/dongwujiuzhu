async (page) => {
  await page.route('**/api/config/client', route => route.fulfill({json:{aiEnabled:false,mapEnabled:true,mapProvider:'TENCENT',mapKey:'RUNTIME-TEST-KEY',mapReferer:'RuntimeTest'}}));
  await page.route('https://apis.map.qq.com/tools/locpicker**', route => route.fulfill({contentType:'text/html; charset=utf-8',body:`<html><meta charset="UTF-8"><body><button id="pick" onclick='parent.postMessage({module:"locationPicker",latlng:{lat:30.25,lng:120.15},poiaddress:"地图测试地址",poiname:"测试救助点"},"http://127.0.0.1:5174")'>确认测试地点</button></body></html>`}));
}
