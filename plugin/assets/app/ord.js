const sleep=(ms)=>new Promise(r=>setTimeout(r,ms));
(async()=>{
 const l=await(await fetch('http://127.0.0.1:9222/json/list')).json();
 const t=l.find(x=>x.type==='page');
 const ws=new WebSocket(t.webSocketDebuggerUrl);
 await new Promise(r=>ws.addEventListener('open',r));
 let id=0;const p=new Map();const errs=[];
 ws.addEventListener('message',e=>{const m=JSON.parse(e.data);
  if(m.method==='Runtime.exceptionThrown')errs.push((m.params.exceptionDetails.exception?.description||'').split('\n')[0]);
  if(m.id&&p.has(m.id)){p.get(m.id)(m);p.delete(m.id);}});
 const send=(m,q={})=>new Promise(r=>{const i=++id;p.set(i,r);ws.send(JSON.stringify({id:i,method:m,params:q}));});
 const js=async e=>{const r=await send('Runtime.evaluate',{expression:e,returnByValue:true,awaitPromise:true});
   return r.result&&r.result.exceptionDetails?'EXC':r.result?.result?.value;};
 const B='http://127.0.0.1:8099';
 await send('Runtime.enable');await send('Network.enable');
 await send('Network.setCacheDisabled',{cacheDisabled:true});
 await send('Emulation.setDeviceMetricsOverride',{width:390,height:844,deviceScaleFactor:2,mobile:true});
 await send('Page.navigate',{url:B+'/?mcp_app=1&t='+Date.now()});
 for(let i=0;i<60;i++){await sleep(120);if(await js('window.__MCM_APP__===true'))break;}
 await sleep(1200);
 await js("fetch('/wp-admin/admin-ajax.php',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'action=mobile_community_app_login&log=123456&pwd=123456',credentials:'include'}).then(function(){},function(){})");
 await sleep(800);
 await send('Page.navigate',{url:B+'/?mcp_app=1&t='+Date.now()});
 for(let i=0;i<60;i++){await sleep(120);if(await js('window.__MCM_APP__===true'))break;}
 await sleep(1500);
 await js("(function(){var t=document.querySelector('.mcm-tab-item[data-page=profile]');if(t)t.click();})()");
 await sleep(1800);
 await js("(function(){var b=document.querySelector('[data-ptool=settings]');if(b)b.click();})()");
 await sleep(1200);
 const items = await js("JSON.stringify([].slice.call(document.querySelectorAll('.mcm-set-label')).map(function(n){return n.textContent;}))");
 console.log('设置项:', items);
 await js("(function(){var it=[].slice.call(document.querySelectorAll('.mcm-set-label'));var t=it.filter(function(n){return n.textContent.indexOf('订单')>-1;})[0];if(t)t.click();})()");
 await sleep(2200);
 console.log('页面:', await js("(function(){var ps=[].slice.call(document.querySelectorAll('.mcm-page')).filter(function(x){return !x.hidden;});return ps.length?ps[0].id:'无';})()"));
 console.log('标题:', await js("((document.getElementById('mcmUserListTitle')||{}).textContent||'无')"));
 console.log('异常:', errs.slice(0,2).join(' | ')||'无');
 process.exit(0);
})();
