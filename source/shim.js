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
  else if(k==='tags')o[k]=list3(B,L,R,x=>x);
  else if(k==='off')o[k]=[...new Set([...L,...R])];
  else if(['money','cats','rep','dday','fix'].includes(k))o[k]=!L?R:!R?L:list3(B,L,R,x=>x.id);
  else if(k==='fx')o[k]={...R,...L};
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
async function login(txt,mail,pw){await loaded;const key=/apiKey["'\s:=]+["']([\w-]+)["']/.exec(txt)?.[1],pid=/projectId["'\s:=]+["']([\w-]+)["']/.exec(txt)?.[1];if(!meta.cfg&&!(key&&pid))throw new E('설정에 apiKey와 projectId가 안 보여요',0);
 const cfg=key&&pid?{key,pid}:meta.cfg,b={email:mail.trim(),password:pw,returnSecureToken:true};let j;
 const go=k=>call(`${HOST.id}/v1/accounts:${k}?key=${encodeURIComponent(cfg.key)}`,b);
 try{j=await go('signUp')}catch(e){if(e.code!=='EMAIL_EXISTS')throw e;j=await go('signInWithPassword')}
 const fresh=meta.auth?.uid!==j.localId||meta.cfg?.pid!==cfg.pid;await setMeta('cfg',cfg);await setMeta('auth',{uid:j.localId,mail:j.email||b.email,rt:j.refreshToken});acc=j.idToken;accEnd=Date.now()+(+j.expiresIn-120)*1000;
 if(fresh){await setMeta('cursor',null);for(const r of Object.values(mem)){r.ut=null;r.base=null;r.dirty=!!r.v;await put('docs',r)}for(const p of await all('photos')){p.dirty=true;await put('photos',p)}}
 err='';await sync();if(err)throw new E(err,-1)}
async function logout(){await setMeta('auth',null);acc=null;show('off')}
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
function panel(){if(!$('sc'))return;const o=on();$('s-in').hidden=o;$('s-on').hidden=!o;$('s-who').textContent=o?`${meta.auth.mail} 계정으로 ${state==='ok'?'동기화되고 있어요.':state==='busy'?'맞추는 중이에요.':state==='offline'?'연결했어요. 지금은 오프라인이에요.':'연결했어요.'}`:'';$('s-err').textContent=o?err:'';$('s-cfg').placeholder=meta.cfg?'이미 저장돼 있어요':'const firebaseConfig = { apiKey: "...", projectId: "..." }'}
addEventListener('DOMContentLoaded',async()=>{const h=document.querySelector('header'),s=document.createElement('span');s.id='sync';s.className='sub';h.append(s);
 const b=document.createElement('button');b.className='q';b.textContent='설정';$('deco').after(b);
 const c=document.createElement('section');c.className='card';c.id='sc';c.hidden=true;c.innerHTML=`<div class="row"><h2>설정</h2><button class="q" id="s-x">닫기</button></div><h2 style="margin-top:14px">폰과 컴퓨터 동기화</h2>
 <form id="s-in" autocomplete="on"><p class="sub">Firebase에서 복사한 설정을 붙여넣고, 이 앱에서 쓸 이메일과 비밀번호를 정하세요. 다른 기기에서도 똑같이 적으면 돼요.</p><textarea id="s-cfg" rows="4" aria-label="Firebase 설정" spellcheck="false" style="font-size:14px;margin:10px 0"></textarea><input id="s-mail" type="email" autocomplete="username" placeholder="이메일" aria-label="이메일"><input id="s-pw" type="password" autocomplete="current-password" placeholder="비밀번호 (6자 이상)" aria-label="비밀번호"><button class="k" id="s-go">연결</button><p id="s-msg" role="status" style="color:var(--hot);margin-top:8px"></p></form>
 <div id="s-on"><p id="s-who" style="margin-top:8px"></p><p id="s-err" style="color:var(--hot)"></p><div class="row" style="justify-content:flex-start;margin-top:8px"><button id="s-now">지금 맞추기</button><button class="q" id="s-out">연결 끊기</button></div></div>
 <div id="s-al" ${N?'':'hidden'}><h2 style="margin-top:22px">일기 알림</h2><label class="sw2"><input type="checkbox" id="a-on"> 매일 알림 받기</label><label class="row" style="justify-content:flex-start">시간 <input type="time" id="a-t"></label><p class="sub">폰의 현지 시간 기준이에요. 그날 일기를 썼으면 알리지 않아요.</p></div><div id="s-ver" hidden style="margin-top:20px"><h2>앱 버전</h2><p class="sub" id="s-vt" style="margin-top:4px"></p><button class="q" id="s-vb">새 버전 확인</button></div>`;
 document.querySelector('footer').before(c);const st=document.createElement('style');st.textContent='#s-in input,#a-t{width:100%;min-height:46px;border:1px solid var(--line);border-radius:10px;background:var(--soft);color:var(--ink);font:inherit;padding:0 12px;margin-bottom:8px}#a-t{width:150px;margin:0}header{gap:10px}';document.head.append(st);
 b.onclick=()=>{c.hidden=!c.hidden;if(!c.hidden)c.scrollIntoView({block:'center'})};$('s-x').onclick=()=>c.hidden=true;$('s-ver').before($('bk'));
 $('s-in').onsubmit=async e=>{e.preventDefault();$('s-go').disabled=true;$('s-msg').textContent='연결하는 중';try{await login($('s-cfg').value,$('s-mail').value,$('s-pw').value);$('s-msg').textContent='';$('s-pw').value=$('s-cfg').value=''}catch(x){$('s-msg').textContent=x.status===-1?x.code:x.status===0&&x.code!=='OFFLINE'?x.code:why(x)}$('s-go').disabled=false;panel()};
 if(self.haruUpdate){const U=self.haruUpdate,d=new Date(U.version*1000),f=d.toLocaleString('ko-KR',{month:'long',day:'numeric',hour:'numeric',minute:'2-digit'});$('s-ver').hidden=false;$('s-vt').textContent=f+' 버전';$('s-vb').onclick=async()=>{$('s-vt').textContent='확인하는 중이에요';const x=await U.check();$('s-vt').textContent=f+' 버전 · '+(x==='same'?'최신이에요':x==='new'?'새 버전을 받았어요':'확인하지 못했어요. 인터넷을 확인해 주세요')}}
 $('s-now').onclick=()=>{err='';sync()};$('s-out').onclick=logout;
 if(N){const a=JSON.parse(N.alarm());$('a-on').checked=a.on;$('a-t').value=String(a.h).padStart(2,'0')+':'+String(a.m).padStart(2,'0');const set=()=>{const[x,y]=($('a-t').value||'21:00').split(':');N.setAlarm($('a-on').checked,+x,+y)};$('a-on').onchange=$('a-t').onchange=set;
  const today=()=>{const d=new Date;return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0')};subs.push(()=>{const t=today();N.setWritten(mem[t]?.v?.text?.trim()?t:'')})}
 await loaded;show(on()?'busy':'off');if(N&&N.view()==='diary')$('v-diary').click();sync()});
if(N){let H=innerHeight,W0=innerWidth;addEventListener('resize',()=>{if(innerWidth!==W0){W0=innerWidth;H=innerHeight}H=Math.max(H,innerHeight);const n=document.querySelector('nav');if(n)n.style.display=innerHeight<H*.78?'none':''})}
self.openDiary=()=>$('v-diary')?.click();
self.appBack=()=>{if($('mfc')&&!$('mfc').hidden){self.closeMoney();return true}for(const i of['sc','dc','ded'])if($(i)&&!$(i).hidden){$(i).hidden=true;return true}if($('v-day').getAttribute('aria-pressed')!=='true'){$('v-day').click();scrollTo(0,0);return true}return false};
addEventListener('online',()=>sync());document.addEventListener('visibilitychange',()=>{if(!document.hidden)sync();else if(on()&&Object.values(mem).some(r=>r.dirty)){clearTimeout(timer);sync()}});setInterval(()=>{if(!document.hidden)sync()},25000);
self.__sync={sync,mem:()=>mem,merge3};
})();
