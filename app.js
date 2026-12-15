{
'use strict';
const $=s=>document.querySelector(s);
const LS={get(k,d){try{const v=localStorage.getItem('tw_'+k);return v==null?d:JSON.parse(v)}catch(e){return d}},set(k,v){try{localStorage.setItem('tw_'+k,JSON.stringify(v))}catch(e){}}};

/* ---------- i18n ---------- */
const T={
ar:{app:'تلاوتي',recs:'التسجيلات',search:'ابحث عن سورة…',loading:'جارٍ تحميل المصحف…',back:'رجوع',ready:'جاهز للتسجيل',recording:'جارٍ التسجيل',paused:'متوقف مؤقتًا',cancel:'إلغاء',listen:'استماع',pause:'إيقاف مؤقت',resume:'استئناف',next:'الآية التالية',hint:'المس أي آية لتحديدها · زر المسافة أو ↓ للآية التالية',done:'انتهى التسجيل',play:'▶ استماع بالتحسينات',stop:'■ إيقاف',redo:'تسجيل جديد',share:'مشاركة',save:'حفظ MP3',fx:'تحسين الصوت',try:'▶ تجربة',rv:'قوة الصدى',warm:'دفء الصوت',clar:'وضوح الصوت',noise:'إزالة الضجيج',level:'توحيد مستوى الصوت',trim:'قصّ الصمت في البداية والنهاية',ok:'تم',no:'لا',yes:'نعم',mecca:'مكية',medina:'مدنية',ayat:n=>n+' آية',ayahOf:(k,n)=>'الآية '+k+' من '+n,surah:'سورة ',verses:(a,b)=>a==b?'الآية '+a:'الآيات '+a+'–'+b,
 confirmCancel:'هل تريد إلغاء هذا التسجيل؟',confirmDel:'هل تريد حذف هذا التسجيل نهائيًا؟',micErr:'تعذّر الوصول إلى الميكروفون. اسمح للمتصفح باستعماله ثم أعد المحاولة.',headphones:'ضع السماعات لتسمع صوتك بالصدى دون صفير',saved:'حُفظ في التسجيلات',rendering:'جارٍ تحسين الصوت…',encoding:'جارٍ إنشاء MP3…',empty:'لا توجد تسجيلات بعد',noRec:'لا يوجد تسجيل للتجربة بعد',ready2:'الملف جاهز',
 P:{mosque:['المسجد','صدى واسع ودافئ'],haram:['الحرم','صدى عميق وطويل'],studio:['الاستوديو','صوت نقي قريب'],echo:['صدى قوي','تكرار واضح']}},
fr:{app:'Tilawati',recs:'Enregistrements',search:'Chercher une sourate…',loading:'Chargement du Coran…',back:'Retour',ready:'Prêt à enregistrer',recording:'Enregistrement',paused:'En pause',cancel:'Annuler',listen:'Écoute',pause:'Pause',resume:'Reprendre',next:'Verset suivant',hint:'Touchez un verset pour le choisir · Espace ou ↓ pour le suivant',done:'Enregistrement terminé',play:'▶ Écouter avec effets',stop:'■ Arrêter',redo:'Nouvel enregistrement',share:'Partager',save:'Enregistrer MP3',fx:'Améliorer le son',try:'▶ Essayer',rv:'Intensité de l’écho',warm:'Chaleur',clar:'Clarté',noise:'Réduire le bruit',level:'Uniformiser le volume',trim:'Couper les silences (début/fin)',ok:'OK',no:'Non',yes:'Oui',mecca:'Mecquoise',medina:'Médinoise',ayat:n=>n+' versets',ayahOf:(k,n)=>'Verset '+k+' / '+n,surah:'Sourate ',verses:(a,b)=>a==b?'Verset '+a:'Versets '+a+'–'+b,
 confirmCancel:'Annuler cet enregistrement ?',confirmDel:'Supprimer définitivement cet enregistrement ?',micErr:'Micro inaccessible. Autorisez-le dans le navigateur puis réessayez.',headphones:'Mettez un casque pour entendre l’écho sans larsen',saved:'Ajouté aux enregistrements',rendering:'Traitement du son…',encoding:'Création du MP3…',empty:'Aucun enregistrement',noRec:'Pas encore d’enregistrement à tester',ready2:'Fichier prêt',
 P:{mosque:['Mosquée','Large et chaud'],haram:['Haram','Profond et long'],studio:['Studio','Net et proche'],echo:['Écho','Répétition nette']}},
en:{app:'Tilawati',recs:'Recordings',search:'Search a surah…',loading:'Loading the Quran…',back:'Back',ready:'Ready to record',recording:'Recording',paused:'Paused',cancel:'Cancel',listen:'Monitor',pause:'Pause',resume:'Resume',next:'Next verse',hint:'Tap a verse to select it · Space or ↓ for the next one',done:'Recording finished',play:'▶ Play with effects',stop:'■ Stop',redo:'New recording',share:'Share',save:'Save MP3',fx:'Enhance sound',try:'▶ Try',rv:'Echo amount',warm:'Warmth',clar:'Clarity',noise:'Noise reduction',level:'Even out volume',trim:'Trim silence (start/end)',ok:'Done',no:'No',yes:'Yes',mecca:'Meccan',medina:'Medinan',ayat:n=>n+' verses',ayahOf:(k,n)=>'Verse '+k+' of '+n,surah:'Surah ',verses:(a,b)=>a==b?'Verse '+a:'Verses '+a+'–'+b,
 confirmCancel:'Discard this recording?',confirmDel:'Delete this recording permanently?',micErr:'Microphone unavailable. Allow it in the browser and try again.',headphones:'Use headphones to hear the echo without feedback',saved:'Saved to recordings',rendering:'Processing sound…',encoding:'Creating MP3…',empty:'No recordings yet',noRec:'Nothing recorded yet to try',ready2:'File ready',
 P:{mosque:['Mosque','Wide and warm'],haram:['Haram','Deep and long'],studio:['Studio','Clean and close'],echo:['Echo','Clear repeats']}}};
let lang=LS.get('lang','ar');
const t=k=>T[lang][k]??T.ar[k];
function applyLang(){
 document.documentElement.lang=lang;document.documentElement.dir=lang=='ar'?'rtl':'ltr';
 document.querySelectorAll('[data-t]').forEach(e=>{const v=t(e.dataset.t);if(typeof v=='string')e.textContent=v});
 document.querySelectorAll('[data-tp]').forEach(e=>e.placeholder=t(e.dataset.tp));
 document.querySelectorAll('#langs button').forEach(b=>b.classList.toggle('on',b.dataset.l==lang));
 if(Q)renderList();renderPres();fxSummary();updStatus();
}
$('#langs').onclick=e=>{const l=e.target.dataset.l;if(l){lang=l;LS.set('lang',l);applyLang()}};

/* ---------- toast & dialog ---------- */
let tt;function toast(m,ms=2600){const e=$('#toast');e.textContent=m;e.classList.add('on');clearTimeout(tt);if(ms)tt=setTimeout(()=>e.classList.remove('on'),ms)}
function ask(m){return new Promise(r=>{$('#dlgT').textContent=m;$('#dlg').classList.add('on');$('#dlgYes').onclick=()=>{$('#dlg').classList.remove('on');r(true)};$('#dlgNo').onclick=()=>{$('#dlg').classList.remove('on');r(false)}})}

/* ---------- views ---------- */
function show(id){document.querySelectorAll('.view').forEach(v=>v.classList.toggle('on',v.id==id))}
const AN=n=>String(n).replace(/\d/g,d=>'٠١٢٣٤٥٦٧٨٩'[d]);
const norm=s=>s.replace(/[ً-ٰٟۖ-ۭـ]/g,'').replace(/[ٱأإآ]/g,'ا').replace(/ى/g,'ي').replace(/ة/g,'ه');
const fmt=s=>{s=Math.max(0,Math.floor(s));return String(Math.floor(s/60)).padStart(2,'0')+':'+String(s%60).padStart(2,'0')};
const esc=s=>String(s).replace(/[&<>"']/g,c=>'&#'+c.charCodeAt(0)+';');

/* ---------- Quran ---------- */
let Q=null,S=0,cur=0;
fetch('quran.json').then(r=>r.json()).then(d=>{Q=d;renderList()}).catch(()=>{$('#list').innerHTML='<div class="empty">⚠</div>'});
function renderList(){
 const q=norm($('#q').value.trim());
 const rows=Q.map((s,i)=>[s,i]).filter(([s,i])=>!q||norm(s[0]).includes(q)||String(i+1)==q);
 $('#list').innerHTML=rows.map(([s,i])=>`<button class="su" data-i="${i}"><span class="nb">${i+1}</span><span><span class="nm">${esc(t('surah')=='سورة '?'سورة '+s[0]:s[0])}</span><small>${s[1]?t('mecca'):t('medina')} · ${t('ayat')(s[2].length)}</small></span>${i==LS.get('last',-1)?'<span class="go">●</span>':''}</button>`).join('');
}
$('#q').oninput=()=>Q&&renderList();
$('#list').onclick=e=>{const b=e.target.closest('.su');if(b)openSurah(+b.dataset.i)};

let fs=LS.get('fs',18);
function setFs(v){fs=Math.min(32,Math.max(13,v));document.documentElement.style.setProperty('--fs',fs+'px');LS.set('fs',fs)}
setFs(fs);$('#fsm').onclick=()=>setFs(fs-1);$('#fsp').onclick=()=>setFs(fs+1);

function openSurah(i){
 if(state!='idle'&&state!='review')return;
 S=i;cur=0;LS.set('last',i);
 const s=Q[i];$('#sname').textContent='سورة '+s[0];
 const bs=(i!=0&&i!=8)?'<div class="bsm">بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ</div>':'';
 $('#quran').innerHTML=`<div dir="rtl" lang="ar">${bs}<p class="txt">${s[2].map((a,k)=>`<span class="ay" data-k="${k}">${esc(a)} <i class="n">﴿${AN(k+1)}﴾</i></span> `).join('')}</p></div>`;
 $('#quran').scrollTop=0;resetIdle();setCur(0,false);show('vRead');
}
function setCur(k,scroll=true){
 const n=Q[S][2].length;cur=Math.max(0,Math.min(n-1,k));
 document.querySelectorAll('.ay').forEach((e,j)=>{e.classList.toggle('c',j==cur);e.classList.toggle('d',state=='rec'&&j<cur)});
 if(scroll){const el=document.querySelector('.ay.c'),qq=$('#quran');if(el){const r=el.getBoundingClientRect(),qr=qq.getBoundingClientRect();qq.scrollTo({top:qq.scrollTop+r.top-qr.top-qq.clientHeight*.22,behavior:'smooth'})}}
 if(state=='rec'||state=='paused')lastAyah=Math.max(lastAyah,cur);
 updStatus();
}
$('#quran').onclick=e=>{const a=e.target.closest('.ay');if(a){setCur(+a.dataset.k,false);if(state=='rec'||state=='paused')startAyah=Math.min(startAyah,cur)}};
$('#bNext').onclick=()=>setCur(cur+1);
document.addEventListener('keydown',e=>{
 if(!$('#vRead').classList.contains('on')||e.target.tagName=='INPUT'||$('#dlg').classList.contains('on'))return;
 if(e.key==' '||e.key=='ArrowDown'||e.key=='PageDown'){e.preventDefault();setCur(cur+1)}
 else if(e.key=='ArrowUp'||e.key=='PageUp'){e.preventDefault();setCur(cur-1)}
});
$('#back').onclick=async()=>{if(state=='rec'||state=='paused'){if(!await ask(t('confirmCancel')))return;await finish(false)}stopPlay();show('vList');renderList()};

/* ---------- effect params ---------- */
const PRE={mosque:{dur:3.4,decay:3,pre:.025,damp:.35,wet:.9,rev:60},haram:{dur:5.5,decay:2.4,pre:.045,damp:.28,wet:1,rev:65},studio:{dur:1.1,decay:4.5,pre:.008,damp:.5,wet:.6,rev:35},echo:{dur:2.2,decay:3.5,pre:.02,damp:.35,wet:.6,rev:55,echo:1}};
let P=Object.assign({preset:'mosque',rev:60,warm:40,clar:55,noise:true,level:true,trim:true},LS.get('fx',{}));
const saveP=()=>{LS.set('fx',P);fxSummary();if(monOn&&src)connectMonitor()};
function renderPres(){$('#pres').innerHTML=Object.keys(PRE).map(k=>`<button data-p="${k}" class="${P.preset==k?'on':''}">${t('P')[k][0]}<small>${t('P')[k][1]}</small></button>`).join('')}
$('#pres').onclick=e=>{const b=e.target.closest('button');if(!b)return;P.preset=b.dataset.p;P.rev=PRE[P.preset].rev;renderPres();syncFx();saveP()};
const SL=[['rRev','vRev','rev'],['rWarm','vWarm','warm'],['rClar','vClar','clar']];
const TG=[['tNoise','noise'],['tLevel','level'],['tTrim','trim']];
function syncFx(){SL.forEach(([r,v,k])=>{$('#'+r).value=P[k];$('#'+r).style.setProperty('--p',P[k]+'%');$('#'+v).textContent=P[k]+'%'});TG.forEach(([id,k])=>$('#'+id).classList.toggle('on',!!P[k]))}
SL.forEach(([r,v,k])=>{$('#'+r).oninput=e=>{P[k]=+e.target.value;syncFx()};$('#'+r).onchange=saveP});
TG.forEach(([id,k])=>$('#'+id).onclick=()=>{P[k]=!P[k];syncFx();saveP()});
function fxSummary(){$('#fxSum').textContent=t('P')[P.preset][0]+' · '+P.rev+'% ⌃'}
$('#fxOpen').onclick=()=>{$('#panel').classList.add('showfx');$('#fxOpen').style.display='none'};
$('#fxClose').onclick=()=>{$('#panel').classList.remove('showfx');$('#fxOpen').style.display='';stopPlay()};
$('#fxTry').onclick=()=>{if(!rawBuf){toast(t('noRec'));return}togglePlay()};

/* ---------- DSP ---------- */
const irCache={};
function makeIR(key,sr){
 const id=key+sr;if(irCache[id])return irCache[id];
 const p=PRE[key],len=Math.floor(sr*p.dur),b=new AudioBuffer({length:len,numberOfChannels:2,sampleRate:sr});
 for(let c=0;c<2;c++){const d=b.getChannelData(c);let y=0;const pre=Math.floor(p.pre*sr);
  for(let i=pre;i<len;i++){const x=(Math.random()*2-1)*Math.pow(1-(i-pre)/(len-pre),p.decay);y+=p.damp*(x-y);d[i]=y}
  for(let r=0;r<6;r++){const at=pre+Math.floor(sr*(.008+Math.random()*.06));if(at<len)d[at]+=(Math.random()*.5+.3)*(Math.random()<.5?-1:1)*.5}}
 return irCache[id]=b;
}
function chain(ctx,input,p){
 const B=(type,f,g,q)=>{const n=ctx.createBiquadFilter();n.type=type;n.frequency.value=f;if(g!=null)n.gain.value=g;if(q)n.Q.value=q;return n};
 const G=v=>{const n=ctx.createGain();n.gain.value=v;return n};
 const hp=B('highpass',75,null,.7),warm=B('lowshelf',220,p.warm/100*7-1),cl=B('peaking',3000,p.clar/100*7-1.5,.9),air=B('highshelf',8500,p.clar/100*4);
 input.connect(hp);hp.connect(warm);warm.connect(cl);cl.connect(air);
 let pre=air;
 if(p.level){const c=ctx.createDynamicsCompressor();c.threshold.value=-26;c.knee.value=12;c.ratio.value=3.5;c.attack.value=.004;c.release.value=.25;const mk=G(1.6);air.connect(c);c.connect(mk);pre=mk}
 const pr=PRE[p.preset],w=p.rev/100,out=G(1);
 const dry=G(1-w*.35);pre.connect(dry);dry.connect(out);
 const cv=ctx.createConvolver();cv.buffer=makeIR(p.preset,ctx.sampleRate);const wg=G(w*pr.wet*1.6);pre.connect(cv);cv.connect(wg);wg.connect(out);
 if(pr.echo){const dl=ctx.createDelay(1);dl.delayTime.value=.38;const fb=G(.38),lp=B('lowpass',3500),eg=G(w*.6);pre.connect(dl);dl.connect(lp);lp.connect(fb);fb.connect(dl);dl.connect(eg);eg.connect(out)}
 return out;
}
async function processBuf(raw,p){
 const sr=raw.sampleRate,n=raw.length;let d=new Float32Array(n);
 for(let c=0;c<raw.numberOfChannels;c++){const x=raw.getChannelData(c);for(let i=0;i<n;i++)d[i]+=x[i]/raw.numberOfChannels}
 const W=Math.floor(sr*.01),F=Math.ceil(n/W),rms=new Float32Array(F);
 for(let f=0;f<F;f++){let s=0,e=Math.min(n,(f+1)*W);for(let i=f*W;i<e;i++)s+=d[i]*d[i];rms[f]=Math.sqrt(s/Math.max(1,e-f*W))}
 if(p.noise){const so=Array.from(rms).sort((a,b)=>a-b),floor=so[Math.floor(F*.15)]||0,thr=Math.max(floor*3,1e-4);
  let g=1;const at=Math.exp(-1/5),rl=Math.exp(-1/12);
  for(let f=0;f<F;f++){const tg=rms[f]>thr?1:.18,k=tg>g?at:rl;const g0=g;g=tg+(g-tg)*k;const e=Math.min(n,(f+1)*W);for(let i=f*W;i<e;i++)d[i]*=g0+(g-g0)*(i-f*W)/W}}
 if(p.trim){let pk=0;for(const v of rms)pk=Math.max(pk,v);const th=Math.max(pk*.06,.003);let a=0,b=F-1;while(a<F&&rms[a]<th)a++;while(b>a&&rms[b]<th)b--;
  if(a<b){const s=Math.max(0,a*W-Math.floor(sr*.25)),e=Math.min(n,(b+1)*W+Math.floor(sr*.45));d=d.slice(s,e)}}
 const tail=p.rev>0?PRE[p.preset].dur+(PRE[p.preset].echo?1.5:0):.2;
 const off=new OfflineAudioContext(2,d.length+Math.floor(sr*tail),sr);
 const b=off.createBuffer(1,d.length,sr);b.copyToChannel(d,0);
 const s=off.createBufferSource();s.buffer=b;chain(off,s,p).connect(off.destination);s.start();
 const out=await off.startRendering();
 let pk=0;for(let c=0;c<2;c++){const x=out.getChannelData(c);for(let i=0;i<x.length;i++){const v=Math.abs(x[i]);if(v>pk)pk=v}}
 const target=p.level?.93:Math.min(1,.98/Math.max(pk,1e-6));const k=p.level?target/Math.max(pk,1e-6):target;
 if(k!=1)for(let c=0;c<2;c++){const x=out.getChannelData(c);for(let i=0;i<x.length;i++)x[i]*=k}
 return out;
}
async function toMp3(buf,prog){
 const enc=new lamejs.Mp3Encoder(2,buf.sampleRate,160),L=buf.getChannelData(0),R=buf.getChannelData(1),N=1152,parts=[];
 const cv=x=>{const o=new Int16Array(x.length);for(let i=0;i<x.length;i++){const v=Math.max(-1,Math.min(1,x[i]));o[i]=v<0?v*32768:v*32767}return o};
 for(let i=0,j=0;i<L.length;i+=N,j++){const m=enc.encodeBuffer(cv(L.subarray(i,i+N)),cv(R.subarray(i,i+N)));if(m.length)parts.push(new Uint8Array(m));if(j%300==0){prog&&prog(i/L.length);await new Promise(r=>setTimeout(r))}}
 const e=enc.flush();if(e.length)parts.push(new Uint8Array(e));
 return new Blob(parts,{type:'audio/mpeg'});
}

/* ---------- storage ---------- */
let dbp=null;
function db(){return dbp||(dbp=new Promise((res,rej)=>{try{const r=indexedDB.open('tilawati',1);r.onupgradeneeded=()=>r.result.createObjectStore('recs',{keyPath:'id',autoIncrement:true});r.onsuccess=()=>res(r.result);r.onerror=()=>rej(r.error)}catch(e){rej(e)}}))}
async function dbDo(mode,fn){const d=await db();return new Promise((res,rej)=>{const tx=d.transaction('recs',mode),st=tx.objectStore('recs'),r=fn(st);tx.oncomplete=()=>res(r&&r.result);tx.onerror=()=>rej(tx.error)})}

/* ---------- recording ---------- */
let ctx,stream,src,an,mr,chunks=[],state='idle',t0=0,acc=0,tick,rawBuf=null,rawBlob=null,monOn=false,monNode=null,startAyah=0,lastAyah=0,wl=null,hist=[],recMeta=null;
const cvs=$('#cv'),g2=cvs.getContext('2d');
function AC(){if(!ctx)ctx=new (window.AudioContext||window.webkitAudioContext)();return ctx}
function elapsed(){return acc+(state=='rec'?(performance.now()-t0)/1000:0)}
function updStatus(){
 if(!Q)return;const n=Q[S][2].length;
 const pnl=$('#panel');pnl.classList.toggle('rec',state=='rec');pnl.classList.toggle('review',state=='review');
 $('#stt').textContent=state=='rec'?t('recording'):state=='paused'?t('paused'):t('ready');
 $('#sub').textContent=t('ayahOf')(cur+1,n)+' · '+t('P')[P.preset][0];
 $('#bCancel').disabled=!(state=='rec'||state=='paused');$('#bPause').disabled=!(state=='rec'||state=='paused');
 $('#pLbl').textContent=state=='paused'?t('resume'):t('pause');
 $('#pIco').innerHTML=state=='paused'?'<path d="M7 4v16l13-8z"/>':'<rect x="6" y="5" width="4" height="14" rx="1"/><rect x="14" y="5" width="4" height="14" rx="1"/>';
 if(recMeta)$('#rvsub').textContent='سورة '+Q[recMeta.s][0]+' · '+t('verses')(recMeta.a+1,recMeta.b+1);
}
function draw(){
 const w=cvs.clientWidth,h=cvs.clientHeight,dpr=devicePixelRatio||1;if(cvs.width!=w*dpr){cvs.width=w*dpr;cvs.height=h*dpr}
 g2.setTransform(dpr,0,0,dpr,0,0);g2.clearRect(0,0,w,h);
 if(an&&state=='rec'){const a=new Float32Array(an.fftSize);an.getFloatTimeDomainData(a);let s=0;for(const v of a)s+=v*v;hist.push(Math.min(1,Math.sqrt(s/a.length)*5))}
 const bw=3,cnt=Math.floor(w/bw),off=Math.max(0,hist.length-cnt);
 g2.fillStyle='#f3d38b';
 for(let i=0;i<cnt;i++){const v=hist[off+i];const bh=v==null?2:Math.max(2,v*h*.95);const x=lang=='ar'?w-(i+1)*bw:i*bw;g2.globalAlpha=v==null?.25:.95;g2.fillRect(x,(h-bh)/2,1.8,bh)}
 g2.globalAlpha=1;
 if(state=='rec'||state=='paused'){$('#tm').textContent=fmt(elapsed());requestAnimationFrame(draw)}
}
function connectMonitor(){
 if(monNode){try{monNode.disconnect()}catch(e){}monNode=null}
 if(monOn&&src){monNode=chain(ctx,src,P);monNode.connect(ctx.destination)}
}
$('#bMon').onclick=()=>{monOn=!monOn;$('#bMon').classList.toggle('on',monOn);if(monOn)toast(t('headphones'));if(src)connectMonitor()};
$('#bRec').onclick=()=>{if(state=='rec'||state=='paused')finish(true);else start()};
$('#bPause').onclick=()=>{if(state=='rec'){mr.pause();acc=elapsed();state='paused'}else if(state=='paused'){mr.resume();t0=performance.now();state='rec';draw()}updStatus()};
$('#bCancel').onclick=async()=>{if(await ask(t('confirmCancel')))finish(false)};
async function start(){
 stopPlay();
 try{
  AC();await ctx.resume();
  stream=await navigator.mediaDevices.getUserMedia({audio:{echoCancellation:false,autoGainControl:false,noiseSuppression:!!P.noise,channelCount:1}});
 }catch(e){toast(t('micErr'),5000);return}
 src=ctx.createMediaStreamSource(stream);an=ctx.createAnalyser();an.fftSize=1024;src.connect(an);connectMonitor();
 const mt=['audio/webm;codecs=opus','audio/mp4','audio/webm','audio/ogg;codecs=opus'].find(m=>window.MediaRecorder&&MediaRecorder.isTypeSupported(m));
 mr=new MediaRecorder(stream,mt?{mimeType:mt,audioBitsPerSecond:128000}:undefined);chunks=[];
 mr.ondataavailable=e=>{if(e.data.size)chunks.push(e.data)};
 mr.start(1000);state='rec';acc=0;t0=performance.now();hist=[];startAyah=cur;lastAyah=cur;
 try{wl=await navigator.wakeLock.request('screen')}catch(e){}
 setCur(cur,true);draw();
}
function finish(keep){
 return new Promise(res=>{
  if(!mr){res();return}
  const dur=elapsed();
  mr.onstop=async()=>{
   stream.getTracks().forEach(x=>x.stop());if(monNode){try{monNode.disconnect()}catch(e){}monNode=null}
   try{src.disconnect()}catch(e){}src=null;an=null;try{wl&&wl.release()}catch(e){}wl=null;
   const blob=new Blob(chunks,{type:mr.mimeType||'audio/webm'});mr=null;
   if(!keep||dur<.5){resetIdle();res();return}
   try{rawBuf=await ctx.decodeAudioData(await blob.arrayBuffer())}catch(e){toast('⚠ '+e.message,5000);resetIdle();res();return}
   rawBlob=blob;recMeta={s:S,a:Math.min(startAyah,lastAyah),b:Math.max(startAyah,lastAyah),dur:rawBuf.duration};
   state='review';$('#rvtm').textContent=fmt(rawBuf.duration);$('#prg').style.width='0';
   document.querySelectorAll('.ay.d').forEach(e=>e.classList.remove('d'));updStatus();
   try{await dbDo('readwrite',st=>st.add({s:recMeta.s,a:recMeta.a,b:recMeta.b,dur:recMeta.dur,date:Date.now(),blob,fx:{...P}}));toast(t('saved'))}catch(e){}
   res();
  };
  mr.stop();state='stopping';
 });
}
function resetIdle(){state='idle';acc=0;hist=[];rawBuf=null;recMeta=null;$('#tm').textContent='00:00';updStatus();requestAnimationFrame(draw)}
$('#bRedo').onclick=()=>{stopPlay();resetIdle()};

/* ---------- playback & export ---------- */
let player=null,pst=0,pdur=0,busy=false;
function stopPlay(){if(player){try{player.onended=null;player.stop()}catch(e){}player=null}$('#bPlay').textContent=t('play');$('#fxTry').textContent=t('try')}
async function render(buf,p){toast(t('rendering'),0);try{return await processBuf(buf,p)}finally{$('#toast').classList.remove('on')}}
async function togglePlay(buf=rawBuf,p=P,bar=$('#prg')){
 if(player){stopPlay();return}
 if(busy)return;busy=true;
 try{AC();await ctx.resume();const out=await render(buf,p);
  player=ctx.createBufferSource();player.buffer=out;player.connect(ctx.destination);player.start();pst=ctx.currentTime;pdur=out.duration;
  $('#bPlay').textContent=t('stop');$('#fxTry').textContent=t('stop');
  player.onended=()=>{stopPlay();bar&&(bar.style.width='0')};
  const step=()=>{if(!player)return;bar&&(bar.style.width=Math.min(100,(ctx.currentTime-pst)/pdur*100)+'%');requestAnimationFrame(step)};step();
 }catch(e){toast('⚠ '+e.message,5000)}finally{busy=false}
}
$('#bPlay').onclick=()=>togglePlay();
function fname(m){const s=Q[m.s][0],r=m.a==m.b?String(m.a+1):(m.a+1)+'-'+(m.b+1);return ('تلاوة سورة '+s+' '+r).replace(/[^\p{L}\p{N} ._-]/gu,'')+'.mp3'}
async function exportMp3(buf,p,meta){
 if(busy)return null;busy=true;
 try{const out=await render(buf,p);toast(t('encoding'),0);const b=await toMp3(out,f=>toast(t('encoding')+' '+Math.round(f*100)+'%',0));toast(t('ready2'));return new File([b],fname(meta),{type:'audio/mpeg'})}
 catch(e){toast('⚠ '+e.message,5000);return null}finally{busy=false}
}
function download(f){const u=URL.createObjectURL(f),a=document.createElement('a');a.href=u;a.download=f.name;document.body.appendChild(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(u),60000)}
async function share(f){try{if(navigator.canShare&&navigator.canShare({files:[f]})){await navigator.share({files:[f],title:f.name});return}}catch(e){if(e.name=='AbortError')return}download(f)}
$('#bSave').onclick=async()=>{if(!rawBuf)return;stopPlay();const f=await exportMp3(rawBuf,P,recMeta);f&&download(f)};
$('#bShare').onclick=async()=>{if(!rawBuf)return;stopPlay();const f=await exportMp3(rawBuf,P,recMeta);f&&share(f)};

/* ---------- recordings list ---------- */
const IC={play:'<path d="M7 4v16l13-8z"/>',stop:'<rect x="6" y="6" width="12" height="12" rx="1"/>',dl:'<path d="M12 15V3"/><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><path d="m7 10 5 5 5-5"/>',del:'<path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"/>'};
let recItems=[];
async function renderRecs(){
 try{recItems=(await dbDo('readonly',st=>st.getAll())||[]).sort((a,b)=>b.date-a.date)}catch(e){recItems=[]}
 $('#recs').innerHTML=recItems.length?recItems.map((r,i)=>`<div class="ri"><div><span class="nm">سورة ${esc(Q[r.s][0])}</span><small>${t('verses')(r.a+1,r.b+1)} · ${fmt(r.dur)} · ${new Date(r.date).toLocaleDateString(lang=='ar'?'ar-MA':lang)}</small></div><div class="acts"><button data-a="play" data-i="${i}" aria-label="play"><svg viewBox="0 0 24 24">${IC.play}</svg></button><button data-a="dl" data-i="${i}" aria-label="mp3"><svg viewBox="0 0 24 24">${IC.dl}</svg></button><button data-a="del" data-i="${i}" aria-label="delete"><svg viewBox="0 0 24 24">${IC.del}</svg></button></div></div>`).join(''):`<div class="empty">${t('empty')}</div>`;
}
async function bufOf(r){AC();return ctx.decodeAudioData(await r.blob.arrayBuffer())}
$('#recs').onclick=async e=>{
 const b=e.target.closest('button');if(!b)return;const r=recItems[+b.dataset.i];
 if(b.dataset.a=='play'){if(player){stopPlay();renderRecs();return}try{await togglePlay(await bufOf(r),r.fx||P,null);b.innerHTML=`<svg viewBox="0 0 24 24">${IC.stop}</svg>`}catch(x){toast('⚠ '+x.message)}}
 else if(b.dataset.a=='dl'){try{const f=await exportMp3(await bufOf(r),r.fx||P,r);f&&download(f)}catch(x){toast('⚠ '+x.message)}}
 else if(b.dataset.a=='del'){if(await ask(t('confirmDel'))){await dbDo('readwrite',st=>st.delete(r.id));renderRecs()}}
};
$('#toRecs').onclick=()=>{if(!Q)return;show('vRecs');renderRecs()};
$('#back2').onclick=()=>{stopPlay();show('vList')};

/* ---------- init ---------- */
renderPres();syncFx();applyLang();requestAnimationFrame(draw);
if('serviceWorker' in navigator&&location.protocol=='https:')navigator.serviceWorker.register('sw.js').catch(()=>{});
}
