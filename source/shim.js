/* 독립 앱용 저장소와 동기화. 화면(index.html)은 claude.use(...)를 부르고, 여기서 기기 저장소(IndexedDB)와 Firebase로 이어 준다. */
(()=>{
const HOST=self.SYNC_HOSTS||{id:'https://identitytoolkit.googleapis.com',tok:'https://securetoken.googleapis.com',fs:'https://firestore.googleapis.com'};
const canon=v=>v&&typeof v==='object'?Array.isArray(v)?'['+v.map(canon).join()+']':'{'+Object.keys(v).sort().filter(k=>v[k]!==undefined).map(k=>JSON.stringify(k)+':'+canon(v[k])).join()+'}':JSON.stringify(v??null);
const clone=v=>v==null?null:JSON.parse(JSON.stringify(v)),wait=ms=>new Promise(r=>setTimeout(r,ms));
// ---- 기기 저장소
const idb=new Promise((ok,no)=>{const q=indexedDB.open('haru',1);q.onupgradeneeded=()=>{q.result.createObjectStore('docs',{keyPath:'id'});q.result.createObjectStore('photos',{keyPath:'id'});q.result.createObjectStore('meta',{keyPath:'k'})};q.onsuccess=()=>ok(q.result);q.onerror=()=>no(q.error)});
const tx=async(st,mode,f)=>{const d=await idb;return new Promise((ok,no)=>{const t=d.transaction(st,mode),r=f(t.objectStore(st));t.oncomplete=()=>ok(r?.result);t.onerror=t.onabort=()=>no(t.error)})};
const put=(st,v)=>tx(st,'readwrite',s=>s.put(v)),all=st=>tx(st,'readonly',s=>s.getAll()),one=(st,k)=>tx(st,'readonly',s=>s.get(k)),del=(st,k)=>tx(st,'readwrite',s=>s.delete(k));
let mem={},meta={},subs=[];
const setMeta=(k,v)=>{meta[k]=v;return v==null?del('meta',k):put('meta',{k,v})};
const loaded=(async()=>{for(const r of await all('docs'))mem[r.id]=r;for(const r of await all('meta'))meta[r.k]=r.v;try{navigator.storage?.persist?.()}catch{}})();
const snap=()=>({metadata:{fromCache:false,hasPendingWrites:false},docs:Object.values(mem).filter(r=>r.v).map(r=>({id:r.id,exists:true,data:()=>r.v}))});
const emit=()=>{const s=snap();for(const f of subs)try{f(s)}catch(e){console.error(e)}};
const local=async(id,v)=>{await loaded;const r=mem[id]||{id,base:null,ut:null};r.v=clone(v);r.dirty=true;mem[id]=r;await put('docs',r);emit();later()};
// ---- 두 기기에서 같은 날을 고쳤을 때 합치기
const list3=(b,l,r,key)=>{const ix=a=>{const m=new Map,n={};for(const x of a||[]){const k=key(x);n[k]=(n[k]||0)+1;m.set(k+'#'+n[k],x)}return m},B=ix(b),L=ix(l),R=ix(r),o=[];
 for(const[k,x]of L){const same=B.has(k)&&canon(B.get(k))===canon(x);if(same&&!R.has(k))continue;o.push(same&&R.has(k)?R.get(k):x)}
 for(const[k,x]of R)if(!L.has(k)&&(!B.has(k)||canon(B.get(k))!==canon(x)))o.push(x);return o};
const joinText=(b,l,r)=>l.includes(r)?l:r.includes(l)?r:b&&l.startsWith(b)&&r.startsWith(b)?l+'\n\n'+r.slice(b.length).trim():l+'\n\n'+r;
function merge3(b,l,r){if(!l)return b&&canon(b)===canon(r)?null:r;if(!r)return b&&canon(b)===canon(l)?null:l;const o={},bb=b||{};
 for(const k of new Set([...Object.keys(l),...Object.keys(r)])){const B=bb[k],L=l[k],R=r[k],cb=canon(B),cl=canon(L),cr=canon(R);
  if(cl===cr||cr===cb)o[k]=L;else if(cl===cb)o[k]=R;
  else if(L===undefined)o[k]=R;else if(R===undefined)o[k]=L;
  else if(k==='text'||k==='memo')o[k]=!L?R:!R?L:joinText(B||'',L,R);
  else if(k==='tasks')o[k]=list3(B,L,R,t=>t.r||t.t);
  else if(k==='tags'||k==='hb')o[k]=!L?R:!R?L:list3(B,L,R,x=>x);
  else if(k==='req'||k==='ans')o[k]=list3(B,L,R,x=>x.p);
  else if(k==='off')o[k]=[...new Set([...L,...R])];
  else if(['money','cats','rep','dday','fix','hab','ev'].includes(k))o[k]=!L?R:!R?L:list3(B,L,R,x=>x.id);
  else if(k==='fx'||k==='names')o[k]={...R,...L};
  else if(k==='moods')o[k]=L.length?L:R;
  else o[k]=L===''||L===0||L===null?R:L}
 return o}
// ---- Firebase (REST)
class E extends Error{constructor(code,status){super(code);this.code=code;this.status=status}}
async function call(url,body,tok,method){let r;try{r=await fetch(url,{method:method||(body?'POST':'GET'),headers:{...(body?{'Content-Type':typeof body==='string'?'application/x-www-form-urlencoded':'application/json'}:{}),...(tok?{Authorization:'Bearer '+tok}:{})},body:body&&(typeof body==='string'?body:JSON.stringify(body))})}catch{throw new E('OFFLINE',0)}
 const j=await r.json().catch(()=>null);if(!r.ok){const e=(Array.isArray(j)?j[0]:j)?.error;throw new E(String(e?.status&&e.status!=='INVALID_ARGUMENT'&&url.startsWith(HOST.fs)?e.status:e?.message||r.status).split(' : ')[0],r.status)}return j}
let acc=null,accEnd=0;
async function token(force){if(acc&&!force&&Date.now()<accEnd)return acc;const j=await call(`${HOST.tok}/v1/token?key=${encodeURIComponent(meta.cfg.key)}`,'grant_type=refresh_token&refresh_token='+encodeURIComponent(meta.auth.rt));acc=j.access_token||j.id_token;acc=j.id_token||acc;accEnd=Date.now()+(+j.expires_in-120)*1000;if(j.refresh_token!==meta.auth.rt)await setMeta('auth',{...meta.auth,rt:j.refresh_token});return acc}
const root=()=>`projects/${meta.cfg.pid}/databases/(default)/documents`,mine=()=>`${root()}/users/${meta.auth.uid}`;
const enc=v=>({j:{stringValue:v?JSON.stringify(v):''}}),decd=f=>f?.j?.stringValue?JSON.parse(f.j.stringValue):null;
const commit=async(col,id,fields,pre)=>{const j=await call(`${HOST.fs}/v1/${root()}:commit`,{writes:[{update:{name:`${mine()}/${col}/${id}`,fields},updateTransforms:[{fieldPath:'u',setToServerValue:'REQUEST_TIME'}],...(pre?{currentDocument:pre}:{})}]},await token());return j.writeResults[0].updateTime};
async function take(id,v,ut){const r=mem[id]||{id,v:null,base:null,ut:null,dirty:false};if(r.ut===ut)return false;const m=r.dirty?merge3(r.base,r.v,v):v;r.v=clone(m);r.base=clone(v);r.ut=ut;r.dirty=canon(m)!==canon(v);mem[id]=r;await put('docs',r);return true}
async function pull(){let cur=meta.cursor||'1970-01-01T00:00:00Z',since=new Date(Math.max(0,new Date(cur)-15000)).toISOString(),ch=false;
 for(;;){const rows=(await call(`${HOST.fs}/v1/${mine()}:runQuery`,{structuredQuery:{from:[{collectionId:'days'}],where:{fieldFilter:{field:{fieldPath:'u'},op:'GREATER_THAN',value:{timestampValue:since}}},orderBy:[{field:{fieldPath:'u'},direction:'ASCENDING'}],limit:200}},await token())).filter(x=>x.document);
  for(const{document:d}of rows){if(await take(d.name.split('/').pop(),decd(d.fields),d.updateTime))ch=true;since=d.fields.u.timestampValue}
  if(rows.length<200)break}
 if(since>cur)await setMeta('cursor',since);if(ch)emit()}
async function push(){for(const id of Object.keys(mem).filter(k=>mem[k].dirty))for(let n=0;n<4;n++){const r=mem[id],sent=clone(r.v);if(!r.dirty)break;
  try{const ut=await commit('days',id,enc(sent),r.ut?{updateTime:r.ut}:{exists:false});r.base=sent;r.ut=ut;r.dirty=canon(r.v)!==canon(sent);await put('docs',r);break}
  catch(e){if(!['FAILED_PRECONDITION','ALREADY_EXISTS','ABORTED','NOT_FOUND'].includes(e.code))throw e;
   try{const d=await call(`${HOST.fs}/v1/${mine()}/days/${id}`,null,await token());if(await take(id,decd(d.fields),d.updateTime))emit()}catch(x){if(x.status!==404)throw x;r.ut=null;r.base=null}
   await wait(150*(n+1))}}
 for(const p of await all('photos')){if(p.gone){await call(`${HOST.fs}/v1/${mine()}/photos/${p.id}`,null,await token(),'DELETE');await del('photos',p.id)}else if(p.dirty){await commit('photos',p.id,{b:{stringValue:p.b}});p.dirty=false;await put('photos',p)}}}
let run=null,again=false,timer,state='off';
const on=()=>!!(meta.cfg&&meta.auth);
function show(s,msg){state=s;const e=document.getElementById('sync');if(e)e.textContent=msg??{off:'',ok:'동기화됨',busy:'맞추는 중',offline:'오프라인, 연결되면 맞춰요'}[s]??'';panel()}
const WHY={EMAIL_NOT_FOUND:'이메일이나 비밀번호가 달라요',INVALID_PASSWORD:'이메일이나 비밀번호가 달라요',INVALID_LOGIN_CREDENTIALS:'이메일이나 비밀번호가 달라요',INVALID_EMAIL:'이메일 주소를 다시 확인해 주세요',WEAK_PASSWORD:'비밀번호는 6자 이상이어야 해요',MISSING_PASSWORD:'비밀번호를 적어주세요',OPERATION_NOT_ALLOWED:'Firebase에서 이메일/비밀번호 로그인을 켜주세요',PASSWORD_LOGIN_DISABLED:'Firebase에서 이메일/비밀번호 로그인을 켜주세요',CONFIGURATION_NOT_FOUND:'Firebase에서 Authentication을 시작해 주세요',PERMISSION_DENIED:'저장소 규칙을 확인해 주세요. 규칙을 붙여넣고 게시했는지, 저장소를 만들었는지 보세요',NOT_FOUND:'Firestore 저장소가 아직 없어요. 먼저 만들어 주세요',OFFLINE:'인터넷에 연결되지 않았어요',TOKEN_EXPIRED:'다시 로그인해 주세요',INVALID_REFRESH_TOKEN:'다시 로그인해 주세요',USER_DISABLED:'이 계정은 막혀 있어요',RESOURCE_EXHAUSTED:'오늘 무료 사용량을 다 썼어요. 기록은 이 기기에 있고 내일 다시 맞춰요',TOO_MANY_ATTEMPTS_TRY_LATER:'시도가 너무 많았어요. 잠시 뒤 다시 해주세요'};
const why=e=>WHY[e?.code]||(/API key/i.test(e?.code||'')?'붙여넣은 설정의 apiKey가 맞지 않아요':'연결하지 못했어요 ('+(e?.code||e)+')');
function sync(){if(!on())return Promise.resolve();if(run){again=true;return run}
 run=(async()=>{await loaded;show('busy');try{do{again=false;await pull();await push()}while(again);show('ok')}catch(e){if(e.status===401)acc=null;show(e.code==='OFFLINE'?'offline':'err',e.code==='OFFLINE'?undefined:'동기화 안 됨');err=e.code==='OFFLINE'?'':why(e);panel()}finally{run=null}})();return run}
let err='';const later=()=>{if(!on())return;clearTimeout(timer);timer=setTimeout(()=>{err='';sync()},1200)};
async function login(txt,mail,pw,old){await loaded;const key=/apiKey["'\s:=]+["']([\w-]+)["']/.exec(txt)?.[1],pid=/projectId["'\s:=]+["']([\w-]+)["']/.exec(txt)?.[1];if(!meta.cfg&&!(key&&pid))throw new E('설정에 apiKey와 projectId가 안 보여요',0);
 const cfg=key&&pid?{key,pid}:meta.cfg,b={email:mail.trim(),password:pw,returnSecureToken:true};let j;
 const go=k=>call(`${HOST.id}/v1/accounts:${k}?key=${encodeURIComponent(cfg.key)}`,b);
 if(old)j=await go('signInWithPassword');else try{j=await go('signUp')}catch(e){if(e.code!=='EMAIL_EXISTS')throw e;j=await go('signInWithPassword')}
 const fresh=meta.auth?.uid!==j.localId||meta.cfg?.pid!==cfg.pid;await setMeta('cfg',cfg);await setMeta('auth',{uid:j.localId,mail:j.email||b.email,rt:j.refreshToken});acc=j.idToken;accEnd=Date.now()+(+j.expiresIn-120)*1000;
 if(fresh){await setMeta('cursor',null);for(const r of Object.values(mem)){r.ut=null;r.base=null;r.dirty=!!r.v;await put('docs',r)}for(const p of await all('photos')){p.dirty=true;await put('photos',p)}}
 err='';await sync();if(err)throw new E(err,-1)}
self.cloudCfg=()=>on()?{key:meta.cfg.key,pid:meta.cfg.pid,uid:meta.auth.uid,rt:meta.auth.rt}:null;
async function logout(){self.Haru?.aiCloud?.('');await setMeta('auth',null);acc=null;show('off')}
// ---- 사진
const b64=b=>new Promise((ok,no)=>{const r=new FileReader;r.onload=()=>ok(r.result.split(',')[1]);r.onerror=()=>no(r.error);r.readAsDataURL(b)});
async function small(blob){let q=.8,max=1400,b=blob;for(let i=0;i<6&&b.size>680000;i++){const im=await createImageBitmap(blob),k=Math.min(1,max/Math.max(im.width,im.height)),c=document.createElement('canvas');c.width=im.width*k;c.height=im.height*k;c.getContext('2d').drawImage(im,0,0,c.width,c.height);b=await new Promise(r=>c.toBlob(r,'image/jpeg',q));q-=.08;max-=140}return b}
self.photoURL=async id=>{await loaded;let p=await one('photos',id);if(p?.gone)throw 0;if(!p){if(!on())throw 0;const d=await call(`${HOST.fs}/v1/${mine()}/photos/${id}`,null,await token());p={id,b:d.fields.b.stringValue,dirty:false};await put('photos',p)}return'data:image/jpeg;base64,'+p.b};
const N=self.Haru||null;
self.claude={use:async n=>{await loaded;if(n==='db')return{collection:()=>({doc:id=>({set:v=>local(id,v),delete:()=>local(id,null)}),onSnapshot:f=>{subs.push(f);queueMicrotask(()=>f(snap()));return()=>subs=subs.filter(x=>x!==f)}})};
 if(n==='user')return{id:async()=>'me'};
 if(n==='assets')return{upload:async b=>{const id=[...crypto.getRandomValues(new Uint8Array(12))].map(x=>x.toString(16).padStart(2,'0')).join('');await put('photos',{id,b:await b64(await small(b)),dirty:true});later();return{id}},delete:async id=>{if(on())await put('photos',{id,b:'',gone:true});else await del('photos',id);later();return{deleted:true}}};
 if(n==='downloads')return{save:async({filename,data})=>{if(N)return N.save(filename,data);const a=document.createElement('a');a.href=URL.createObjectURL(new Blob([data]));a.download=filename;a.click();setTimeout(()=>URL.revokeObjectURL(a.href),5000)}};return null}};
// ---- 설정 화면
const $=i=>document.getElementById(i);
function panel(){if(!$('s-in'))return;$('rv-sync').textContent=on()?state==='err'?'확인 필요':'켜짐':'꺼짐';const o=on();$('s-off').hidden=o;$('s-on').hidden=!o;$('s-who').textContent=o?`${meta.auth.mail} 계정으로 ${state==='ok'?'동기화되고 있어요.':state==='busy'?'맞추는 중이에요.':state==='offline'?'연결했어요. 지금은 오프라인이에요.':'연결했어요.'}`:'';$('s-err').textContent=o?err:'';}
addEventListener('DOMContentLoaded',async()=>{const h=document.querySelector('header'),s=document.createElement('span');s.id='sync';s.className='sub';h.append(s);
 const RULE=`rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{uid}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }
  }
}`,cp=async(t,b,o)=>{let ok=false;try{await navigator.clipboard.writeText(t);ok=true}catch{const a=document.createElement('textarea');a.value=t;a.style.cssText='position:fixed;opacity:0';document.body.append(a);a.select();try{ok=document.execCommand('copy')}catch{}a.remove()}b.textContent=ok?'복사했어요':'복사가 안 돼요';setTimeout(()=>b.textContent=o,1800)};
 const ST=(n,t,x)=>`<li><i>${n}</i><div><b>${t}</b>${x}</div></li>`,AR='<svg class="g" viewBox="0 0 24 24" aria-hidden="true"><path d="M9 5l7 7-7 7"/></svg>';
 $('p-sync').innerHTML=`<div id="s-off"><p class="nt sy0">폰에서 쓴 걸 컴퓨터나 태블릿에서도 이어서 볼 수 있어요. 안 해도 앱은 그대로 쓸 수 있어요.</p>
 <div id="s-ch" class="b"><button class="r" data-sy="1"><span>처음 연결해요<small>5분쯤 걸려요. 컴퓨터로 하면 편해요</small></span>${AR}</button><button class="r" data-sy="2"><span>다른 기기에 이미 연결했어요<small>글 하나 붙여넣으면 끝나요</small></span>${AR}</button></div>
 <div id="s-g1" hidden><p class="nt sy0">기록은 <b>내 구글 계정의 저장소</b>에만 담겨요. 앱을 만든 사람도 볼 수 없어요. 혼자 쓰기엔 무료로 충분하고 카드 등록도 필요 없어요.</p><ol class="sy">${ST(1,'Firebase에 들어가요','<p>구글 계정으로 로그인하고 <em>프로젝트 만들기</em>를 눌러요. 이름은 아무거나 괜찮고, 애널리틱스는 꺼도 돼요.</p><button type="button" class="ad" id="s-c1">주소 복사</button>')}${ST(2,'로그인을 켜요','<p>왼쪽에서 <em>Authentication</em> → <em>시작하기</em> → <em>이메일/비밀번호</em>를 켜고 저장해요.</p>')}${ST(3,'저장소를 만들어요','<p>왼쪽에서 <em>Firestore Database</em> → <em>데이터베이스 만들기</em>. 위치는 서울, 모드는 <em>프로덕션</em>으로 골라요.</p>')}${ST(4,'규칙을 붙여넣어요','<p>저장소 위쪽 <em>규칙</em> 탭에서 있던 글을 다 지우고 붙여넣은 다음 <em>게시</em>를 눌러요. 나만 볼 수 있게 잠그는 거예요.</p><button type="button" class="ad" id="s-c2">규칙 복사</button>')}${ST(5,'설정 글을 복사해요','<p>왼쪽 위 톱니바퀴 → <em>프로젝트 설정</em> → 아래 <em>내 앱</em>에서 <em>&lt;/&gt;</em>를 눌러 앱을 등록하면 <em>firebaseConfig</em>가 나와요. 그 글을 통째로 복사해요.</p>')}${ST(6,'여기에 붙여넣어요','<p>이메일과 비밀번호는 이 앱에서만 쓸 걸로 새로 정하면 돼요.</p>')}</ol></div>
 <div id="s-g2" hidden><ol class="sy">${ST(1,'연결된 기기에서 글을 복사해요','<p>그 기기의 <em>설정</em> → <em>폰과 컴퓨터 동기화</em> → <em>연결 글 복사</em>를 눌러요.</p>')}${ST(2,'이 기기로 보내요','<p>카톡 나에게 보내기가 편해요. 비밀번호는 안 들어 있어요.</p>')}${ST(3,'붙여넣고 비밀번호를 적어요','<p>이메일은 알아서 채워져요.</p>')}</ol></div>
 <form id="s-in" autocomplete="on"><textarea id="s-cfg" rows="3" aria-label="연결 글" spellcheck="false"></textarea><input id="s-mail" type="email" autocomplete="username" placeholder="이메일" aria-label="이메일"><input id="s-pw" type="password" autocomplete="current-password" placeholder="비밀번호 (6자 이상)" aria-label="비밀번호"><button class="k" id="s-go">연결</button><p id="s-msg" role="status"></p></form></div>
 <div id="s-on"><div class="b"><div class="r"><span><span id="s-who"></span><small id="s-err"></small></span></div><button class="r" id="s-now"><span>지금 맞추기</span></button></div><h3>다른 기기도 연결하기</h3><p class="nt sy0">연결할 기기에도 Todayish를 깔고, 이 글을 카톡으로 보내서 붙여넣으면 돼요. 비밀번호는 안 들어 있어요.</p><button class="k" id="s-cp">연결 글 복사</button><button class="q" id="s-out">연결 끊기</button></div>`;
 let sy=0;const syn=n=>{sy=n;$('s-ch').hidden=!!n;$('s-g1').hidden=n!==1;$('s-g2').hidden=n!==2;$('s-in').hidden=!n;$('s-off').querySelector('.sy0').hidden=!!n;$('pgt')&&n&&($('pgt').textContent=n===1?'처음 연결하기':'이 기기 연결하기');if($('s-cfg'))$('s-cfg').placeholder=n===2?'복사한 연결 글을 붙여넣어요':'const firebaseConfig = { ... }'};self.syncBack=()=>{if(!sy)return false;syn(0);$('pgt').textContent='폰과 컴퓨터 동기화';return true};syn(0);
 $('s-ch').onclick=e=>{const n=e.target.closest('[data-sy]')?.dataset.sy;if(n){syn(+n);$('pgw').scrollTop=0}};$('s-c1').onclick=e=>cp('https://console.firebase.google.com',e.target,'주소 복사');$('s-c2').onclick=e=>cp(RULE,e.target,'규칙 복사');$('s-cp').onclick=e=>cp('Todayish 연결 글 '+JSON.stringify({apiKey:meta.cfg.key,projectId:meta.cfg.pid,mail:meta.auth.mail}),e.target,'연결 글 복사');
 $('s-cfg').addEventListener('input',()=>{const m=/"mail":"([^"]+)"/.exec($('s-cfg').value);if(m)$('s-mail').value=m[1]});
 $('p-alarm').innerHTML=`<div class="b"><label class="r"><span>매일 알림 받기</span><input type="checkbox" role="switch" id="a-on"></label><label class="r"><span>시간</span><input type="time" id="a-t"></label></div><p class="nt">폰의 현지 시간 기준이에요. 그날 일기를 썼으면 알리지 않아요.</p>`;
 $('p-ver').innerHTML=`<div id="s-ver"><div class="b"><div class="r"><span>지금 버전<small id="s-vt"></small></span></div><button class="r" id="s-vb"><span>새 버전 확인</span></button></div></div>`;
 const st=document.createElement('style');st.textContent='#s-in input,#a-t{width:100%;min-height:46px;border:1px solid var(--line);border-radius:10px;background:var(--soft);color:var(--ink);font:inherit;padding:0 12px;margin-bottom:8px}#a-t{width:150px;margin:0;border:0;text-align:right;padding:0}header{gap:10px}.sy0{margin:0 4px 14px!important}.sy{list-style:none;margin:0 0 6px;padding:0;display:grid;gap:8px}.sy li{display:flex;gap:12px;background:var(--soft);border-radius:20px;padding:14px 16px}.sy li>i{flex:none;width:27px;height:27px;border-radius:50%;background:var(--ink);color:var(--card);font-style:normal;font-weight:700;font-size:14.5px;display:grid;place-items:center}.sy b{font-size:16.5px}.sy p{font-size:15px;line-height:1.55;color:var(--sub);margin-top:2px}.sy em{font-style:normal;font-weight:700;color:var(--ink)}.sy .ad{margin-top:9px}#s-in{margin-top:14px}#s-in textarea{width:100%;border:0;border-radius:14px;padding:13px 14px;font-size:14px;margin-bottom:8px;min-height:84px}#s-in input{border:0!important;border-radius:14px!important;min-height:50px!important}#s-in .k,#s-cp{width:100%;min-height:52px;border-radius:16px;font-weight:700;font-size:16px}#s-msg{color:var(--out);margin:8px 4px 0;font-size:14.5px}#s-err{color:var(--out)!important}#s-out{display:block;margin:10px auto 0}#s-who{font-weight:600;line-height:1.45}';document.head.append(st);
 $('s-in').onsubmit=async e=>{e.preventDefault();$('s-go').disabled=true;$('s-msg').textContent='연결하는 중';try{await login($('s-cfg').value,$('s-mail').value,$('s-pw').value,sy===2);syn(0);$('s-msg').textContent='';$('s-pw').value=$('s-cfg').value=''}catch(x){$('s-msg').textContent=x.status===-1?x.code:x.status===0&&x.code!=='OFFLINE'?x.code:why(x)}$('s-go').disabled=false;panel()};
 if(self.haruUpdate){const U=self.haruUpdate,d=new Date(U.version*1000),f=d.toLocaleString('ko-KR',{month:'long',day:'numeric',hour:'numeric',minute:'2-digit'});$('s-vt').textContent=f+' 버전';$('s-vb').onclick=async()=>{$('s-vt').textContent='확인하는 중이에요';const x=await U.check();$('s-vt').textContent=f+' 버전 · '+(x==='same'?'최신이에요':x==='new'?'새 버전을 받았어요':'확인하지 못했어요. 인터넷을 확인해 주세요')}}
 $('s-now').onclick=()=>{err='';sync()};$('s-out').onclick=logout;
 if(N){const a=JSON.parse(N.alarm());$('a-on').checked=a.on;$('a-t').value=String(a.h).padStart(2,'0')+':'+String(a.m).padStart(2,'0');const set=()=>{const[x,y]=($('a-t').value||'21:00').split(':');N.setAlarm($('a-on').checked,+x,+y)};$('a-on').onchange=$('a-t').onchange=set;
  const today=()=>{const d=new Date;return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0')};subs.push(()=>{const t=today();N.setWritten(mem[t]?.v?.text?.trim()?t:'')})}
 await loaded;show(on()?'busy':'off');if(N&&N.view()==='diary')$('v-diary').click();sync()});
if(N){let H=innerHeight,W0=innerWidth,kb=false;addEventListener('resize',()=>{if(innerWidth!==W0){W0=innerWidth;H=innerHeight}H=Math.max(H,innerHeight);const n=document.querySelector('nav');const k=innerHeight<H*.78;if(n)n.style.display=k?'none':'';if(kb&&!k)self.unfocus?.();kb=k})}
self.openDiary=()=>$('v-diary')?.click();
self.appBack=()=>{if(self.closeTop?.())return true;if(document.getElementById('ob')?.hidden===false)return false;if($('v-day').getAttribute('aria-pressed')!=='true'){$('v-day').click();scrollTo(0,0);return true}return false};
addEventListener('online',()=>sync());document.addEventListener('visibilitychange',()=>{if(!document.hidden)sync();else if(on()&&Object.values(mem).some(r=>r.dirty)){clearTimeout(timer);sync()}});setInterval(()=>{if(!document.hidden)sync()},25000);
self.__sync={sync,mem:()=>mem,merge3};
})();
