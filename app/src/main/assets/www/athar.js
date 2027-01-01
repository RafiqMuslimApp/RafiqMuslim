/* ===== أثر طيب (رفيق المسلم) =====
 * صدقة جارية عن روح المرحوم إبراهيم أحمد محمد: ختمة بـ٣٠ جزءًا (النشاط الرئيسي) + دعاء + استغفار + أذكار + نشر العلم النافع.
 * التخزين: localStorage بالمفتاح rm_athar_v1 (يدخل النسخة الاحتياطية لأنه يبدأ بـ rm_). كله على الجهاز بلا إنترنت.
 * الأعداد إحصائيات للمشاركة فقط، وليست قياسًا للأجر ولا ضمانًا لوصول ثواب معيّن.
 */
(function(){
"use strict";
var KEY="rm_athar_v1";
var WHO="إبراهيم أحمد محمد";
var LINE="صدقة جارية على روح "+WHO;
var SIG="— "+LINE+" · رفيق المسلم";

/* بداية كل جزء في مصحف المدينة: [سورة، آية] */
var J=[[1,1],[2,142],[2,253],[3,93],[4,24],[4,148],[5,82],[6,111],[7,88],[8,41],[9,93],[11,6],[12,53],[15,1],[17,1],[18,75],[21,1],[23,1],[25,21],[27,56],[29,46],[33,31],[36,28],[39,32],[41,47],[46,1],[51,31],[58,1],[67,1],[78,1]];

/* أدعية مأثورة للميت. المصادر في الحقل s */
var DUAS=[
 {id:"d1",t:"اللَّهُمَّ اغْفِرْ لَهُ وَارْحَمْهُ، وَعَافِهِ وَاعْفُ عَنْهُ، وَأَكْرِمْ نُزُلَهُ، وَوَسِّعْ مُدْخَلَهُ، وَاغْسِلْهُ بِالْمَاءِ وَالثَّلْجِ وَالْبَرَدِ، وَنَقِّهِ مِنَ الْخَطَايَا كَمَا نَقَّيْتَ الثَّوْبَ الْأَبْيَضَ مِنَ الدَّنَسِ، وَأَبْدِلْهُ دَارًا خَيْرًا مِنْ دَارِهِ، وَأَهْلًا خَيْرًا مِنْ أَهْلِهِ، وَزَوْجًا خَيْرًا مِنْ زَوْجِهِ، وَأَدْخِلْهُ الْجَنَّةَ، وَأَعِذْهُ مِنْ عَذَابِ الْقَبْرِ وَمِنْ عَذَابِ النَّارِ",s:"رواه مسلم (دعاء النبي ﷺ على جنازة)"},
 {id:"d2",t:"اللَّهُمَّ اغْفِرْ لِحَيِّنَا وَمَيِّتِنَا، وَشَاهِدِنَا وَغَائِبِنَا، وَصَغِيرِنَا وَكَبِيرِنَا، وَذَكَرِنَا وَأُنْثَانَا. اللَّهُمَّ مَنْ أَحْيَيْتَهُ مِنَّا فَأَحْيِهِ عَلَى الْإِسْلَامِ، وَمَنْ تَوَفَّيْتَهُ مِنَّا فَتَوَفَّهُ عَلَى الْإِيمَانِ",s:"رواه أبو داود والترمذي وابن ماجه"},
 {id:"d3",t:"اللَّهُمَّ اغْفِرْ لِعَبْدِكَ إِبْرَاهِيمَ وَارْفَعْ دَرَجَتَهُ فِي الْمَهْدِيِّينَ، وَاخْلُفْهُ فِي عَقِبِهِ فِي الْغَابِرِينَ، وَاغْفِرْ لَنَا وَلَهُ يَا رَبَّ الْعَالَمِينَ، وَافْسَحْ لَهُ فِي قَبْرِهِ وَنَوِّرْ لَهُ فِيهِ",s:"من دعاء النبي ﷺ لأبي سلمة رضي الله عنه (رواه مسلم)، بإبدال الاسم"},
 {id:"d4",t:"اللَّهُمَّ ثَبِّتْهُ عِنْدَ السُّؤَالِ",s:"من قوله ﷺ بعد دفن الميت: «اسْتَغْفِرُوا لِأَخِيكُمْ وَسَلُوا لَهُ التَّثْبِيتَ فَإِنَّهُ الْآنَ يُسْأَلُ» (رواه أبو داود)"},
 {id:"d5",t:"رَبَّنَا اغْفِرْ لِي وَلِوَالِدَيَّ وَلِلْمُؤْمِنِينَ يَوْمَ يَقُومُ الْحِسَابُ",s:"سورة إبراهيم، الآية ٤١",q:1}
];

/* الأذكار: عدد، مصدر، وموضع في المصحف للآيات والسور */
var AZ_COMMON=[
 {id:"k",t:"آية الكرسي",c:1,s:"سورة البقرة، الآية ٢٥٥",o:"2:255"},
 {id:"i",t:"سور الإخلاص والفلق والناس",c:3,s:"رواه أبو داود والترمذي",o:"112:1"},
 {id:"r",t:"رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ ﷺ نَبِيًّا",c:3,s:"رواه أبو داود والترمذي"},
 {id:"b",t:"بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ",c:3,s:"رواه أبو داود والترمذي"},
 {id:"s",t:"سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",c:100,s:"رواه مسلم"}
];
var AZ_E=[{id:"a",t:"أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ",c:3,s:"رواه الترمذي"}];
var AZ_X=[
 {id:"g",t:"أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ",c:100,s:"رواه مسلم"},
 {id:"p",t:"اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ",c:10,s:"«مَنْ صَلَّى عَلَيَّ صَلَاةً صَلَّى اللَّهُ عَلَيْهِ بِهَا عَشْرًا» (رواه مسلم)"},
 {id:"w",t:"سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ",c:33,s:"«أَحَبُّ الْكَلَامِ إِلَى اللَّهِ أَرْبَعٌ» (رواه مسلم)"},
 {id:"h",t:"لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",c:10,s:"«كَنْزٌ مِنْ كُنُوزِ الْجَنَّةِ» (متفق عليه)"}
];

/* نشر العلم النافع: أحاديث صحيحة وآيات بمعنى مختصر */
var ILM=[
 {k:"h",t:"«إِذَا مَاتَ الْإِنْسَانُ انْقَطَعَ عَنْهُ عَمَلُهُ إِلَّا مِنْ ثَلَاثَةٍ: إِلَّا مِنْ صَدَقَةٍ جَارِيَةٍ، أَوْ عِلْمٍ يُنْتَفَعُ بِهِ، أَوْ وَلَدٍ صَالِحٍ يَدْعُو لَهُ»",s:"رواه مسلم"},
 {k:"h",t:"«مَنْ دَلَّ عَلَى خَيْرٍ فَلَهُ مِثْلُ أَجْرِ فَاعِلِهِ»",s:"رواه مسلم"},
 {k:"h",t:"«مَنْ دَعَا إِلَى هُدًى كَانَ لَهُ مِنَ الْأَجْرِ مِثْلُ أُجُورِ مَنْ تَبِعَهُ، لَا يَنْقُصُ ذَلِكَ مِنْ أُجُورِهِمْ شَيْئًا»",s:"رواه مسلم"},
 {k:"h",t:"«وَمَنْ سَلَكَ طَرِيقًا يَلْتَمِسُ فِيهِ عِلْمًا سَهَّلَ اللَّهُ لَهُ بِهِ طَرِيقًا إِلَى الْجَنَّةِ»",s:"رواه مسلم"},
 {k:"h",t:"«خَيْرُكُمْ مَنْ تَعَلَّمَ الْقُرْآنَ وَعَلَّمَهُ»",s:"رواه البخاري"},
 {k:"h",t:"«بَلِّغُوا عَنِّي وَلَوْ آيَةً»",s:"رواه البخاري"},
 {k:"h",t:"«أَحَبُّ الْأَعْمَالِ إِلَى اللَّهِ أَدْوَمُهَا وَإِنْ قَلَّ»",s:"متفق عليه"},
 {k:"h",t:"«مَنْ قَرَأَ حَرْفًا مِنْ كِتَابِ اللَّهِ فَلَهُ بِهِ حَسَنَةٌ، وَالْحَسَنَةُ بِعَشْرِ أَمْثَالِهَا»",s:"رواه الترمذي وصححه الألباني"},
 {k:"h",t:"«اسْتَغْفِرُوا لِأَخِيكُمْ وَسَلُوا لَهُ التَّثْبِيتَ فَإِنَّهُ الْآنَ يُسْأَلُ»",s:"رواه أبو داود"},
 {k:"a",v:[2,156],m:"عند المصيبة يُسلِّم المؤمن أمره لله، ويُقرّ بأنه وأحبابه ملكٌ لله وأن المرجع إليه سبحانه."},
 {k:"a",v:[3,185],m:"كل حيٍّ ذائقٌ الموت، وتُوفَّى الأجور كاملة يوم القيامة، والفوز الحقيقي النجاة من النار ودخول الجنة."},
 {k:"a",v:[39,10],m:"الصابرون يُعطَون أجرهم بغير حساب، فالصبر على فقد الأحبّة بابٌ عظيم من أبواب الأجر."},
 {k:"a",v:[14,41],m:"دعاء إبراهيم عليه السلام بالمغفرة له ولوالديه وللمؤمنين يوم الحساب."},
 {k:"a",v:[59,10],m:"دعاء المؤمنين لمن سبقهم بالإيمان، مع سلامة القلب من الغِلّ للمؤمنين."},
 {k:"d",t:"اللَّهُمَّ اغْفِرْ لِحَيِّنَا وَمَيِّتِنَا، وَشَاهِدِنَا وَغَائِبِنَا، وَصَغِيرِنَا وَكَبِيرِنَا، وَذَكَرِنَا وَأُنْثَانَا",s:"رواه أبو داود والترمذي"},
 {k:"z",t:"سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",s:"«كَلِمَتَانِ خَفِيفَتَانِ عَلَى اللِّسَانِ، ثَقِيلَتَانِ فِي الْمِيزَانِ، حَبِيبَتَانِ إِلَى الرَّحْمَنِ» (متفق عليه)"}
];
var KIND={h:"حديث شريف",a:"آية كريمة",d:"دعاء",z:"ذكر"};

var TABS=[["dua","","الدعاء"],["ist","","الاستغفار"],["az","","الأذكار"],["ilm","","نشر العلم"]];

var st=load(),azw="m",ask="",pickPeople=[];

function load(){
  var o={juz:{},past:0,done:0,round:1,fin:false,people:[],me:"",duas:[],dc:0,dcs:{},ist:{tot:0,day:"",td:0,ph:0},az:{day:"",d:{}},tab:"dua"};
  try{
    var r=JSON.parse(localStorage.getItem(KEY)||"null");
    if(r&&typeof r==="object"){
      if(r.juz&&typeof r.juz==="object"){for(var i=1;i<=30;i++){var j=r.juz[i];if(j&&(j.s==="r"||j.s==="t")&&typeof j.by==="string")o.juz[i]={s:j.s,by:j.by.slice(0,30),ts:+j.ts||0};}}
      ["past","done","round","dc"].forEach(function(k){if(isFinite(+r[k])&&+r[k]>=0)o[k]=Math.floor(+r[k]);});
      if(o.round<1)o.round=1;
      o.fin=!!r.fin;
      if(Array.isArray(r.people))o.people=r.people.filter(function(x){return typeof x==="string"&&x;}).slice(0,200);
      if(typeof r.me==="string")o.me=r.me.slice(0,30);
      if(Array.isArray(r.duas))o.duas=r.duas.filter(function(x){return x&&x.id&&typeof x.t==="string";}).slice(0,50);
      if(r.dcs&&typeof r.dcs==="object")o.dcs=r.dcs;
      if(r.ist&&typeof r.ist==="object"){o.ist.tot=Math.max(0,Math.floor(+r.ist.tot)||0);o.ist.day=String(r.ist.day||"");o.ist.td=Math.max(0,Math.floor(+r.ist.td)||0);o.ist.ph=r.ist.ph===1?1:0;}
      if(r.az&&typeof r.az==="object"&&r.az.d&&typeof r.az.d==="object"){o.az={day:String(r.az.day||""),d:r.az.d};}
      if(TABS.some(function(t){return t[0]===r.tab;}))o.tab=r.tab;
    }
  }catch(e){}
  return o;
}
function save(){try{localStorage.setItem(KEY,JSON.stringify(st));}catch(e){}}
function esc(s){return String(s==null?"":s).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c];});}
/* التطبيق الرئيسي داخل IIFE، فنصل لدوالّه عبر window.__rmApp فقط */
function A(){return window.__rmApp||{};}
function ad(n){var s=String(n);try{if(typeof A().ad==="function")return A().ad(n);}catch(e){}return s.replace(/\d/g,function(d){return "٠١٢٣٤٥٦٧٨٩".charAt(+d);});}
function uid(){return Date.now().toString(36)+Math.random().toString(36).slice(2,6);}
function today(){var d=new Date();return d.getFullYear()+"-"+(d.getMonth()+1)+"-"+d.getDate();}
function toastM(m){try{if(typeof A().toast==="function")A().toast(m);}catch(e){}}
function tick(p){try{if(typeof A().buzz==="function")A().buzz(p||8);}catch(e){}}
function sn(s){try{return typeof A().sname==="function"?A().sname(s):"";}catch(e){return "";}}
function vt(s,a){try{return typeof A().vtext==="function"?String(A().vtext(s,a)||""):"";}catch(e){return "";}}
function mdl(html,k){var o=document.getElementById("modal");if(o)o.remove();var m=document.createElement("div");m.id="modal";m.dataset.k=k||"";m.setAttribute("role","dialog");m.setAttribute("aria-modal","true");m.innerHTML=html;document.body.appendChild(m);
  m.addEventListener("click",function(e){if(e.target===m||e.target.id==="md-x")m.remove();});return m;}
function cnt(){var r=0,t=0,k;for(k in st.juz){if(st.juz[k].s==="r")r++;else t++;}return {r:r,t:t,f:30-r-t};}
function shortName(n){return n.length>9?n.slice(0,8)+"…":n;}

function copy(t){
  try{if(navigator.clipboard&&navigator.clipboard.writeText){navigator.clipboard.writeText(t).then(function(){toastM("تم النسخ");},function(){fb(t);});return;}}catch(e){}
  fb(t);
}
function fb(t){var a=document.createElement("textarea");a.value=t;a.setAttribute("readonly","");a.style.cssText="position:fixed;opacity:0;top:0";document.body.appendChild(a);a.select();try{document.execCommand("copy");toastM("تم النسخ");}catch(e){}a.remove();}
function share(t){if(navigator.share){navigator.share({text:t}).catch(function(){});return;}copy(t);}

/* بطاقة المشاركة: صورة المرحوم + «صدقة جارية على روح …» تُرسَل مع النص */
function rr(c,x,y,w,h,r){c.beginPath();c.moveTo(x+r,y);c.arcTo(x+w,y,x+w,y+h,r);c.arcTo(x+w,y+h,x,y+h,r);c.arcTo(x,y+h,x,y,r);c.arcTo(x,y,x+w,y,r);c.closePath();}
function cardImg(cb){
  var W=1080,H=1480,cv=document.createElement("canvas");cv.width=W;cv.height=H;var c=cv.getContext("2d");
  var SF='"IBM Plex Sans Arabic","Noto Naskh Arabic",Tahoma,sans-serif',QF='"Amiri Quran","Amiri",serif';
  function draw(img){
    var g=c.createLinearGradient(0,0,0,H);g.addColorStop(0,"#126144");g.addColorStop(.5,"#0b3b2a");g.addColorStop(1,"#051a12");c.fillStyle=g;c.fillRect(0,0,W,H);
    var o=c.createRadialGradient(W*.85,H*.06,10,W*.85,H*.06,560);o.addColorStop(0,"rgba(80,200,140,.5)");o.addColorStop(1,"rgba(80,200,140,0)");c.fillStyle=o;c.fillRect(0,0,W,H);
    var o2=c.createRadialGradient(W*.1,H*.96,10,W*.1,H*.96,520);o2.addColorStop(0,"rgba(214,181,109,.3)");o2.addColorStop(1,"rgba(214,181,109,0)");c.fillStyle=o2;c.fillRect(0,0,W,H);
    c.textAlign="center";c.textBaseline="middle";
    c.font="600 40px "+SF;c.fillStyle="#f5df9d";c.fillText("أثر طيب  ·  صدقة جارية",W/2,92);
    var pw=900,ph=900,px=(W-pw)/2,py=150;
    c.save();c.shadowColor="rgba(0,0,0,.45)";c.shadowBlur=40;c.shadowOffsetY=14;rr(c,px,py,pw,ph,44);c.fillStyle="#0c1411";c.fill();c.restore();
    c.save();rr(c,px,py,pw,ph,44);c.clip();
    if(img&&img.width){var sc=Math.max(pw/img.width,ph/img.height),dw=img.width*sc,dh=img.height*sc;c.drawImage(img,px+(pw-dw)/2,py+(ph-dh)/2,dw,dh);}
    c.restore();
    c.save();rr(c,px,py,pw,ph,44);c.lineWidth=4;c.strokeStyle="rgba(232,208,140,.75)";c.stroke();c.restore();
    c.font="600 46px "+SF;c.fillStyle="#e8d08c";c.fillText("صدقة جارية على روح",W/2,py+ph+88);
    c.font="800 92px "+SF;c.fillStyle="#ffffff";c.fillText(WHO,W/2,py+ph+190);
    c.strokeStyle="rgba(232,208,140,.45)";c.lineWidth=2;c.beginPath();c.moveTo(W/2-220,py+ph+256);c.lineTo(W/2+220,py+ph+256);c.stroke();
    c.font="400 38px "+SF;c.fillStyle="rgba(255,255,255,.88)";c.fillText("اللهم اغفر له وارحمه، وعافه واعفُ عنه، وأسكنه فسيح جناتك",W/2,py+ph+318);
    c.font="500 32px "+SF;c.fillStyle="rgba(255,255,255,.5)";c.fillText("رفيق المسلم",W/2,H-50);
    var u="";try{u=cv.toDataURL("image/png");}catch(e){}
    cb(u);
  }
  function go(){var im=new Image();im.onload=function(){draw(im);};im.onerror=function(){draw(null);};im.src="images/athar/ibrahim.jpg";}
  try{if(document.fonts&&document.fonts.load){Promise.all([document.fonts.load("600 40px "+SF,"أ"),document.fonts.load("40px "+QF,"أ")]).then(go,go);return;}}catch(e){}
  go();
}
function shareImg(cap){
  toastM("جاري تجهيز الصورة…");
  cardImg(function(url){
    if(!url){share(cap);return;}
    try{if(window.AndroidNative&&AndroidNative.call){AndroidNative.call("shareimg","shareImage",JSON.stringify({data:url.split(",")[1],text:cap,title:"مشاركة أثر طيب"}));return;}}catch(e){}
    fetch(url).then(function(r){return r.blob();}).then(function(b){
      var f=new File([b],"athar-tayyib.png",{type:"image/png"});
      if(navigator.canShare&&navigator.canShare({files:[f]})){navigator.share({files:[f],text:cap}).catch(function(){});}
      else{share(cap);}
    }).catch(function(){share(cap);});
  });
}
var SH_ICO='<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="18" cy="5" r="2.6"/><circle cx="6" cy="12" r="2.6"/><circle cx="18" cy="19" r="2.6"/><path d="M8.3 10.7l7.4-4.2M8.3 13.3l7.4 4.2"/></svg>';

/* ===== الواجهة ===== */
function hero(){
  return '<div class="card athr"><div class="athr-ph"><img alt="صورة المرحوم '+WHO+'" width="1080" height="1080" decoding="async" src="images/athar/ibrahim.jpg" onerror="this.parentNode.style.display=\'none\'"></div>'
   +'<div class="athr-bot"><span class="athr-k">أثر طيب · صدقة جارية</span><h1 class="athr-nm">'+WHO+'</h1>'
   +'<div class="athr-d">اللهم اغفر له وارحمه، وعافه واعفُ عنه، وأسكنه فسيح جناتك</div>'
   +'<button type="button" class="athr-share" data-ath="shp">'+SH_ICO+'<span>مشاركة أثر طيب</span></button></div></div>';
}
function stats(){
  var c=cnt();
  return '<div id="ath-stats"><div class="ath-stats">'
   +'<div class="ath-st"><b>'+ad(st.done)+'</b><span>ختمات مكتملة</span></div>'
   +'<div class="ath-st"><b>'+ad(st.past+c.r)+'</b><span>أجزاء مقروءة</span></div>'
   +'<div class="ath-st"><b>'+ad(st.people.length)+'</b><span>مشاركون</span></div>'
   +'<div class="ath-st"><b>'+ad(st.duas.length)+'</b><span>أدعية مضافة</span></div></div>'
   +'<p class="ath-note">هذه الأعداد إحصائيات للمشاركة فقط، وليست قياسًا للأجر ولا ضمانًا لوصول ثواب معيّن؛ فالأمر إلى الله وحده.</p></div>';
}
function khatma(){
  var c=cnt(),h='<div class="card ath-kh" id="ath-kh"><div class="ath-kh-h"><div><h2>ختمة القرآن الكريم</h2><small>ختمة جماعية على روح المرحوم · الختمة رقم '+ad(st.round)+'</small></div><span class="ath-main">النشاط الرئيسي</span></div>';
  h+='<div class="ath-pr"><span>مقروء <b>'+ad(c.r)+'</b></span><span>محجوز <b>'+ad(c.t)+'</b></span><span>متبقٍ <b>'+ad(c.f)+'</b></span></div><div class="pb" style="height:10px"><i style="width:'+Math.round(c.r/30*100)+'%"></i></div>';
  if(st.fin){
    h+='<div class="ath-fin"><b>اكتملت الختمة بفضل الله</b><p>اللهم تقبّل منّا هذه الختمة، وارحم المرحوم '+WHO+' واغفر له، وأسكنه فسيح جناتك.</p></div>'
     +'<div class="ath-acts"><button type="button" class="sp-go" data-ath="new" style="min-height:50px">بدء ختمة جديدة</button></div>';
  }
  h+='<div class="ath-jg" role="group" aria-label="أجزاء القرآن الكريم">';
  for(var i=1;i<=30;i++){
    var j=st.juz[i],k=j?(j.s==="r"?" r":" t"):"";
    h+='<button type="button" class="ath-j'+k+'" data-ath="j:'+i+'" aria-label="الجزء '+ad(i)+(j?(j.s==="r"?" مقروء":" محجوز")+" باسم "+esc(j.by):" متاح")+'"><b>'+ad(i)+'</b><small>'+(j?esc(shortName(j.by)):"")+'</small>'+(j&&j.s==="r"?'<i class="ck">✓</i>':'')+'</button>';
  }
  h+='</div><div class="ath-lg"><span><i></i>متاح</span><span><i class="t"></i>محجوز</span><span><i class="r"></i>مقروء</span></div>';
  if(!st.fin){
    h+='<div class="ath-acts"><button type="button" class="btn" data-ath="pick">اختر لي جزءًا متاحًا</button></div>'
     +'<div class="mu" style="font-size:12.5px;margin:10px 2px 0;line-height:1.8">اضغط على الجزء الذي تريد قراءته لتحجزه باسمك، ثم سجّل قراءته عند الانتهاء.</div>';
  }
  if(c.r+c.t>0||st.fin){
    h+='<button type="button" class="chip ath-reset'+(ask==="reset"?" ath-del ask":"")+'" data-ath="reset">'+(ask==="reset"?"اضغط مرة أخرى لتأكيد إعادة الضبط":"إعادة ضبط الختمة الحالية")+'</button>';
  }
  return h+'</div>';
}
function tabsBar(){
  return '<div class="ath-tabs" role="tablist">'+TABS.map(function(t){return '<button type="button" role="tab" class="ath-tab'+(st.tab===t[0]?' on':'')+'" aria-selected="'+(st.tab===t[0])+'" data-ath="tab:'+t[0]+'">'+t[2]+'</button>';}).join("")+'</div>';
}
function page(){
  return hero()
   +'<p class="ath-lead">هذه الصفحة صدقة جارية عن روح المرحوم '+WHO+'، نسأل الله أن يرحمه ويغفر له ويجمعنا به في جنات النعيم. شارك بما تيسّر من قراءة أو دعاء أو ذكر.</p>'
   +'<div class="card ath-hd"><div class="q sp-q" lang="ar">«إِذَا مَاتَ الْإِنْسَانُ انْقَطَعَ عَنْهُ عَمَلُهُ إِلَّا مِنْ ثَلَاثَةٍ: صَدَقَةٍ جَارِيَةٍ، أَوْ عِلْمٍ يُنْتَفَعُ بِهِ، أَوْ وَلَدٍ صَالِحٍ يَدْعُو لَهُ»</div><div class="s">رواه مسلم</div></div>'
   +stats()+khatma()
   +'<h2 class="ath-ex-h">أعمال إضافية</h2><p class="ath-ex-s">أعمال يسيرة تُهدى دعاءً للمرحوم، والختمة هي الأصل في هذه الصفحة.</p>'
   +tabsBar()+'<div id="ath-ex">'+exHTML()+'</div>';
}
function exHTML(){
  if(st.tab==="ist")return istHTML();
  if(st.tab==="az")return azHTML();
  if(st.tab==="ilm")return ilmHTML();
  return duaHTML();
}

/* الدعاء */
function duaCard(d,own){
  var n=+st.dcs[d.id]||0;
  return '<div class="card ath-card"><div class="t'+(d.q?' q':'')+' sp-q" lang="ar">'+esc(d.t)+'</div>'+(d.s?'<div class="s">'+esc(d.s)+'</div>':(own?'<div class="s">دعاء أضفته أنت</div>':''))
   +'<div class="ath-row"><button type="button" class="chip on" data-ath="dc:'+d.id+'">دعوتُ له'+(n?' · '+ad(n):'')+'</button><button type="button" class="chip" data-ath="cp:'+d.id+'">نسخ</button><button type="button" class="chip" data-ath="sh:'+d.id+'">مشاركة</button>'
   +(own?'<button type="button" class="chip ath-del'+(ask==="u"+d.id?' ask':'')+'" data-ath="ud:'+d.id+'">'+(ask==="u"+d.id?"تأكيد الحذف":"حذف")+'</button>':'')+'</div></div>';
}
function duaHTML(){
  var h='<div class="ath-sum"><span>دعوتَ للمرحوم <b>'+ad(st.dc)+'</b> مرة</span></div>';
  h+='<button type="button" class="btn ath-add" data-ath="ua">＋ إضافة دعاء</button>';
  if(st.duas.length){h+='<div class="ath-sec">أدعية أضافها المشاركون</div>'+st.duas.map(function(d){return duaCard(d,true);}).join("");h+='<div class="ath-sec">أدعية مأثورة</div>';}
  return h+DUAS.map(function(d){return duaCard(d,false);}).join("");
}
function findDua(id){var i;for(i=0;i<DUAS.length;i++)if(DUAS[i].id===id)return DUAS[i];for(i=0;i<st.duas.length;i++)if(st.duas[i].id===id)return st.duas[i];return null;}

/* الاستغفار */
var PHR=["أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ وَأَتُوبُ إِلَيْهِ","اللَّهُمَّ اغْفِرْ لَهُ وَارْحَمْهُ"];
function istDay(){var d=today();if(st.ist.day!==d){st.ist.day=d;st.ist.td=0;}}
function istHTML(){
  istDay();
  return '<div class="card ath-ist"><p class="ath-int">استغفارٌ بنيّة الدعاء للمرحوم '+WHO+'. اختر الصيغة ثم اضغط للعدّ.</p>'
   +'<div class="ath-ph">'+PHR.map(function(p,i){return '<button type="button" class="chip'+(st.ist.ph===i?' on':'')+'" data-ath="ph:'+i+'">'+p+'</button>';}).join("")+'</div>'
   +'<button type="button" class="ath-tap" id="ath-tap" data-ath="ig:1" aria-label="عدّ استغفار"><b id="ath-td">'+ad(st.ist.td)+'</b><small>اليوم · اضغط للعدّ</small></button>'
   +'<div class="ath-ig"><div><b id="ath-tt">'+ad(st.ist.tot)+'</b><span>إجمالي عدّادك الشخصي</span></div><div><b id="ath-t2">'+ad(st.ist.td)+'</b><span>عدّاد اليوم</span></div></div>'
   +'<div class="ath-row" style="justify-content:center"><button type="button" class="chip" data-ath="ig:10">+١٠</button><button type="button" class="chip" data-ath="ig:33">+٣٣</button><button type="button" class="chip" data-ath="ig:100">+١٠٠</button><button type="button" class="chip ath-del'+(ask==="iz"?' ask':'')+'" data-ath="iz">'+(ask==="iz"?"تأكيد التصفير":"تصفير اليوم")+'</button></div></div>';
}
function istTick(n){
  istDay();st.ist.td+=n;st.ist.tot+=n;save();
  var a=document.getElementById("ath-td"),b=document.getElementById("ath-tt"),c=document.getElementById("ath-t2");
  if(a)a.textContent=ad(st.ist.td);if(b)b.textContent=ad(st.ist.tot);if(c)c.textContent=ad(st.ist.td);
}

/* الأذكار */
function azDay(){var d=today();if(st.az.day!==d){st.az={day:d,d:{}};}}
function azItem(key,it,showOpen){
  var on=!!st.az.d[key];
  return '<div class="card ath-card"><button type="button" class="ath-az'+(on?' on':'')+'" data-ath="az:'+key+'" role="checkbox" aria-checked="'+on+'"><span class="ath-azc">✓</span><span style="flex:1;min-width:0"><span class="t sp-q" lang="ar">'+esc(it.t)+'</span><span class="ath-azn">× '+ad(it.c)+'</span><span class="s" style="display:block;font-size:12px;color:var(--mu);margin-top:2px">'+esc(it.s)+'</span></span></button>'
   +(showOpen&&it.o?'<div class="ath-row"><button type="button" class="chip" data-open="'+it.o+'">فتح في المصحف</button></div>':'')+'</div>';
}
function azHTML(){
  azDay();
  var base=azw==="m"?AZ_COMMON:AZ_COMMON.concat(AZ_E),total=base.length+AZ_X.length,dn=0;
  base.forEach(function(it){if(st.az.d[azw+":"+it.id])dn++;});AZ_X.forEach(function(it){if(st.az.d["x:"+it.id])dn++;});
  return '<div class="ath-row" style="margin:0 0 10px"><button type="button" class="chip'+(azw==="m"?' on':'')+'" data-ath="aw:m">أذكار الصباح</button><button type="button" class="chip'+(azw==="e"?' on':'')+'" data-ath="aw:e">أذكار المساء</button></div>'
   +'<div class="ath-sum"><span>أتممتَ اليوم <b>'+ad(dn)+'</b> من '+ad(total)+'</span></div>'
   +base.map(function(it){return azItem(azw+":"+it.id,it,true);}).join("")
   +'<div class="ath-sec">أذكار متنوعة</div>'+AZ_X.map(function(it){return azItem("x:"+it.id,it,false);}).join("")
   +'<button type="button" class="btn" data-go="adhkar" style="width:100%;justify-content:center;text-align:center;display:flex;margin-top:4px">فتح الأذكار الكاملة</button>'
   +'<div class="mu" style="font-size:12px;margin:8px 2px 0;line-height:1.8">الأعداد المذكورة للأذكار المتنوعة مقترحة، ويُصفَّر التسجيل كل يوم.</div>';
}

/* نشر العلم النافع */
function ilmText(x){
  if(x.k==="a"){var t=vt(x.v[0],x.v[1]);return t?"﴿"+t+"﴾":"";}
  return x.t;
}
function ilmSrc(x){return x.k==="a"?"سورة "+sn(x.v[0])+"، الآية "+ad(x.v[1]):x.s;}
function ilmHTML(){
  var h='<div class="ath-sum"><span>انشر الخير؛ «الدَّالُّ عَلَى الْخَيْرِ كَفَاعِلِهِ»</span></div>';
  ILM.forEach(function(x,i){
    var t=ilmText(x);if(!t)return;
    h+='<div class="card ath-card"><span class="ath-tg">'+KIND[x.k]+'</span><div class="t'+(x.k==="a"?' q':'')+' sp-q" lang="ar">'+esc(t)+'</div><div class="s">'+esc(ilmSrc(x))+'</div>'
     +(x.m?'<div class="m"><b>معنى مختصر:</b> '+esc(x.m)+'</div>':'')
     +'<div class="ath-row"><button type="button" class="chip on" data-ath="is:'+i+'">مشاركة</button><button type="button" class="chip" data-ath="ic:'+i+'">نسخ</button>'+(x.k==="a"?'<button type="button" class="chip" data-open="'+x.v[0]+':'+x.v[1]+'">فتح في المصحف</button>':'')+'</div></div>';
  });
  return h;
}
function ilmShare(i){
  var x=ILM[i];if(!x)return "";var t=ilmText(x);
  return t+"\n["+ilmSrc(x)+"]"+(x.m?"\nالمعنى: "+x.m:"")+"\n\n"+SIG;
}

/* ===== التحديث ===== */
function inView(){var v=document.getElementById("view");return !!(v&&v.querySelector(".athr"));}
function rerender(){var v=document.getElementById("view");if(!v||!v.querySelector(".athr"))return;var y=v.scrollTop;v.innerHTML=page();v.scrollTop=y;}
function refEx(){
  var e=document.getElementById("ath-ex");if(e)e.innerHTML=exHTML();
  var t=document.querySelector(".ath-tabs");if(t)t.outerHTML=tabsBar();
}
function refTop(){
  var s=document.getElementById("ath-stats"),k=document.getElementById("ath-kh");
  if(s)s.outerHTML=stats();
  if(k)k.outerHTML=khatma();
}

/* ===== الختمة ===== */
function addPerson(n){if(n&&st.people.indexOf(n)<0)st.people.push(n);st.me=n;}
function finCheck(){
  if(st.fin)return;
  if(cnt().r===30){st.fin=true;st.done++;save();tick(25);toastM("اكتملت الختمة بفضل الله");}
}
function juzModal(n){
  var j=st.juz[n],s=J[n-1],h='<div class="card ath-m"><h2>الجزء '+ad(n)+'</h2><div class="mu" style="line-height:1.9">يبدأ من سورة '+esc(sn(s[0]))+'، الآية '+ad(s[1])+'.</div>';
  if(!j){
    pickPeople=st.people.slice(-8).reverse();
    h+='<div class="gap"></div><label for="ath-nm" style="font-size:13px;color:var(--mu)">اسم القارئ</label><input type="text" id="ath-nm" maxlength="30" placeholder="أنا" value="'+esc(st.me)+'" autocomplete="off">';
    if(pickPeople.length)h+='<div class="ath-people">'+pickPeople.map(function(p,i){return '<button type="button" class="chip" data-ath="pp:'+i+'">'+esc(p)+'</button>';}).join("")+'</div>';
    h+='<button type="button" class="sp-go" data-ath="res:'+n+'" style="min-height:50px;margin-top:14px">احجز هذا الجزء</button><button type="button" class="btn" data-ath="rd:'+n+'">سجّلتُ قراءته</button>';
  }else if(j.s==="t"){
    h+='<div class="gap"></div><div>محجوز باسم <b>'+esc(j.by)+'</b></div><button type="button" class="sp-go" data-ath="rd:'+n+'" style="min-height:50px;margin-top:14px">تمّت قراءته</button><button type="button" class="btn" data-ath="free:'+n+'">إلغاء الحجز</button>';
  }else{
    h+='<div class="gap"></div><div>قرأه <b>'+esc(j.by)+'</b> — جزاه الله خيرًا.</div>'+(st.fin?'':'<button type="button" class="btn" data-ath="free:'+n+'">إلغاء تسجيل القراءة</button>');
  }
  h+='<button type="button" class="btn" data-open="'+s[0]+':'+s[1]+'">اقرأ في المصحف</button><button type="button" class="btn" id="md-x">إغلاق</button></div>';
  var m=mdl(h,"ath");
  var inp=document.getElementById("ath-nm");
  if(inp){inp.addEventListener("keydown",function(e){if(e.key==="Enter"){e.preventDefault();var b=m.querySelector('[data-ath^="res:"]');if(b)b.click();}});}
}
function nameVal(){var i=document.getElementById("ath-nm");var v=i?i.value.replace(/\s+/g," ").trim():"";return (v||"أنا").slice(0,30);}
function closeModal(){var m=document.getElementById("modal");if(m)m.remove();}

function duaModal(){
  var m=mdl('<div class="card ath-m"><h2>إضافة دعاء</h2><div class="mu" style="line-height:1.9">اكتب دعاءً للمرحوم، ويُفضَّل أن يكون من الأدعية المأثورة أو الطيّبة المباحة.</div><textarea id="ath-dt" maxlength="500" placeholder="اللهم ..."></textarea><button type="button" class="sp-go" data-ath="uadd" style="min-height:50px;margin-top:12px">إضافة</button><button type="button" class="btn" id="md-x">إلغاء</button></div>',"ath");
  var t=document.getElementById("ath-dt");if(t)setTimeout(function(){t.focus();},60);
}

document.addEventListener("click",function(e){
  var el=e.target&&e.target.closest?e.target.closest("[data-ath]"):null;if(!el)return;
  if(!(el.closest("#view")&&inView())&&!el.closest("#modal"))return;
  var a=el.getAttribute("data-ath"),p=a.split(":"),k=p[0],v=p.slice(1).join(":"),n;
  if(k!=="ig")tick(8);
  if(k==="tab"){st.tab=v;ask="";save();refEx();return;}
  if(k==="j"){n=+v;if(!st.juz[n]&&st.fin)return;juzModal(n);return;}
  if(k==="pick"){for(n=1;n<=30;n++)if(!st.juz[n]){juzModal(n);return;}toastM("كل الأجزاء محجوزة أو مقروءة");return;}
  if(k==="pp"){var i=document.getElementById("ath-nm");if(i&&pickPeople[+v])i.value=pickPeople[+v];return;}
  if(k==="res"){n=+v;if(st.juz[n]||st.fin)return;var nm=nameVal();addPerson(nm);st.juz[n]={s:"t",by:nm,ts:Date.now()};save();closeModal();refTop();toastM("تم حجز الجزء "+ad(n)+" باسم "+nm);return;}
  if(k==="rd"){n=+v;if(st.fin)return;var cur=st.juz[n],nm2=cur?cur.by:nameVal();addPerson(nm2);st.juz[n]={s:"r",by:nm2,ts:Date.now()};save();closeModal();finCheck();refTop();if(!st.fin)toastM("جزاك الله خيرًا، سُجّلت قراءة الجزء "+ad(n));return;}
  if(k==="free"){n=+v;if(st.fin)return;delete st.juz[n];save();closeModal();refTop();return;}
  if(k==="new"){st.past+=30;st.juz={};st.fin=false;st.round++;ask="";save();refTop();toastM("بدأت الختمة رقم "+ad(st.round));return;}
  if(k==="reset"){
    if(ask!=="reset"){ask="reset";refTop();clearTimeout(window.__athT);window.__athT=setTimeout(function(){ask="";refTop();},3000);return;}
    clearTimeout(window.__athT);ask="";
    if(st.fin){st.past+=30;st.round++;st.fin=false;}
    st.juz={};save();refTop();toastM("تمت إعادة ضبط الختمة");return;
  }
  /* الدعاء */
  if(k==="dc"){st.dc++;st.dcs[v]=(+st.dcs[v]||0)+1;save();refEx();toastM("تقبّل الله دعاءك");return;}
  if(k==="cp"){var d=findDua(v);if(d)copy(d.t+"\n\n"+SIG);return;}
  if(k==="sh"){var d2=findDua(v);if(d2)shareImg(d2.t+"\n\n"+SIG);return;}
  if(k==="shp"){shareImg(LINE+"\nاللهم اغفر له وارحمه، وعافه واعفُ عنه، وأسكنه فسيح جناتك\n\nشارك بختمة أو دعاء أو ذكر عنه في تطبيق رفيق المسلم، صفحة «أثر طيب».");return;}
  if(k==="ua"){if(st.duas.length>=50){toastM("وصلت للحد الأقصى (٥٠ دعاءً)");return;}duaModal();return;}
  if(k==="uadd"){var t=document.getElementById("ath-dt"),tx=t?t.value.replace(/\s+/g," ").trim():"";if(!tx){toastM("اكتب الدعاء أولًا");if(t)t.focus();return;}
    st.duas.unshift({id:"u"+uid(),t:tx.slice(0,500),ts:Date.now()});save();closeModal();refEx();refTop();toastM("تمت إضافة الدعاء");return;}
  if(k==="ud"){
    if(ask!=="u"+v){ask="u"+v;refEx();clearTimeout(window.__athT);window.__athT=setTimeout(function(){ask="";refEx();},3000);return;}
    clearTimeout(window.__athT);ask="";st.duas=st.duas.filter(function(x){return x.id!==v;});delete st.dcs[v];save();refEx();refTop();return;
  }
  /* الاستغفار */
  if(k==="ph"){st.ist.ph=+v===1?1:0;save();refEx();return;}
  if(k==="ig"){istTick(+v||1);tick(6);return;}
  if(k==="iz"){
    if(ask!=="iz"){ask="iz";refEx();clearTimeout(window.__athT);window.__athT=setTimeout(function(){ask="";refEx();},3000);return;}
    clearTimeout(window.__athT);ask="";istDay();st.ist.tot=Math.max(0,st.ist.tot-st.ist.td);st.ist.td=0;save();refEx();return;
  }
  /* الأذكار */
  if(k==="aw"){azw=v==="e"?"e":"m";refEx();return;}
  if(k==="az"){azDay();if(st.az.d[v])delete st.az.d[v];else st.az.d[v]=1;save();refEx();return;}
  /* نشر العلم */
  if(k==="is"){shareImg(ilmShare(+v));return;}
  if(k==="ic"){copy(ilmShare(+v));return;}
},false);

document.addEventListener("click",function(e){var o=e.target&&e.target.closest?e.target.closest("#modal[data-k=ath] [data-open]"):null;if(o)closeModal();},true);

window.RMATHAR={page:page,reset:function(){ask="";azw="m";},ilm:ILM,dhikr:AZ_X,duas:DUAS};
})();
