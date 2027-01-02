// 글꼴과 그림은 저장해 둔 것을 쓰고, 화면은 늘 최신 것을 먼저 받는다
const C='todayish-2',F=['./','pretendard.woff2','gaegu.woff2','manifest.webmanifest','icon-180.png','icon-192.png','icon-512.png'];
self.addEventListener('install',e=>e.waitUntil(caches.open(C).then(c=>c.addAll(F)).then(()=>self.skipWaiting())));
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x.startsWith('todayish-')&&x!==C).map(x=>caches.delete(x)))).then(()=>self.clients.claim())));
self.addEventListener('fetch',e=>{const u=new URL(e.request.url),R=new URL('./',self.location);if(e.request.method!=='GET'||u.origin!==R.origin||!u.pathname.startsWith(R.pathname)||u.search)return;
 if(e.request.mode==='navigate'){if(u.pathname!==R.pathname&&u.pathname!==R.pathname+'index.html')return;e.respondWith((async()=>{const c=await caches.open(C),old=await c.match('./');const net=fetch(e.request,{cache:'no-cache'}).then(r=>{if(r.ok)e.waitUntil(c.put('./',r.clone()));return r});if(!old)return net;net.catch(()=>{});return Promise.race([net.then(r=>r.ok?r:old).catch(()=>old),new Promise(r=>setTimeout(()=>r(old),3500))])})());return}
 e.respondWith(caches.match(e.request).then(r=>r||fetch(e.request)))});
