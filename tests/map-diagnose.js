async (page) => {
 const results=[];
 page.on('response',async r=>{
  const u=new URL(r.url());
  if(u.hostname.endsWith('map.qq.com') && u.pathname.startsWith('/ws/')){
   try {const raw=await r.text();const match=raw.match(/"status"\s*:\s*(\d+)/); if(match) results.push({path:u.pathname,status:Number(match[1]),message:raw.match(/"message"\s*:\s*"([^"]*)"/)?.[1]});}catch{}
  }
 });
 const login=await page.request.post('http://127.0.0.1:8080/api/auth/login',{data:{username:'citizen',password:'Rescue123!'}});
 const account=await login.json();
 await page.evaluate(a=>{uni.setStorageSync('rescue_token',a.token);uni.setStorageSync('rescue_user',a.user);uni.navigateTo({url:'/pages/map/index?lat=23.224000624999938&lng=113.301517375&coordtype=1'});},account);
 await page.waitForTimeout(18000);
 const texts=[];for(const f of page.frames()){if(f!==page.mainFrame())texts.push((await f.locator('body').innerText().catch(()=>'' )).slice(0,350));}
 return {results,texts};
}
