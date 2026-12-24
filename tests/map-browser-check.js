async (page) => {
  const iframe=page.locator('iframe');
  const url=await iframe.getAttribute('src');
  if(!url.includes('key=RUNTIME-TEST-KEY')||!url.includes('referer=RuntimeTest'))throw new Error('Runtime config was not used');
  await page.evaluate(()=>window.dispatchEvent(new MessageEvent('message',{origin:'https://untrusted.example',data:{module:'locationPicker',latlng:{lat:1,lng:2}}})));
  if(!page.url().includes('/pages/map/'))throw new Error('Untrusted message accepted');
  await page.frameLocator('iframe').locator('#pick').click();
  await page.waitForURL('**/pages/report/index');
  await page.waitForFunction(()=>Array.from(document.querySelectorAll('input')).some(x=>x.value==='30.25'));
  const values=await page.locator('input').evaluateAll(inputs=>inputs.map(x=>x.value));
  if(!values.includes('30.25')||!values.includes('120.15'))throw new Error('Coordinates not filled into report');
  await page.unroute('**/api/config/client');
  await page.unroute('https://apis.map.qq.com/tools/locpicker**');
  console.log('PASS runtime map key / reject untrusted origin / return coordinates to report (provider mocked)');
}
