const HUEW=[150,330,265,205,25,95];
const P={star:'<path d="M12 2.8c.9 0 1.3 1.1 2.4 3.9 2.9.3 4.1.4 4.4 1.3.3.9-.6 1.6-2.8 3.5.8 2.8 1.1 4 .3 4.600-.8.600-1.800-.100-4.300-1.600-2.500 1.500-3.500 2.200-4.300 1.600-.8-.600-.5-1.800.3-4.600-2.200-1.900-3.100-2.600-2.800-3.500.3-.900 1.500-1 4.400-1.300C10.700 3.900 11.100 2.800 12 2.8Z"/>',book:'<path d="M12 6.500C10 4.800 7 4.300 4.500 5c-1 .3-1.500.9-1.500 2v10c0 1.100 1 1.600 2 1.400 2.500-.5 5 .1 7 1.600 2-1.500 4.500-2.100 7-1.600 1 .2 2-.3 2-1.400V7c0-1.100-.5-1.700-1.500-2-2.500-.7-5.500-.2-7.500 1.500Zm0 0V19"/>',users:'<circle cx="9" cy="8" r="3.8"/><rect x="2.5" y="13.500" width="13" height="7" rx="3.500"/><path d="M16 4.800a3.500 3.500 0 0 1 0 6.400M18.500 14c2 .8 3 2.300 3 4.500"/>',flag:'<path d="M5.500 21V4.500C9 2.500 12 6 17 4.500c1.200-.4 2 .2 2 1.400v6.600c0 .8-.4 1.200-1.100 1.500-5 1.700-8-1.800-12.400.3"/>',mosque:'<path d="M5 21v-6.500c-1.500-4.500 4-5.500 7-9 3 3.500 8.500 4.500 7 9V21ZM10 21v-3a2 2 0 0 1 4 0v3M12 5.500v-3M2.500 21h19"/>',five:'<rect x="4" y="9" width="4" height="10" rx="2"/><rect x="10" y="9" width="4" height="10" rx="2"/><rect x="16" y="9" width="4" height="10" rx="2"/><path d="M3 6.500Q12 1 21 6.500ZM3 21.500h18"/>',wing:'<path d="M3.500 17C4 9 10 4 20 4c1.500 0 1.500 1.500 0 2.500l-3 2c3 0 3 1.500 1 3-1 .8-2 1-3.500 1 2 .5 2 2 0 3.500-3 2.500-7 3-11 1Z"/>',castle:'<path d="M4 19V6q0-1 1-1h1.500v3h3V5h5v3h3V5H19q1 0 1 1v13q0 2-2 2H6q-2 0-2-2ZM10 21v-4a2 2 0 0 1 4 0v4"/>',lamp:'<path d="M12 3a6.500 6.500 0 0 1 4 11.600c-1 .9-1 1.400-1.200 2.400H9.200c-.2-1-.2-1.500-1.200-2.400A6.500 6.500 0 0 1 12 3ZM9.500 21h5"/>',moon:'<path d="M20 14.500c.6-.3 1 .3.700 1A9.500 9.500 0 1 1 8.500 3.300c.7-.3 1.300.1 1 .7a8 8 0 0 0 10.500 10.500Z"/>',quote:'<rect x="3" y="4" width="18" height="15" rx="6"/><path d="M8 10h8M8 14h3M14 14h2"/>',list:'<rect x="3" y="3.500" width="18" height="17" rx="6"/><path d="M8 8.500h8M8 12h8M8 15.500h5"/>',hint:'<path d="M14 4.500q1.500-1.500 3 0L19.500 7q1.500 1.500 0 3L11 18.500 5 19l.5-6ZM4 22h16"/>',broom:'<path d="M20 4l-7 7M9 9l6 6q-2 7-9 6-4-2-3-6 3 0 6-6Z"/>',skip:'<path d="M15 7.500v9q0 2-1.700 1L6 13q-1.500-1 0-2l7.300-4.500q1.700-1 1.700 1ZM18.500 6v12" transform="rotate(180 12 12)"/>',back:'<path d="M9 5l7 7-7 7"/>',note:'<path d="M9 18V6.5l10-2V16"/><ellipse cx="6.2" cy="18" rx="2.9" ry="2.4"/><ellipse cx="16.2" cy="16" rx="2.9" ry="2.4"/>',coin:'<circle cx="12" cy="12" r="9"/><path d="M12 7q1 4 5 5-4 1-5 5-1-4-5-5 4-1 5-5Z"/>',snd:'<path d="M11 5.2 6.8 8.8H3.6v6.4h3.2L11 18.8V5.2Z"/><path d="M14.8 8.9a4.6 4.6 0 0 1 0 6.2M17.6 6a8.6 8.6 0 0 1 0 12"/>'};
const ic=n=>'<svg viewBox="0 0 24 24">'+P[n]+'</svg>',$=id=>document.getElementById(id),W=5;
/* لغة التطبيق: الصفحة جوه iframe نفس الأصل — نقرأ lang من مستند التطبيق، ولو مش متاح من التخزين */
function kzLg(){try{var d=window.parent&&window.parent.document;var a=d&&d.documentElement&&(d.documentElement.getAttribute('lang')||d.documentElement.lang);if(a)return a==='en'?'en':'ar'}catch(e){}
 try{var st=JSON.parse(localStorage.rafiq_v1||'{}');if(st&&st.lang==='en')return 'en'}catch(e){}return 'ar'}
/* أرقام عربية-هندية في العربي، لاتينية في الإنجليزي */
var ARD='٠١٢٣٤٥٦٧٨٩';
function dg(v){var t=String(v==null?'':v);return kzLg()==='en'?t:t.replace(/[0-9]/g,function(d){return ARD[+d]})}
/* عملة الجنيه المصري: صورة شادي نفسها مقصوصة دايرة (assets/www/kanz/coin.png) — قابلة للضغط */
function coinBtn(){return '<button type="button" class="coinb" id="coinBtn" aria-label="جنيه مصري"><img src="coin.png" alt="" width="26" height="26"></button>'}
/* دوسة العملة: عرض كبير للعملة وفلوس اللاعب مكتوبة عليها */
var COINOV=null;
function coinClose(){if(!COINOV)return;try{COINOV.remove()}catch(e){}COINOV=null;
 window.removeEventListener('popstate',coinClose);document.removeEventListener('keydown',coinEsc);}
function coinEsc(e){if(e&&e.key==='Escape')coinClose()}
function coinTap(){try{sfx('tap')}catch(e){}
 if(COINOV){coinClose();return}
 var ov=document.createElement('div');ov.className='coinov';
 var en=kzLg()==='en';
 ov.innerHTML='<div class="coinbig" role="dialog" aria-modal="true" aria-label="'+(en?'Your points':'نقاطك')+'"><img src="coin.png" alt="'+(en?'Egyptian pound coin':'عملة الجنيه المصري')+'">'
  +'<span class="cointag"><em>'+(en?'Your points':'نقاطك')+'</em><b>'+ptsTxt()+'</b></span></div>';
 document.body.appendChild(ov);COINOV=ov;
 ov.addEventListener('click',function(e){if(!e.target.closest('.coinbig'))coinClose()});
 document.addEventListener('keydown',coinEsc);
 try{history.pushState({coinov:1},'');window.addEventListener('popstate',coinClose)}catch(e){}
}
const Q=BANK.map(b=>({name:b[0],icon:b[1],secrets:b[2].split(','),q:b[3].split(';').map(x=>x.split(':'))})).concat(GEN.map(b=>({name:b[0],icon:b[1],secrets:b[2].split(','),q:b[3]})));
const N=c=>Math.max(10,Math.floor(Q[c].q.length/4)),ALL=Q.reduce((a,c,i)=>a+N(i),0),HUE=[150,205,35,5,180,265,225,20,95,240,165,300];
let S={pts:100,done:{},daily:''};try{Object.assign(S,JSON.parse(localStorage.kanz||'{}'))}catch(e){}
const save=()=>{try{localStorage.kanz=JSON.stringify(S)}catch(e){}};
/* ===== الصوت: مؤثرات صوتية قصيرة بس — مفيش موسيقى في اللعبة ===== */
const KZS={get on(){try{return localStorage.kanz_snd!=='0'}catch(e){return true}},set on(v){try{localStorage.kanz_snd=v?'1':'0'}catch(e){}}};
const AUD={};
function sfx(n){if(!KZS.on||!n)return;try{let a=AUD[n];
 if(!a){a=AUD[n]=new Audio('snd/'+n+'.mp3');a.preload='auto';a.volume=.75}
 if(!a.paused&&a.currentTime>0){const c=a.cloneNode(true);c.volume=a.volume;c.play().catch(()=>{});return}
 a.currentTime=0;a.play().catch(()=>{})}catch(e){}}
function sndSet(v){KZS.on=!!v;if(KZS.on)sfx('tap');if(G)play();else home()}

let G=null,sel=[],down=false;
function rng(s){return()=>(s=(s*16807)%2147483647)/2147483647}
// مسار يمر بكل الخانات مرة واحدة (backbite) ثم يُقسم على الكلمات
function path(h,r){let p=[];for(let y=0;y<h;y++)for(let x=0;x<W;x++)p.push(y*W+(y%2?W-1-x:x));
 const near=(a,b)=>Math.abs(a%W-b%W)+Math.abs((a/W|0)-(b/W|0))==1;
 for(let k=0;k<600;k++){if(r()<.5)p.reverse();const e=p[p.length-1],n=p.map((c,i)=>i).filter(i=>i<p.length-2&&near(p[i],e));if(!n.length)continue;const i=n[r()*n.length|0];p=p.slice(0,i+1).concat(p.slice(i+1).reverse())}return p}
function make(c,l,daily){const seed=daily?+daily.replace(/-/g,''):(c+1)*1000+l*37+5,r=rng(seed),C=Q[c],secret=C.secrets[l%C.secrets.length];
 const start=(l*4)%C.q.length,order=C.q.map((q,i)=>C.q[(start+i)%C.q.length]);let words=[],len=secret.length;
 for(const [w,t] of order){if(words.length<4&&len+w.length<=32&&!words.some(x=>x.w==w)){words.push({w,t,found:false,shown:0});len+=w.length}}
 const h=Math.ceil(len/W),p=path(h,r),cells=Array(h*W).fill(null);let at=0;
 for(const x of words){x.cells=p.slice(at,at+x.w.length);x.cells.forEach((k,i)=>cells[k]={ch:x.w[i]});at+=x.w.length}
 const sec=p.slice(at,at+secret.length),mix=[...secret];sec.map(k=>k).sort((a,b)=>a-b).forEach((k,i)=>cells[k]={ch:mix[(i+1)%mix.length],sec:true});
 const own={};words.forEach((x,wi)=>x.cells.forEach(k=>{own[k]=wi}));
 G={c,l,daily,words,cells,own,secret,stage:false,got:'',dim:false,msg:''};sel=[];play()}
function home(){G=null;const total=Object.values(S.done).reduce((a,b)=>a+b,0);
 $('m').innerHTML=`<div class="bar"><span class="cap gold">${coinBtn()}${ptsTxt()}</span><span class="grow"></span><span class="cap">${dg(total)} / ${dg(ALL)} مرحلة</span></div>
 <div class="hero"><img src="icon.svg" alt="" width="96"><h1>كنز الحروف</h1><p>اكتشف الكلمات ثم افتح كلمة السر الكبرى</p><button class="go" id="daily">${S.daily==today()?'تم تحدي اليوم ✓':'التحدي اليومي +'+dg(50)}</button></div>
 <div class="cats">${Q.map((c,i)=>`<button class="cat" data-c="${i}" style="--h:${HUE[i]}"><i>${ic(c.icon)}</i><b>${c.name}</b><small>المرحلة ${dg(Math.min((S.done[i]||0)+1,N(i)))} من ${dg(N(i))}</small></button>`).join('')}</div>`}
const today=()=>new Date().toLocaleDateString('en-CA');
function play(){const C=Q[G.c],left=G.words.filter(w=>!w.found);
 $('m').innerHTML=`<div class="bar"><span class="cap prog">${G.daily?'يومي':dg(G.l+1)+' / '+dg(N(G.c))}</span><span class="cap grow">${G.daily?'التحدي اليومي':C.name}</span><span class="cap gold">${coinBtn()}${ptsTxt()}</span><button class="cap sndb${KZS.on?'':' off'}" id="snd" aria-label="المؤثرات الصوتية">${ic('snd')}</button></div>
 <div class="meter"><u style="width:${(4-left.length+(G.got==G.secret))/5*100}%"></u></div>
 <div class="msg">${G.msg||(G.stage?'كلمة السر الكبرى: '+[...G.secret].map((x,i)=>G.got[i]||'◻').join(' '):'اسحب على الحروف المتجاورة')}</div>
 <div class="grid">${G.cells.map((c,i)=>!c?'<div class="c e">✦</div>':`<div class="c ${c.f?'f':''} ${G.dim&&c.sec&&!G.stage?'x':''} ${c.h?'h':''}" ${(G.own&&G.own[i]!=null)?'style="--wh:'+HUEW[G.own[i]%HUEW.length]+'"':''} data-i="${i}">${c.ch}</div>`).join('')}</div>
 ${G.stage?'<div class="w"><span>رتب الحروف غير المستخدمة لتكوين كلمة السر</span></div>':''}
 ${G.words.map(w=>`<div class="w ${w.found?'d':''}"><span class="${w.t[0]=='﴿'?'q':''}">${w.t}</span><b>${w.found?w.w:[...w.w].map((x,i)=>i<w.shown?x:'•').join(' ')}</b></div>`).join('')}
 <div class="tools"><button id="hint">${ic('hint')}كشف حرف · ${dg(20)}</button><button id="dim">${ic('broom')}إخفاء الزائد · ${dg(30)}</button><button id="skip">${ic('skip')}تخطي · ${dg(60)}</button></div>`}
const bal=()=>(S.pts||0)+(Number(window.__kzAdj)||0);
const pts=()=>window.__kzInf?'∞':String(bal());
const ptsTxt=()=>dg(pts());
function pay(n){if(window.__kzInf)return true;if(bal()<n){G.msg='نقاطك لا تكفي';play();return false}S.pts-=n;save();return true}
function win(skipped){sfx('win');const d=G.daily;if(!skipped){S.pts+=d?50:25}if(d)S.daily=d;else S.done[G.c]=Math.max(S.done[G.c]||0,G.l+1);save();
 $('m').insertAdjacentHTML('beforeend',`<div class="pop"><div><p>${skipped?'تخطيت المرحلة':'فتحت الكنز! +'+dg(d?50:25)+' نقطة'}</p><h2>${G.secret}</h2><p>كلمة السر الكبرى</p><button class="go" id="next">${d||G.l>=N(G.c)-1?'الرئيسية':'المرحلة التالية'}</button></div></div>`)}
function check(){const s=sel.map(i=>G.cells[i].ch).join('');const w=G.words.find(x=>!x.found&&x.w==s);
 if(w&&w.cells.every(k=>sel.includes(k))){w.found=true;sel.forEach(k=>{G.cells[k].f=true;G.cells[k].h=false});S.pts+=10;save();G.msg='أحسنت! '+w.w+' +'+dg(10);G.stage=G.words.every(x=>x.found);if(G.stage){G.msg='';sfx('lvl')}else sfx('ok');}
 else{G.msg=w?'الكلمة صحيحة لكن من مكان آخر':'';if(sel.length>1)sfx('bad')}sel=[];play()}
function touch(i){const c=G.cells[i];if(!c||c.f)return;
 if(G.stage){if(c.ch==G.secret[G.got.length]){G.got+=c.ch;c.f=true;G.msg='';play();if(G.got==G.secret)win()}return}
 const last=sel[sel.length-1];if(sel.includes(i))return;if(sel.length&&Math.abs(i%W-last%W)+Math.abs((i/W|0)-(last/W|0))!=1)return;
 sel.push(i);const el=document.querySelector(`[data-i="${i}"]`);el.classList.add('s');document.querySelector('.msg').textContent=sel.map(k=>G.cells[k].ch).join('')}
addEventListener('pointerdown',e=>{const c=e.target.closest('[data-i]');if(c){e.preventDefault();sfx('tap');c.releasePointerCapture?.(e.pointerId);down=true;sel=[];touch(+c.dataset.i)}});
addEventListener('pointermove',e=>{if(!down||!G||G.stage)return;const el=document.elementFromPoint(e.clientX,e.clientY)?.closest('[data-i]');if(el){const i=+el.dataset.i;if(i==sel[sel.length-2]){document.querySelector(`[data-i="${sel.pop()}"]`).classList.remove('s')}else touch(i)}});
addEventListener('pointerup',()=>{if(down){down=false;if(G&&!G.stage&&sel.length)check()}});
addEventListener('click',e=>{const b=e.target.closest('button');if(!b)return;
 if(b.id=='coinBtn'){coinTap();return}
 if(b.id=='snd'){sndSet(!KZS.on);return}
 if(b.dataset.c!=null){sfx('tap');const c=+b.dataset.c;make(c,Math.min(S.done[c]||0,N(c)-1))}
 else if(b.id=='daily'){if(S.daily!=today()){const d=today(),n=+d.replace(/-/g,'');make(n%10,n%7,d)}}
 else if(b.id=='home')home();
 else if(b.id=='next'){sfx('tap');G.daily||G.l>=N(G.c)-1?home():make(G.c,G.l+1)}
 else if(b.id=='hint'&&!G.stage){const w=G.words.find(x=>!x.found&&x.shown<x.w.length);if(!pay(20))sfx('bad');if(w&&pay(20)){sfx('tap');G.cells[w.cells[w.shown]].h=true;w.shown++;G.msg='';play()}}
 else if(b.id=='dim'&&!G.stage&&!G.dim&&(pay(30)?(sfx('tap'),1):(sfx('bad'),0))){G.dim=true;G.msg='';play()}
 else if(b.id=='skip'&&(pay(60)?(sfx('tap'),1):(sfx('bad'),0)))win(true)});
home();
window.kzRefresh=function(){try{if(G)play();else home()}catch(e){}};
