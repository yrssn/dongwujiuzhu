async (page) => {
  const checks = [];
  const user = { id: 900, name: '测试志愿者', role: 'VOLUNTEER', phone: '13800000000' };
  const group = 'browser-group-test';
  let submitted;
  let claimed;
  const rows = [
    { id: 901, animal: '猫', quantity: 1 },
    { id: 902, animal: '狗', quantity: 2 },
  ].map(x => ({ ...x, groupId: group, groupSize: 2, address: '同现场测试地点', description: '等待救助', status: 'WAITING', priority: 'NORMAL', createdAt: '2026-12-07T12:00:00' }));
  await page.unrouteAll();
  await page.route(/http:\/\/127\.0\.0\.1:5174\/api\//, async route => {
    const req = route.request();
    const path = new URL(req.url()).pathname;
    let data = [];
    if (path === '/api/me') data = user;
    if (path === '/api/hall') data = rows;
    if (path === '/api/orders') data = claimed ? rows.map(x => ({ ...x, status: 'ACCEPTED' })) : [];
    if (path === '/api/reports') { submitted = req.postDataJSON(); data = { orders: rows }; }
    if (path === '/api/hall/claim') { claimed = req.postDataJSON(); data = { orders: rows }; }
    if (path === '/api/config/client') data = { aiEnabled: false, mapEnabled: false };
    await route.fulfill({ json: data });
  });
  await page.goto('http://127.0.0.1:5174/');
  await page.setViewportSize({ width: 390, height: 844 });
  await page.evaluate(user => {
    window.uni.setStorageSync('rescue_token', 'browser-fixture-token');
    window.uni.setStorageSync('rescue_user', user);
    window.uni.navigateTo({ url: '/pages/report/index' });
  }, user);
  await page.getByText('动物明细 *', { exact: true }).waitFor();
  await page.getByText('＋ 添加一项动物', { exact: true }).click();
  await page.getByText('第 2 单', { exact: true }).waitFor();
  await page.getByText('＋ 添加一项动物', { exact: true }).click();
  await page.getByText('删除', { exact: true }).last().click();
  if (await page.locator('.animal-item').count() !== 2) throw new Error('animal rows add/delete');
  checks.push('animal rows can be added and deleted');
  await page.locator('.animal-item input').nth(1).fill('2');
  await page.locator('textarea').fill('测试多动物上报');
  await page.locator('input').nth(2).fill('同现场测试地点');
  await page.getByText('提交救助线索', { exact: true }).click();
  await page.getByText('上报成功', { exact: true }).waitFor();
  if (submitted.animals.length !== 2 || submitted.animals[1].quantity !== 2) throw new Error('report body');
  checks.push('report submits separate animal rows and quantities');
  await page.getByText('确定', { exact: true }).click();
  await page.getByText('任务大厅', { exact: true }).waitFor();
  await page.getByText('任务大厅', { exact: true }).click();
  await page.getByText('□ #901 · 猫 1只', { exact: true }).waitFor();
  await page.getByText('□ #901 · 猫 1只', { exact: true }).click();
  await page.getByText('□ #902 · 狗 2只', { exact: true }).click();
  await page.getByText('领取所选 2 单', { exact: true }).click();
  await page.getByText('确认接单', { exact: true }).waitFor();
  await page.getByText('确定', { exact: true }).click();
  await page.locator('.badge').filter({ hasText: '已接单' }).first().waitFor();
  if (JSON.stringify(claimed.ids) !== '[901,902]') throw new Error('claim payload');
  checks.push('select multiple orders and confirm claim, then show own accepted tasks');
  await page.screenshot({ path: 'tests/group-mobile.png', fullPage: true });
  console.log(JSON.stringify({ passed: checks.length, checks }));
}
