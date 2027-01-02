/* 주소로 여는 웹앱(아이폰용). 켤 때마다 최신 것을 받고, 인터넷이 없으면 저장해 둔 것으로 연다. */
(()=>{
const VER=__VER__,D=document,ios=/iPhone|iPad|iPod/.test(navigator.userAgent)||navigator.platform==='MacIntel'&&navigator.maxTouchPoints>1,app=navigator.standalone===true||matchMedia('(display-mode:standalone)').matches;
let found=0,busy=null,last=Date.now();
function bar(){if(D.getElementById('hb'))return;const b=D.createElement('button');b.id='hb';b.textContent='새 버전이 나왔어요. 눌러서 적용하기';b.style.cssText='position:fixed;z-index:99;left:50%;top:calc(12px + env(safe-area-inset-top,0px));transform:translateX(-50%);min-height:44px;padding:0 18px;border:0;border-radius:22px;background:var(--ink,#1c1c1c);color:var(--bg,#fff);font:600 15px/1.3 inherit;font-family:inherit;white-space:nowrap';b.onclick=()=>{b.disabled=true;setTimeout(()=>location.reload(),900)};D.body.append(b)}
const check=()=>busy||=(async()=>{last=Date.now();try{const r=await fetch('./?v='+last,{cache:'no-store'});if(!r.ok)return'fail';const c=await r.text(),v=+(/^<!--haru (\d+)-->/.exec(c)||[])[1]||0;if(!v)return'fail';if(v<=VER)return'same';found=v;self.haruUpdate.next=(/self\.TODAYISH="([\d.]+)"/.exec(c)||[])[1];bar();return'new'}catch{return'fail'}finally{busy=null}})();
self.haruUpdate={version:VER,check};
D.addEventListener('visibilitychange',()=>{if(!D.hidden&&Date.now()-last>120000)check()});
navigator.serviceWorker?.register('sw.js').catch(()=>{});navigator.storage?.persist?.().catch(()=>{});
// 위쪽 시계 있는 자리를 지금 화면 색에 맞춘다
const paint=()=>{const k=D.getElementById('app')?.dataset.v==='day'&&D.getElementById('pg')?.hidden?'--pg':'--cv',c=getComputedStyle(D.documentElement).getPropertyValue(k).trim(),t=D.querySelector('meta[name=theme-color]');const ob=D.getElementById('ob');const v=ob&&!ob.hidden||D.getElementById('hmsc')?'#ffce54':c;if(v&&t.content!==v)t.content=v};
addEventListener('DOMContentLoaded',()=>{paint();setInterval(()=>{if(!D.hidden)paint()},400);
 // 사파리로 그냥 열면 기록이 따로 쌓이므로, 먼저 홈 화면에 추가하라고 알려준다
 let ok='';try{ok=sessionStorage.getItem('hi-ok')}catch{}
 // 인스타나 카톡 안에서는 앱을 깔 수 없어서 사파리나 크롬으로 먼저 보낸다
 const ua=navigator.userAgent,and=/Android/.test(ua),inapp=/Instagram|KAKAOTALK|FBAN|FBAV|FB_IAB|Barcelona|Line\/|NAVER\(inapp|musical_ly|BytedanceWebview|Snapchat|Twitter|everytimeApp|DaumApps|; wv\)/i.test(ua);
 if(!(ios||and)||app||ok)return;const h=D.createElement('div');h.id='hmsc';h.setAttribute('role','dialog');h.setAttribute('aria-modal','true');h.setAttribute('aria-labelledby','hmscr');
 const here=location.origin+location.pathname,kk=/KAKAOTALK/i.test(ua),go=kk?'kakaotalk://web/openExternal?url='+encodeURIComponent(here):ios?'x-safari-'+here:'intent://'+here.replace(/^https?:\/\//,'')+'#Intent;scheme=https;package=com.android.chrome;S.browser_fallback_url='+encodeURIComponent(here)+';end';
 const V=inapp?{t:'다른 브라우저로<br>열어주세요',l:[`아래 <b>${ios?'사파리로':'크롬으로'} 열기</b>를 눌러요.`,'안 넘어가면 화면 구석의 <b>···</b>이나 <b>⋮</b>를 눌러요.',ios?'<b>외부 브라우저에서 열기</b>나 <b>Safari로 열기</b>를 눌러요.':'<b>외부 브라우저에서 열기</b>나 <b>다른 브라우저로 열기</b>를 눌러요.'],p:'인스타나 카톡 안에서는 앱을 깔 수 없어요.',b:`<a class="hgo" href="${go}">${ios?'사파리로':'크롬으로'} 열기</a><button class="hcp">주소 복사하기</button>`,n:'그냥 여기서 볼게요'}
 :and?{t:'갤럭시는 앱을<br>받아서 써요',l:['아래 <b>앱 받기</b>를 눌러요.','알림이나 <b>내 파일 &gt; 다운로드</b>에서 <b>Todayish.apk</b>를 눌러요.','막으면 <b>설정</b>에서 허용을 켜고 다시 눌러요.'],p:'스토어에 없는 앱이라 확인하는 창이 떠요. 여기서 쓴 기록은 앱으로 안 넘어가요.',b:'<a class="hgo" href="Todayish.apk" download>앱 받기</a>',n:'그냥 여기서 쓸게요'}
 :{t:'홈 화면에 추가하면<br>앱처럼 쓸 수 있어요',l:['사파리의 공유 버튼 <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8 10H6v10h12V10h-2M12 15V3.500M8.500 7 12 3.500 15.500 7"/></svg>을 눌러요. 안 보이면 <b>···</b>을 먼저 눌러요.','아래로 내려서 <b>홈 화면에 추가</b>를 눌러요.','홈 화면에 생긴 <b>Todayish</b>를 열어요.'],p:'여기서 쓴 기록은 홈 화면 앱으로 안 넘어가요. 꼭 추가한 다음에 시작해요.',b:'',n:'그냥 여기서 쓸게요'};
 h.innerHTML=`<div class="hmw"><svg class="il" viewBox="0 0 312 262" aria-hidden="true">__ART__</svg><h2 id="hmscr">${V.t}</h2><ol>${V.l.map((x,i)=>`<li><i>${i+1}</i><span>${x}</span></li>`).join('')}</ol><p>${V.p}</p>${V.b}<button class="hno">${V.n}</button></div>`;
 const cp=h.querySelector('.hcp'),dl=h.querySelector('.hgo[download]');if(cp)cp.onclick=async()=>{let y=false;try{await navigator.clipboard.writeText(here);y=true}catch{const i=D.createElement('input');i.value=here;i.readOnly=true;h.append(i);i.select();try{y=D.execCommand('copy')}catch{}i.remove()}cp.textContent=y?'복사했어요. '+(ios?'사파리':'크롬')+'에 붙여넣어요':here};
 if(dl)dl.onclick=()=>setTimeout(()=>{dl.textContent='다 받으면 알림에서 눌러요';setTimeout(()=>dl.textContent='다시 받기',8000)},400);
 h.querySelector('.hno').onclick=()=>{try{sessionStorage.setItem('hi-ok','1')}catch{}h.remove();D.documentElement.style.overflow=''};D.documentElement.style.overflow='hidden';D.body.append(h)},{once:true});
})();
