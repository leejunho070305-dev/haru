/* 자동 업데이트. 기기에 깔린 파일에만 들어가고, 화면 코드는 저장소에서 받은 최신 것을 쓴다.
   받은 코드는 도장(전자서명)이 맞을 때만 쓴다. 저장소가 뚫려도 가짜는 안 들어온다.
   새 코드가 제대로 안 열리면 그 버전은 버리고 기기에 들어 있던 버전으로 연다. */
(()=>{
const APKV=__APK__,BUILT=__VER__,URL_=self.CODE_URL||'https://raw.githubusercontent.com/todayish-app/todayish-app.github.io/main/__FILE__',T0=Date.now();
const get=k=>{try{return localStorage.getItem(k)}catch{return null}},set=(k,v)=>{try{v==null?localStorage.removeItem(k):localStorage.setItem(k,v);return true}catch{return false}};
const ver=c=>{const a=/^<!--haru (\d+)-->/.exec(c||''),b=/<!--end (\d+)-->\s*$/.exec(c||'');return a&&b&&a[1]===b[1]?+a[1]:0};
const raw=s=>Uint8Array.from(atob(s),c=>c.charCodeAt(0));
const real=async c=>{try{const m=/^(<!--haru \d+-->\n)<!--sig ([A-Za-z0-9+\/=]{88})-->\n/.exec(c||'');if(!m)return false;
 const k=await crypto.subtle.importKey('raw',raw('__PUB__'),{name:'ECDSA',namedCurve:'P-256'},false,['verify']);
 return await crypto.subtle.verify({name:'ECDSA',hash:'SHA-256'},k,raw(m[2]),new TextEncoder().encode('__FILE__\n'+m[1]+c.slice(m[0].length)))===true}catch{return false}};
let code=get('haru-code'),now=ver(code);const bad=+get('haru-bad')||0;
const tries=()=>{const a=(get('haru-try')||'').split(':');return +a[0]===now?+a[1]||0:0};
if(now&&tries()>7){set('haru-bad',now);set('haru-try',null);set('haru-code',null);now=0}
const live=now>BUILT;if(!live)now=BUILT;
let found=0,busy=null,last=0,touched=false;
const alive=()=>{const f=document.getElementById('fs');return !!f&&!f.disabled};
function bar(){if(document.getElementById('hb'))return;const b=document.createElement('button');b.id='hb';b.textContent='새 버전이 나왔어요. 눌러서 적용하기';b.style.cssText='position:fixed;z-index:99;left:50%;top:12px;transform:translateX(-50%);min-height:44px;padding:0 18px;border:0;border-radius:22px;background:var(--ink,#1c1c1c);color:var(--bg,#fff);font:600 15px/1.3 inherit;font-family:inherit;white-space:nowrap';b.onclick=()=>{b.disabled=true;setTimeout(()=>location.reload(),900)};document.body.append(b)}
const check=()=>busy||=(async()=>{last=Date.now();try{const r=await fetch(URL_,{cache:'no-cache'});if(!r.ok)return'fail';const c=await r.text(),v=ver(c);if(!v)return'fail';
 if(v>now&&v!==found&&!await real(c))return'fail';
 if(v<=now||v===(+get('haru-bad')||0))return'same';if(v!==found){if(!set('haru-code',c))return'fail';set('haru-try',null);found=v;self.haruUpdate.next=(/self\.TODAYISH="([\d.]+)"/.exec(c)||[])[1]}
 if(!touched&&Date.now()-T0<15000)location.reload();else bar();return'new'}catch{return'fail'}finally{busy=null}})();
self.haruUpdate={version:now,check:()=>{touched=true;return check()}};
function after(){
 for(const e of['pointerdown','keydown'])addEventListener(e,()=>touched=true,{capture:true,passive:true});
 document.addEventListener('visibilitychange',()=>{if(!document.hidden&&Date.now()-last>120000)check()});
 let n=0;const t=setInterval(()=>{if(alive()){clearInterval(t);if(live)set('haru-try',null);check()}else if(++n>40){clearInterval(t);if(live){set('haru-try',now+':8');location.reload()}else check()}},250)}
if(live){set('haru-try',now+':'+(tries()+1));document.write('<plaintext style="display:none">');addEventListener('DOMContentLoaded',()=>setTimeout(async()=>{if(!await real(code)){set('haru-code',null);set('haru-try',null);location.reload();return}document.open();document.write(code);document.close();after()}),{once:true})}
else addEventListener('DOMContentLoaded',after,{once:true});
})();
