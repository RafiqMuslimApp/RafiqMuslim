/* ===== دفتر التدبر (رفيق المسلم) =====
 * دفتر شخصي: خواطر على آية أو حديث + ركن الشكر. كل المحتوى من المستخدم، لا يوجد نص مُعدّ سلفًا.
 * التخزين: localStorage بالمفتاح rm_tadabbur_v1 (يدخل النسخة الاحتياطية لأنه يبدأ بـ rm_). كله على الجهاز بلا إنترنت.
 */
(function(){
"use strict";
var KEY="rm_tadabbur_v1",DKEY="rm_tadabbur_draft";
var st=load(),ed=null,ask="",q="",flt="all";
var KINDS={a:"آية",h:"حديث",o:"خاطرة حرة"};
var LOGO='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 3.5h11.5a2 2 0 0 1 2 2V20a1 1 0 0 1-1 1H6.5A2.5 2.5 0 0 1 4 18.5v-13a2 2 0 0 1 1-2z"/><path d="M8 3.5V21"/><path d="M13.2 7.6l.9 1.9 2 .3-1.5 1.4.4 2-1.8-1-1.8 1 .4-2-1.5-1.4 2-.3z"/><path d="M11 16.6h4.4"/></svg>';
var HEART='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 21s-7.5-4.6-9.5-9.2C1.2 8.6 3 5.5 6.1 5.5c2 0 3.4 1.1 4.2 2.4l1.7 2.6 1.7-2.6c.8-1.3 2.2-2.4 4.2-2.4 3.1 0 4.9 3.1 3.6 6.3C19.5 16.4 12 21 12 21z"/></svg>';
var PIN='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M14.5 2.8l6.7 6.7-2.3.6-3.2 3.2.3 4.6-1.4 1.4-3.7-3.7-5.3 5.3-1-1 5.3-5.3L6.2 10.9l1.4-1.4 4.6.3 3.2-3.2z"/></svg>';
var PLUS='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" aria-hidden="true"><path d="M12 5v14M5 12h14"/></svg>';

function load(){
  var o={r:[],g:[],t:"r"};
  try{var r=JSON.parse(localStorage.getItem(KEY)||"null");if(r&&typeof r==="object"){if(Array.isArray(r.r))o.r=r.r.filter(function(x){return x&&x.id;});if(Array.isArray(r.g))o.g=r.g.filter(function(x){return x&&x.id;});if(r.t==="g")o.t="g";}}catch(e){}
  return o;
}
function save(){try{localStorage.setItem(KEY,JSON.stringify(st));}catch(e){}}
function esc(s){return String(s==null?"":s).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c];});}
function ad(n){return String(n).replace(/\d/g,function(d){return "٠١٢٣٤٥٦٧٨٩".charAt(+d);});}
function uid(){return Date.now().toString(36)+Math.random().toString(36).slice(2,6);}
function nrm(s){return String(s||"").replace(/[\u064B-\u065F\u0670\u0640]/g,"").replace(/[إأآ]/g,"ا").replace(/ى/g,"ي").replace(/ة/g,"ه").toLowerCase();}
function dKey(ts){var d=new Date(ts);return d.getFullYear()+"-"+(d.getMonth()+1)+"-"+d.getDate();}
function fmt(ts,withTime){
  var d=new Date(ts),o;
  try{o=d.toLocaleDateString("ar-SA-u-ca-islamic-umalqura-nu-arab",{day:"numeric",month:"long",year:"numeric"});}catch(e){o="";}
  if(!o||/Invalid/.test(o)){try{o=d.toLocaleDateString("ar-EG",{day:"numeric",month:"long",year:"numeric"});}catch(e2){o=d.toDateString();}}
  if(withTime){try{o+=" · "+d.toLocaleTimeString("ar-EG",{hour:"numeric",minute:"2-digit"});}catch(e3){}}
  return o;
}
function dayLabel(ts){
  var k=dKey(ts),n=new Date(),y=new Date(n.getTime()-864e5);
  if(k===dKey(n.getTime()))return "اليوم";if(k===dKey(y.getTime()))return "أمس";return fmt(ts);
}
function toastM(m){try{if(typeof toast==="function")toast(m);}catch(e){}}
function copy(t){
  try{if(navigator.clipboard&&navigator.clipboard.writeText){navigator.clipboard.writeText(t).then(function(){toastM("تم النسخ");},function(){fb(t);});return;}}catch(e){}
  fb(t);
}
function fb(t){var a=document.createElement("textarea");a.value=t;a.setAttribute("readonly","");a.style.cssText="position:fixed;opacity:0;top:0";document.body.appendChild(a);a.select();try{document.execCommand("copy");toastM("تم النسخ");}catch(e){}a.remove();}
function shareTxt(x){
  var s="";
  if(x.q)s+="«"+x.q+"»"+(x.ref?" ["+x.ref+"]":"")+"\n\n";
  s+=x.n+"\n\n— من دفتر التدبر · رفيق المسلم";
  return s;
}

/* ---------- العرض ---------- */
function logo(){return '<span class="td-logo">'+LOGO+'</span>';}
function hero(){
  return '<div class="td-hero">'+logo()+'<div><h1>دفتر التدبر</h1><p class="td-lead">اكتب خاطرتك على آية أو حديث، ودوّن نِعَم الله عليك.</p></div></div>';
}
function streak(){
  var days={},i,n=0,c=new Date();
  st.g.forEach(function(x){days[dKey(x.ts)]=1;});
  if(!days[dKey(c.getTime())])c=new Date(c.getTime()-864e5);
  for(i=0;i<3650;i++){if(days[dKey(c.getTime())]){n++;c=new Date(c.getTime()-864e5);}else break;}
  return n;
}
function emptyBox(t){return '<div class="td-em">'+LOGO+'<div>'+t+'</div></div>';}
function itemCard(x){
  var tg=KINDS[x.k]||KINDS.o,a=ask==="d"+x.id;
  return '<article class="td-it '+esc(x.k||"o")+(x.pin?" pin":"")+'" data-id="'+x.id+'">'+
    '<div class="td-top"><span class="td-tg">'+tg+'</span><span>'+esc(fmt(x.ts))+'</span>'+(x.pin?'<span class="td-pn" aria-label="مثبّتة">'+PIN+'</span>':'')+'</div>'+
    (x.q?'<blockquote class="td-q sel-ok">'+esc(x.q)+(x.ref?'<small>'+esc(x.ref)+'</small>':'')+'</blockquote>':'')+
    '<p class="td-n sel-ok">'+esc(x.n)+'</p>'+
    '<div class="td-ac"><button type="button" data-td-pin="'+x.id+'" class="'+(x.pin?"on":"")+'">'+(x.pin?"إلغاء التثبيت":"تثبيت")+'</button>'+
    '<button type="button" data-td-ed="'+x.id+'">تعديل</button><button type="button" data-td-cp="'+x.id+'">نسخ</button>'+
    '<button type="button" data-td-del="'+x.id+'" class="'+(a?"ask":"")+'">'+(a?"اضغط للتأكيد":"حذف")+'</button></div></article>';
}
function filtered(){
  var qq=nrm(q.trim());
  return st.r.filter(function(x){
    if(flt==="a"||flt==="h"||flt==="o"){if(x.k!==flt)return false;}
    if(flt==="pin"&&!x.pin)return false;
    if(qq&&nrm((x.q||"")+" "+(x.ref||"")+" "+(x.n||"")).indexOf(qq)<0)return false;
    return true;
  }).sort(function(a,b){return (b.pin?1:0)-(a.pin?1:0)||b.ts-a.ts;});
}
function listHTML(){
  var L=filtered();
  if(!st.r.length)return emptyBox("دفترك فارغ.<br>ابدأ بأول خاطرة تكتبها بعد قراءة آية أو حديث.");
  if(!L.length)return emptyBox("لا توجد نتائج مطابقة.");
  return L.map(itemCard).join("");
}
function filters(){
  return [["all","الكل"],["a","آيات"],["h","أحاديث"],["o","حرّة"],["pin","المثبّتة"]].map(function(f){
    return '<button type="button" class="chip'+(flt===f[0]?" on":"")+'" data-td-f="'+f[0]+'">'+f[1]+'</button>';}).join("");
}
function editor(){
  var x=ed&&ed!=="new"?find(ed):null,dr=x||draft();
  var k=dr.k||"a";
  return hero()+'<div class="td-fm" id="td-fm"><label>نوع الخاطرة</label><div class="td-kd">'+
    ["a","h","o"].map(function(c){return '<button type="button" class="chip'+(k===c?" on":"")+'" data-td-k="'+c+'">'+KINDS[c]+'</button>';}).join("")+'</div>'+
    '<div id="td-qw"'+(k==="o"?' hidden':'')+'><label id="td-ql">'+(k==="h"?"نص الحديث":"نص الآية")+' (اختياري)</label><textarea id="td-q" class="sel-ok" rows="3" placeholder="'+(k==="h"?"اكتب الحديث أو انسخه هنا":"اكتب الآية أو انسخها هنا")+'">'+esc(dr.q||"")+'</textarea>'+
    '<label>المرجع (اختياري)</label><input id="td-r" type="text" value="'+esc(dr.ref||"")+'" placeholder="'+(k==="h"?"مثال: رواه البخاري":"مثال: سورة البقرة، آية ٢٥٥")+'"></div>'+
    '<label>خاطرتك وتدبّرك</label><textarea id="td-n" class="big sel-ok" rows="6" maxlength="4000" placeholder="ماذا لفت نظرك؟ وما الذي تأمّلته أو ستعمل به؟">'+esc(dr.n||"")+'</textarea><div class="td-cnt" id="td-c"></div>'+
    '<div class="td-fa"><button type="button" class="btn" data-td-cx="1">إلغاء</button><button type="button" class="btn pri" data-td-sv="1">'+(x?"حفظ التعديل":"حفظ الخاطرة")+'</button></div></div>';
}
function draft(){try{var d=JSON.parse(localStorage.getItem(DKEY)||"null");if(d&&typeof d==="object"&&ed==="new")return d;}catch(e){}return {k:"a"};}
function find(id){for(var i=0;i<st.r.length;i++)if(st.r[i].id===id)return st.r[i];return null;}

function tabs(){
  return '<div class="td-tabs" role="tablist">'+
   '<button type="button" role="tab" class="chip'+(st.t==="r"?" on":"")+'" data-td-t="r" aria-selected="'+(st.t==="r")+'">الخواطر <small>'+ad(st.r.length)+'</small></button>'+
   '<button type="button" role="tab" class="chip'+(st.t==="g"?" on":"")+'" data-td-t="g" aria-selected="'+(st.t==="g")+'">ركن الشكر <small>'+ad(st.g.length)+'</small></button></div>';
}
function reflections(){
  return '<button type="button" class="btn td-add" data-td-new="1">'+PLUS+'<span>اكتب خاطرة جديدة</span></button>'+
    (st.r.length?'<div class="td-bar"><input id="td-s" type="search" placeholder="ابحث في خواطرك…" value="'+esc(q)+'"></div><div class="td-fl">'+filters()+'</div>':'')+
    '<div id="td-list">'+listHTML()+'</div>';
}
function gratitude(){
  var today=0,k=dKey(Date.now()),h="",last="";
  st.g.forEach(function(x){if(dKey(x.ts)===k)today++;});
  h+='<div class="td-stats"><div class="td-st"><b>'+ad(today)+'</b><span>اليوم</span></div><div class="td-st"><b>'+ad(st.g.length)+'</b><span>إجمالي النِّعَم</span></div><div class="td-st"><b>'+ad(streak())+'</b><span>أيام متتالية</span></div></div>';
  h+='<div class="td-gi"><input id="td-g" type="text" maxlength="300" placeholder="الحمد لله على…"><button type="button" class="btn" data-td-ga="1">أضف</button></div>';
  if(!st.g.length)return h+emptyBox("ركن الشكر فارغ.<br>اكتب نعمة واحدة على الأقل كل يوم، ﴿لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ﴾.");
  st.g.slice().sort(function(a,b){return b.ts-a.ts;}).forEach(function(x){
    var d=dKey(x.ts);
    if(d!==last){last=d;h+='<div class="td-gh">'+dayLabel(x.ts)+'<small>'+(dayLabel(x.ts)==="اليوم"||dayLabel(x.ts)==="أمس"?esc(fmt(x.ts)):"")+'</small></div>';}
    var a=ask==="g"+x.id;
    h+='<div class="td-gr"><i>'+HEART+'</i><p class="sel-ok">'+esc(x.t)+'</p><button type="button" data-td-gd="'+x.id+'" class="'+(a?"ask":"")+'">'+(a?"تأكيد؟":"حذف")+'</button></div>';
  });
  return h;
}
function page(){
  if(ed)return editor();
  return hero()+tabs()+(st.t==="g"?gratitude():reflections())+
    '<div class="td-note">كل ما تكتبه هنا محفوظ على جهازك فقط، ويدخل في النسخة الاحتياطية للتطبيق. هذا دفتر شخصي للتأمل، وليس مرجعًا في التفسير أو الأحكام.</div>';
}

/* ---------- التحديث ---------- */
function rerender(){
  var v=document.getElementById("view");if(!v||!v.querySelector(".td-hero"))return;
  var back=v.querySelector(".bkb");v.innerHTML=page();if(back)v.insertAdjacentElement("afterbegin",back);
  if(ed){cnt();}
}
function refList(){var l=document.getElementById("td-list");if(l)l.innerHTML=listHTML();}
function cnt(){var n=document.getElementById("td-n"),c=document.getElementById("td-c");if(n&&c)c.textContent=ad(n.value.length)+" / ٤٠٠٠";}
function readForm(){
  var g=function(i){var e=document.getElementById(i);return e?e.value:"";};
  var kb=document.querySelector("[data-td-k].on");
  return {k:kb?kb.getAttribute("data-td-k"):"a",q:g("td-q").trim(),ref:g("td-r").trim(),n:g("td-n").trim()};
}
function saveDraft(){if(ed!=="new")return;try{localStorage.setItem(DKEY,JSON.stringify(readForm()));}catch(e){}}
function clearDraft(){try{localStorage.removeItem(DKEY);}catch(e){}}
function inView(e){var v=document.getElementById("view");return !!(v&&v.querySelector(".td-hero")&&e.target&&e.target.closest&&v.contains(e.target));}

/* ---------- الأحداث ---------- */
document.addEventListener("click",function(e){
  if(!inView(e))return;
  var el=e.target.closest("[data-td-t],[data-td-new],[data-td-f],[data-td-k],[data-td-sv],[data-td-cx],[data-td-pin],[data-td-ed],[data-td-cp],[data-td-del],[data-td-ga],[data-td-gd]");
  if(!el)return;
  var id;
  if(el.hasAttribute("data-td-t")){st.t=el.getAttribute("data-td-t");ask="";save();rerender();return;}
  if(el.hasAttribute("data-td-new")){ed="new";rerender();var n=document.getElementById("td-n");return;}
  if(el.hasAttribute("data-td-f")){flt=el.getAttribute("data-td-f");var f=document.querySelector(".td-fl");if(f)f.innerHTML=filters();refList();return;}
  if(el.hasAttribute("data-td-k")){
    var k=el.getAttribute("data-td-k");
    document.querySelectorAll("[data-td-k]").forEach(function(b){b.classList.toggle("on",b===el);});
    var w=document.getElementById("td-qw"),l=document.getElementById("td-ql"),qa=document.getElementById("td-q"),r=document.getElementById("td-r");
    if(w)w.hidden=(k==="o");
    if(l)l.textContent=(k==="h"?"نص الحديث":"نص الآية")+" (اختياري)";
    if(qa)qa.placeholder=k==="h"?"اكتب الحديث أو انسخه هنا":"اكتب الآية أو انسخها هنا";
    if(r)r.placeholder=k==="h"?"مثال: رواه البخاري":"مثال: سورة البقرة، آية ٢٥٥";
    saveDraft();return;
  }
  if(el.hasAttribute("data-td-cx")){ed=null;clearDraft();rerender();return;}
  if(el.hasAttribute("data-td-sv")){
    var d=readForm();
    if(!d.n){toastM("اكتب خاطرتك أولًا");var nn=document.getElementById("td-n");if(nn)nn.focus();return;}
    if(d.k==="o"){d.q="";d.ref="";}
    if(ed==="new"){st.r.unshift({id:uid(),k:d.k,q:d.q,ref:d.ref,n:d.n,ts:Date.now(),pin:0});toastM("تم حفظ الخاطرة");}
    else{var x=find(ed);if(x){x.k=d.k;x.q=d.q;x.ref=d.ref;x.n=d.n;x.ut=Date.now();toastM("تم حفظ التعديل");}}
    save();ed=null;clearDraft();rerender();
    try{var vw=document.getElementById("view");if(vw)vw.scrollTop=0;}catch(e){}
    return;
  }
  if(el.hasAttribute("data-td-pin")){var p=find(el.getAttribute("data-td-pin"));if(p){p.pin=p.pin?0:1;save();refList();}return;}
  if(el.hasAttribute("data-td-ed")){ed=el.getAttribute("data-td-ed");rerender();return;}
  if(el.hasAttribute("data-td-cp")){var c=find(el.getAttribute("data-td-cp"));if(c)copy(shareTxt(c));return;}
  if(el.hasAttribute("data-td-del")){
    id=el.getAttribute("data-td-del");
    if(ask!=="d"+id){ask="d"+id;refList();clearTimeout(window.__tdT);window.__tdT=setTimeout(function(){ask="";refList();},3000);return;}
    st.r=st.r.filter(function(x){return x.id!==id;});ask="";save();rerender();return;
  }
  if(el.hasAttribute("data-td-ga")){addG();return;}
  if(el.hasAttribute("data-td-gd")){
    id=el.getAttribute("data-td-gd");
    if(ask!=="g"+id){ask="g"+id;rerender();clearTimeout(window.__tdT);window.__tdT=setTimeout(function(){ask="";rerender();},3000);return;}
    st.g=st.g.filter(function(x){return x.id!==id;});ask="";save();rerender();return;
  }
},true);
function addG(){
  var i=document.getElementById("td-g");if(!i)return;
  var t=i.value.trim();if(!t){i.focus();return;}
  st.g.unshift({id:uid(),t:t,ts:Date.now()});save();rerender();
  toastM("الحمد لله، تمت إضافة نعمة");
}
document.addEventListener("input",function(e){
  if(!inView(e))return;
  var t=e.target;
  if(t.id==="td-s"){q=t.value;refList();}
  else if(t.id==="td-n"||t.id==="td-q"||t.id==="td-r"){cnt();saveDraft();}
},true);
document.addEventListener("keydown",function(e){
  if(e.key==="Enter"&&e.target&&e.target.id==="td-g"&&inView(e)){e.preventDefault();addG();}
},true);

window.RMTDB={page:page,reset:function(){ed=null;ask="";q="";flt="all";}};
})();
