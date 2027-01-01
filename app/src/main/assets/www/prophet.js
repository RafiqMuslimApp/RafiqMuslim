/* ===== اسم النبي ﷺ (رفيق المسلم) =====
 * صفحة ثابتة داخل «الوصول السريع»: الاسم الكامل لنبيّنا محمد ﷺ، بطاقة التعريف، سلسلة النسب إلى عدنان، وأسماؤه الثابتة في الصحيحين.
 * بلا تخزين وبلا إنترنت. النسب المتفق عليه ينتهي عند عدنان، وما بين عدنان وإسماعيل عليه السلام مختلف فيه فلم يُذكر.
 */
(function(){
"use strict";
var STAR='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" aria-hidden="true"><path d="M12 2.6l2.3 4.4 4.9.9-3.4 3.6.6 5-4.4-2.2-4.4 2.2.6-5L4.8 7.9l4.9-.9z"/></svg>';
var EMB='<svg viewBox="0 0 64 64" aria-hidden="true"><defs><linearGradient id="ppg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff6d2"/><stop offset=".5" stop-color="#e8c46b"/><stop offset="1" stop-color="#b98a2e"/></linearGradient></defs><g transform="scale(2.6667)"><path fill="url(#ppg)" stroke="#fff4c8" stroke-width=".35" stroke-linejoin="round" d="M12 2.4l2.1 3.9 4.4-1.1-1.2 4.4 3.9 2.1-3.9 2.1 1.2 4.4-4.4-1.1L12 21.6l-2.1-3.9-4.4 1.1 1.2-4.4L2.8 12.3l3.9-2.1-1.2-4.4 4.4 1.1z"/><path fill="#06241b" d="M13.4 9.2a3.3 3.3 0 1 0 0 5.6 2.6 2.6 0 0 1 0-5.6z"/></g></svg>';
var ORN='<svg class="pp-orn" viewBox="0 0 230 18" fill="none" stroke="currentColor" stroke-width="1.2" aria-hidden="true"><path d="M2 9h84" stroke-linecap="round" opacity=".7"/><path d="M144 9h84" stroke-linecap="round" opacity=".7"/><path d="M115 1.5l3.6 5.4 5.4 2.1-5.4 2.1-3.6 5.4-3.6-5.4-5.4-2.1 5.4-2.1z" fill="currentColor"/><circle cx="94" cy="9" r="1.7" fill="currentColor" stroke="none"/><circle cx="136" cy="9" r="1.7" fill="currentColor" stroke="none"/></svg>';

/* سلسلة النسب من النبي ﷺ إلى عدنان: [الاسم، تنبيه اختياري] */
var LIN=[
["محمد ﷺ","رسول الله وخاتم الأنبياء والمرسلين"],
["عبد الله"],
["عبد المطلب","واسمه شيبة الحمد"],
["هاشم","واسمه عمرو"],
["عبد مناف","واسمه المغيرة"],
["قصي","واسمه زيد"],
["كلاب"],["مرة"],["كعب"],["لؤي"],["غالب"],["فهر"],["مالك"],["النضر"],["كنانة"],["خزيمة"],["مدركة"],["إلياس"],["مضر"],["نزار"],["معد"],
["عدنان","ينتهي عنده النسب المتفق عليه، وهو من ذرية إسماعيل بن إبراهيم عليهما السلام"]
];

var ID=[
["الاسم","محمد ﷺ"],["الكنية","أبو القاسم"],
["الأب","عبد الله بن عبد المطلب"],["الأم","آمنة بنت وهب"],
["القبيلة","قريش"],["العشيرة","بنو هاشم"],
["مكان المولد","مكة المكرمة"],["مكان الوفاة","المدينة المنورة"]
];

var NMS=[
["محمد","الذي يُحمد كثيرًا، فيحمده أهل السماء وأهل الأرض"],
["أحمد","أكثر الناس حمدًا لله تعالى"],
["الماحي","الذي يمحو الله به الكفر"],
["الحاشر","الذي يُحشر الناس على قدمه، أي يُبعثون بعده"],
["العاقب","الذي ليس بعده نبي"],
["المقفّي","الذي جاء على آثار الأنبياء وخَتَمهم"],
["نبي التوبة","الداعي إلى التوبة والمبيّن طريقها"],
["نبي الرحمة","الذي أرسله الله رحمةً للعالمين"]
];

function ad(n){var s=String(n);try{if(window.RMI&&RMI.lang()==="en")return s;}catch(e){}return s.replace(/\d/g,function(d){return "٠١٢٣٤٥٦٧٨٩".charAt(+d);});}
function sec(t,body){return '<section class="pp-sec"><h2 class="pp-h">'+STAR+'<span>'+t+'</span></h2>'+body+'</section>';}

function hero(){
  return '<div class="pp-hero">'+
    '<span class="pp-rays" aria-hidden="true"></span>'+
    '<span class="pp-emb" aria-hidden="true">'+EMB+'</span>'+
    '<div class="pp-cap"><span>الاسم الكامل لنبيّنا</span></div>'+
    '<span class="pp-name" role="img" aria-label="محمد">محمد</span>'+
    '<span class="pp-sal" aria-hidden="true">ﷺ</span>'+
    ORN+
    '<span class="pp-t1">رسول الله</span>'+
    '<span class="pp-t2">خاتم الأنبياء والمرسلين</span>'+
    '<span class="pp-dua">صلى الله عليه وعلى آله وسلم</span>'+
  '</div>';
}

function idCard(){
  return '<div class="pp-id">'+ID.map(function(r){return '<div class="pp-ic"><span>'+r[0]+'</span><b>'+r[1]+'</b></div>';}).join("")+'</div>';
}

function fullName(){
  var line=LIN.map(function(x,i){
    if(i===0)return '<span class="pr"><span class="nm me">محمد</span> <span class="sg">ﷺ</span></span>';
    return '<span class="pr"><span class="bn">بن</span> <span class="nm">'+x[0]+'</span></span>';
  }).join(" ");
  return '<div class="pp-full"><div class="pp-fl">'+line+'</div>'+
    '<div class="pp-nis"><span>الهاشمي</span><span>القرشي</span><span>العدناني</span></div></div>'+
    '<div class="pp-q h"><p>«إن الله اصطفى كنانة من ولد إسماعيل، واصطفى قريشًا من كنانة، واصطفى من قريش بني هاشم، واصطفاني من بني هاشم»</p><small>رواه مسلم</small></div>'+
    '<p class="pp-note">اتفق أهل السير والأنساب على نسبه ﷺ إلى عدنان، وعدنان من ذرية إسماعيل بن إبراهيم عليهما السلام، أما الآباء بين عدنان وإسماعيل فمختلف في تفصيلهم، فلا يُجزم بأسمائهم.</p>';
}

function tree(){
  return '<ol class="pp-tl">'+LIN.map(function(x,i){
    var cls=i===0?' class="me"':(i===LIN.length-1?' class="end"':'');
    return '<li'+cls+'><span class="pp-n">'+ad(i+1)+'</span><div class="pp-nd"><b>'+x[0]+'</b>'+(x[1]?'<small>'+x[1]+'</small>':'')+'</div></li>';
  }).join("")+'</ol>';
}

function names(){
  return '<div class="pp-nm">'+NMS.map(function(n){return '<div class="pp-nc"><b>'+n[0]+'</b><span>'+n[1]+'</span></div>';}).join("")+'</div>'+
    '<p class="pp-note">ثبتت هذه الأسماء في الصحيحين: ما رواه جبير بن مطعم رضي الله عنه (متفق عليه)، وما رواه أبو موسى الأشعري رضي الله عنه (رواه مسلم). وذُكر اسمه «محمد» في القرآن الكريم أربع مرات، واسمه «أحمد» مرة واحدة في سورة الصف.</p>';
}

function closing(){
  return '<div class="pp-end"><p>اللهم صلِّ وسلِّم وبارك على سيدنا محمد وعلى آله وصحبه أجمعين</p><small>قال ﷺ: «من صلى عليَّ صلاةً صلى الله عليه بها عشرًا»</small><small>رواه مسلم</small></div>'+
    '<div class="pp-src">المصادر: «السيرة النبوية» لابن هشام، وصحيح البخاري، وصحيح مسلم.</div>';
}

/* H: {inf} من index.html لعنوان الصفحة وزر الشرح */
function page(H){
  H=H||{};
  var info=H.inf?H.inf(["الاسم الكامل لنبيّنا محمد ﷺ، ونسبه الشريف إلى عدنان، وأسماؤه ﷺ الثابتة في الصحيحين.","المصادر: «السيرة النبوية» لابن هشام، وصحيح البخاري، وصحيح مسلم."]):"";
  return '<h1>اسم النبي ﷺ'+info+'</h1><div class="pp">'+
    hero()+
    sec("بطاقة التعريف",idCard())+
    sec("اسمه الكامل ونسبه الشريف",fullName())+
    sec("سلسلة النسب إلى عدنان",tree())+
    sec("أسماؤه ﷺ",names())+
    '<section class="pp-sec">'+closing()+'</section>'+
  '</div>';
}


/* ===== عرض الخطوط: اسم «محمد» يتبدّل كل ثانيتين بين كل خطوط استوديو «إنشاء صورة» (٤ مدمجة + ٢٥ تُحمَّل وتُحفظ) ===== */
var FI=-1,FT=0,FB={},FFAIL={},FREF=0;
function fontList(){try{if(window.RMNameFontList)return RMNameFontList()||[];}catch(e){}return [{fam:"Amiri Quran",ok:true,w:[400,700]}];}
/* تحميل الخطوط الناقصة بالتدريج (واحد في كل مرة) كي تدخل الدورة بدون انتظار */
function warm(){
  if(FB.on||!window.RMNameFontLoad)return;
  var L=fontList(),d=null,i;
  for(i=0;i<L.length;i++){if(!L[i].ok&&!FFAIL[L[i].fam]){d=L[i];break;}}
  if(!d)return;
  FB.on=1;
  RMNameFontLoad(d.fam).then(function(ok){if(!ok)FFAIL[d.fam]=1;},function(){FFAIL[d.fam]=1;}).then(function(){FB.on=0;});
}
/* ضبط الحجم تلقائيًا: كل خط يُقاس عرض «محمد» فيه نسبةً إلى الخط الأساسي، فيظهر الاسم بحجم متقارب في كل الخطوط */
function fit(fam,wt){
  try{
    var c=fit.c||(fit.c=document.createElement("canvas").getContext("2d"));
    if(!FREF){c.font="700 100px 'Amiri Quran'";FREF=c.measureText("محمد").width||200;}
    c.font=wt+" 100px '"+fam+"'";
    var w=c.measureText("محمد").width;
    if(!w)return 1;
    return Math.max(.6,Math.min(1.7,FREF/w));
  }catch(e){return 1;}
}
function applyFont(el,f){
  var wt=(f.w&&f.w.indexOf(700)<0)?400:700;
  var go=function(){
    el.style.opacity="0";
    setTimeout(function(){
      el.style.fontFamily="'"+f.fam+"','Amiri Quran',serif";
      el.style.fontWeight=String(wt);
      el.style.setProperty("--pp-fs",String(fit(f.fam,wt)));
      el.style.opacity="1";
    },260);
  };
  try{if(document.fonts&&document.fonts.load){Promise.all([document.fonts.load('700 100px "Amiri Quran"','محمد'),document.fonts.load(wt+' 100px "'+f.fam+'"','محمد')]).then(go,go);return;}}catch(e){}
  go();
}
function tick(){
  var el=document.querySelector(".pp-name");
  if(!el||document.hidden)return;
  warm();
  var L=fontList().filter(function(x){return x.ok;});
  if(!L.length)return;
  FI=(FI+1)%L.length;
  applyFont(el,L[FI]);
}
setInterval(tick,2000);
setTimeout(function(){try{tick();}catch(e){}},400);

window.RMPRO={page:page};
})();
