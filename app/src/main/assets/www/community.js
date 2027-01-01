(function(){'use strict';
var A=window.__rmApp;if(!A||!A.communityKit)return;var kit=A.communityKit,AI_RX=kit.reactionList,rxImg=kit.reactionIcon;
var pages=['coHub','coUser','coProfile','coGroup','coKhatma','coChat','coInfo','coSearch','coAdmin','coAch','coBoard','coTad','coWird','coTasbih','coStory','coStoryPost','coStoryArchive'];
var d={},gtab='home',my=null,userId='',groupId='',personId='',draft='',editPhoto='',editBanner='',avOpen=false,searchResult=null,menu='',rx='',ws=null,retry=null,wsDelay=1600,seq=0,epoch=0,failure='',pending={},working=false,requested=false,scrollerPos=null;
var B=window.RafiqCommunity,meLoaded=false,sendAttempt=null,setupOffered=false,replyTo=null,emoOpen=false,picker='',pickItems=[];
var CBG='auto',cbgSheet=false;
function cbgApply(){try{document.body.classList.remove('cbg-auto','cbg-dark','cbg-light','cbg-midnight','cbg-charcoal');document.body.classList.add('cbg-'+CBG);}catch(e){}}
function cbgInit(){try{var v=localStorage.getItem('rm_cbg');if(v&&/^(auto|dark|light|midnight|charcoal)$/.test(v))CBG=v;}catch(e){}cbgApply();}
function setChatBg(v){if(!/^(auto|dark|light|midnight|charcoal)$/.test(v))return;CBG=v;try{localStorage.setItem('rm_cbg',v);}catch(e){}cbgApply();cbgSheet=false;draw();}
function cbgSheetHTML(){
 var o=[['auto',T('تلقائي','Auto')],['dark',T('غامق','Dark')],['light',T('فاتح','Light')],['midnight',T('منتصف الليل','Midnight')],['charcoal',T('فحمي','Charcoal')]];
 return '<div class="co-shade" data-co="cbgclose"></div><div class="co-bgsheet" role="dialog"><b class="co-bgt">'+T('خلفية المحادثة','Chat wallpaper')+'</b>'
  +'<div class="co-bggrid">'+o.map(function(x){return '<button type="button" class="co-bgopt'+(CBG===x[0]?' on':'')+'" data-co="cbg'+x[0]+'"><i class="co-bgsw sw-'+x[0]+'"></i><span>'+x[1]+'</span></button>';}).join('')+'</div>'
  +'<p class="co-bgh">'+T('الخلفيات جوه التطبيق. «تلقائي» بيتبع وضع التطبيق.','Built in. Auto follows the app theme.')+'</p></div>';
}
var E=A.esc;function T(ar,en){return window.RMI&&window.RMI.lang()==='en'?en:ar;}
function c(v){return String(v);}
function n(v){return T(false,true)?String(v):String(v).replace(/\d/g,function(x){return '٠١٢٣٤٥٦٧٨٩'[+x];});}
function node(id){return document.getElementById(id);}
function tab(){return A.S.tab;}
var coStack=[];
function show(to){if(to!==tab()){coStack.push(tab());if(coStack.length>25)coStack.shift();A.go(to);}else draw();}
function backStep(){try{if(A&&typeof A.back==='function'){A.back();return true;}}catch(e){}try{if(typeof goBack==='function'){goBack();return true;}}catch(e){}return false;}
function btn(t,act,cls,extra){return '<button type="button" class="co-b '+(cls||'')+'" data-co="'+E(act)+'" '+(extra||'')+'>'+t+'</button>';}
function when(at){if(!at)return '';var d=new Date(at),now=new Date(),same=d.toDateString()===now.toDateString();
 var y=new Date(now.getTime()-86400000);if(same)return d.toLocaleTimeString(T(false,true)?'en':'ar-EG',{hour:'numeric',minute:'2-digit'});
 if(d.toDateString()===y.toDateString())return T('امس','Yesterday');
 if(d.getFullYear()!==now.getFullYear())return String(d.getDate()).padStart(2,'0')+'/'+String(d.getMonth()+1).padStart(2,'0')+'/'+d.getFullYear();
 return String(d.getDate()).padStart(2,'0')+'/'+String(d.getMonth()+1).padStart(2,'0');}
function preview(g){var k=g.last_kind&&g.last_kind!=='text'?(g.last_kind==='ayah'?T('آية','Verse'):g.last_kind==='dhikr'?T('ذكر','Dhikr'):T('دعاء','Dua'))+': ':'';var who=g.last_name?E(g.last_name)+': ':'',body=g.last_text?k+E(g.last_text):T('لا توجد رسائل بعد','No messages yet');return (who?who:'' )+body;}
function small(t){return '<span class="co-meta">'+t+'</span>';}
function photo(x){if(typeof x!=='string')return '';if(/^data:image\/jpeg;base64,([0-9A-Za-z+/]+={0,2})$/.test(x))return x.length<=400000?x:'';if(/^https:\/\/rafiq-community\.rfyqalmslm60\.workers\.dev\/v1\/i\/[0-9a-f-]{36}\/[0-9a-f]{8}$/.test(x))return x;if(/^https:\/\/rafiq-community\.rfyqalmslm60\.workers\.dev\/v1\/chwall\/[0-9a-f]{8}$/.test(x))return x;return '';}
function av(x,cls,link){x=x||{};var p=photo(x.photo)||photo(x.dm_photo||''),txt=p?'<img alt="" loading="lazy" decoding="async" src="'+p+'">':E((x.name||'?').trim().slice(0,1)||'?'),ring=d.ring&&x.id&&d.ring[x.id]?' co-hasstory':(d.ringSeen&&x.id&&d.ringSeen[x.id]?' co-hasstory-seen':'');return link?'<button type="button" class="co-av '+(cls||'')+ring+'" aria-label="'+E(T('ملف شخصي: ','Profile: ')+(x.name||''))+'" data-co="'+E('profile:'+x.id)+'">'+txt+'</button>':'<span class="co-av '+(cls||'')+ring+'">'+txt+'</span>';}
function ico(p){return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'+p+'</svg>';}
var XI=ico('<path d="M7 7l10 10M17 7L7 17"/>'),DV=ico('<path d="M12 5.5h.01M12 12h.01M12 18.5h.01" stroke-width="3.4"/>'),DH=ico('<path d="M5.5 12h.01M12 12h.01M18.500 12h.01" stroke-width="3.4"/>'),UPI=ico('<path d="M12 18V6M7 11l5-5 5 5"/>'),DNI=ico('<path d="M12 6v12M7 13l5 5 5-5"/>'),PLI=ico('<path d="M12 5v14M5 12h14"/>');
var vphoto=null,vkind='photo',vpid='',pmenu=false,chatmenu=false,msel='';
var TRASH='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M4 7h16M9.5 7V5.2A1.2 1.2 0 0 1 10.7 4h2.6a1.2 1.2 0 0 1 1.2 1.2V7M6.4 7l.8 11.3A1.8 1.8 0 0 0 9 20h6a1.8 1.8 0 0 0 1.8-1.7L17.6 7"/></svg>';
function coSecure(){try{
 if(my&&my.owner)return false;
 var self=!personId||(my&&personId===my.id);
 if(vphoto)return !self;
 if(tab()==='coProfile')return !self;
 if(story&&story.cur)return true;
 if(avOpen&&tab()==='coUser')return true;
 return false;}catch(e){return false;}}
var secNow=false,secSent=false;
/* الحماية على الصور والستوري فقط: كل نداء يرسل الحالة الحقيقية، وأول نداء بعد تحميل الصفحة يرسلها دائمًا
   حتى لا تبقى حماية قديمة عالقة من شاشة سابقة. */
function secure(on){on=!!on;if(on===secNow&&secSent)return;secNow=on;secSent=true;try{if(window.__rmNativeCall)window.__rmNativeCall('secure',{on:on});}catch(e){}}
var crop=null;
function cropOpen(src,target){crop={src:src,target:target,gid:groupId,ratio:target==='banner'?3:(target==='wall'||target==='chwall'||target==='chstory')?9/16:1,x:0.5,y:0.5,z:1};draw();}
function cropDrop(){var w=node('rm-extcrop');if(w)w.remove();}
function cropClose(){crop=null;cropDrop();draw();}
/* قص مربع من خارج صفحات المجتمع (نافذة تعديل الاسم والصورة) */
var extDone=null;
window.rmPickSquare=function(done){extDone=done;pickFile('rm-ext');};
function cropExt(src){crop={src:src,target:'ext',ratio:1,x:0.5,y:0.5,z:1};cropDrop();var w=document.createElement('div');w.id='rm-extcrop';w.className='rm-co';w.innerHTML=cropScreen();document.body.appendChild(w);}
function cropExport(){
 if(!crop)return;
 var c0=crop,img=new Image();
 img.onload=function(){
  if(c0.target==='chat'){cropChat(c0,img);return;}
  if(c0.target==='ext'){var ex=document.createElement('canvas');ex.width=ex.height=256;var side=Math.min(img.naturalWidth,img.naturalHeight)/c0.z;ex.getContext('2d').drawImage(img,(img.naturalWidth-side)*c0.x,(img.naturalHeight-side)*c0.y,side,side,0,0,256,256);crop=null;cropDrop();if(extDone)extDone(ex.toDataURL('image/jpeg',.82));return;}
  var W=c0.target==='banner'?1080:c0.target==='wall'?720:(c0.target==='chwall'||c0.target==='chstory')?810:c0.target==='group'?240:640,H=Math.round(W/c0.ratio);
  var cv=document.createElement('canvas');cv.width=W;cv.height=H;
  var ctx=cv.getContext('2d');
  var sr=img.naturalWidth/img.naturalHeight,tr=W/H,sw,sh,sx,sy;
  if(sr>tr){sh=img.naturalHeight;sw=sh*tr;}else{sw=img.naturalWidth;sh=sw/tr;}
  sw/=c0.z;sh/=c0.z;sx=(img.naturalWidth-sw)*c0.x;sy=(img.naturalHeight-sh)*c0.y;
  ctx.drawImage(img,sx,sy,sw,sh,0,0,W,H);
  var target=c0.target,max=(target==='banner'||target==='wall')?160000:target==='chwall'?128000:target==='chstory'?58000:30000,q=0.86,out=cv.toDataURL('image/jpeg',q);
  while(out.length>max&&q>0.3){q-=0.08;out=cv.toDataURL('image/jpeg',q);}
  while(out.length>max&&cv.width>120){var sm=document.createElement('canvas');sm.width=Math.round(cv.width*.8);sm.height=Math.round(cv.height*.8);sm.getContext('2d').drawImage(cv,0,0,sm.width,sm.height);cv=sm;out=cv.toDataURL('image/jpeg',.7);}
  crop=null;
  if(target==='chstory'){cropDrop();chStoryCompose(out);return;}
  if(target==='chwall'){cropDrop();if(!ch||!ch.info){A.toast(error('bad_input'));return;}req('chEdit',{name:ch.info.name,about:ch.info.about,wall:out}).then(function(r){chSet(r);A.toast(T('تم حفظ الخلفية','Wallpaper saved'));},chFail);return;}
  if(target==='group'||target==='wall'){var ga={group:c0.gid};ga[target==='wall'?'wall':'photo']=out;draw();savePic('editGroup',ga,T('تم حفظ الصورة','Photo saved'));return;}
  if(!my){if(target==='banner')editBanner=out;else editPhoto=out;draw();return;}
  if(target==='banner')savePic('saveBanner',{banner:out},T('تم حفظ البانر','Banner saved'));
  else addAvatar(out);
 };
 img.onerror=function(){crop=null;failure='bad_image';draw();};
 img.src=c0.src;
}
function cropChat(c0,img){
 var sr=img.naturalWidth/img.naturalHeight,sw,sh;
 if(sr>c0.ratio){sh=img.naturalHeight;sw=sh*c0.ratio;}else{sw=img.naturalWidth;sh=sw/c0.ratio;}
 sw/=c0.z;sh/=c0.z;
 var cv=document.createElement('canvas');cv.width=Math.max(1,Math.round(sw));cv.height=Math.max(1,Math.round(sh));
 cv.getContext('2d').drawImage(img,(img.naturalWidth-sw)*c0.x,(img.naturalHeight-sh)*c0.y,sw,sh,0,0,cv.width,cv.height);
 cv.toBlob(function(bl){crop=null;if(bl&&mprev){URL.revokeObjectURL(mprev.url);mprev.file=new File([bl],'crop.jpg',{type:'image/jpeg'});mprev.url=URL.createObjectURL(mprev.file);}draw();},'image/jpeg',.92);
}
function cropStyle(){var p=(crop.x*100)+'% '+(crop.y*100)+'%';return 'object-position:'+p+';transform-origin:'+p+';transform:scale('+crop.z+')';}
/* مثل تيليجرام: الصورة المختارة تصبح الأساسية */
function toTop(i){var p=(d.photos&&d.photos.items)||[];if(i<=0||!p[i])return loadPhotos();var id=p[i].id;return req('movePhoto',{id:id,dir:-1}).then(loadPhotos).then(function(){return toTop(i-1);});}
/* فشل الحفظ يظهر دائمًا ومعه رمز السبب */
function saveFailed(e){failure=e;A.toast(T('لم تُحفظ الصورة: ','The photo was not saved: ')+error(e)+' ('+String(e&&e.message||e)+')');draw();}
/* لا تضيع الصورة إذا كان طلب آخر يعمل: ننتظر انتهاءه ثم نحفظ */
function savePic(op,args,done){if(working){setTimeout(function(){savePic(op,args,done);},300);return;}
 working=true;var ep=epoch;failure='';
 req(op,args).then(function(r){working=false;if(ep!==epoch)return;apply(r);A.toast(done);load(tab());},function(e){working=false;if(ep===epoch)saveFailed(e);});}
function addAvatar(out){var p=(d.photos&&d.photos.items)||[];
 (p.length>=6?req('delPhoto',{id:p[5].id}):Promise.resolve()).then(function(){return req('addPhoto',{photo:out});}).then(loadPhotos).then(function(){return toTop(d.photos.items.length-1);}).then(function(){return req('saveProfile',{name:my.name,username:my.username,photo:out,level:my.level||''});}).then(function(r){if(r.me)my=r.me;draw();}).then(function(){A.toast(T('تم حفظ الصورة','Photo saved'));},saveFailed);}
function letterAvatar(n){var v=document.createElement('canvas');v.width=v.height=320;var x=v.getContext('2d');x.fillStyle='#1f6b4d';x.fillRect(0,0,320,320);x.fillStyle='#fff';x.font='700 150px "IBM Plex Sans Arabic",sans-serif';x.textAlign='center';x.textBaseline='middle';x.fillText(String(n||'?').trim().charAt(0).toUpperCase(),160,170);return v.toDataURL('image/jpeg',.85);}
function avSheet(){var p=(d.photos&&d.photos.items)||[];return '<div class="co-sheetwrap" data-co="closesheet"><div class="co-sheet">'
 +btn(T('اختيار من المعرض','Choose from gallery'),'fromGallery','co-primary co-full')+btn(T('التقاط بالكاميرا','Take a photo'),'fromCamera','co-full')
 +(p.length?'<div class="co-avlist">'+p.map(function(x,i){return '<div><button type="button" data-co="view:'+E(x.id)+'"><img alt="" loading="lazy" decoding="async" src="'+photo(x.photo)+'"></button>'+(i?btn(T('أساسية','Set'),'mainphoto:'+i):'<small>'+T('الأساسية','Main')+'</small>')+btn('✕','delphoto:'+x.id,'co-danger')+'</div>';}).join('')+'</div>':'')+'</div></div>';}
function cropScreen(){
 if(!crop)return '';
 return '<div class="co-cropwrap"><div class="co-cropbox"><div class="co-cropframe" style="aspect-ratio:'+crop.ratio+';width:min(100%,calc(56vh * '+crop.ratio+'));margin:0 auto"><img id="co-cropimg" alt="" src="'+crop.src+'" style="'+cropStyle()+'"></div><input id="co-zoom" type="range" min="1" max="3" step="0.01" value="'+crop.z+'" aria-label="'+E(T('تكبير','Zoom'))+'">'
  +(crop.target==='chat'?'<div class="co-actions">'+btn(T('الأصلي','Original'),'cratio:o')+btn('1:1','cratio:1/1')+btn('4:5','cratio:4/5')+btn('16:9','cratio:16/9')+'</div>':'')
  +'<p class="co-meta">'+T('اسحب الصورة لتحديد الجزء الظاهر.','Drag the photo to choose the part that shows.')+'</p>'
  +'<div class="co-actions">'+btn(T('إلغاء','Cancel'),'cropcancel')+btn(crop.target==='chat'?T('تم','Done'):T('حفظ','Save'),'cropdone','co-primary')+'</div></div></div>';
}
var CAM='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="4" width="18" height="16" rx="5"/><circle cx="8.8" cy="9.3" r="1.7"/><path d="M4 17.5l4.6-4.3a2 2 0 0 1 2.7 0l1.7 1.5 2.6-2.6a2 2 0 0 1 2.8 0L21 14.6"/></svg>';
function bannerBlock(){
 var x=my||{},bn=editBanner||(x.banner?photo(x.banner):'');
 return '<div class="co-cover"><div class="co-banner'+(bn?'':' co-banner-empty')+'"'+(bn?' style="--bn:url('+bn+')" data-co="viewbanner" role="button" tabindex="0" aria-label="'+E(T('عرض البانر','View banner'))+'"':'')+'>'+(bn?'':'<span>'+T('بانر 3:1','Banner 3:1')+'</span>')+'</div>'
  +'<button type="button" class="co-cam co-covercam" data-co="pickBanner" aria-label="'+E(T('غيّر البانر','Change banner'))+'">'+CAM+'</button>'
  +'</div>';
}
function trow(id,label,v,placeholder,max,ltr){return '<div class="co-trow"><label for="'+id+'">'+label+'</label>'+(id==='co-un'?'<span dir="ltr" style="display:flex;align-items:center;gap:2px;padding-left:104px"><b aria-hidden="true">@</b>':'')+'<input class="co-tin"'+(id==='co-un'?' style="text-align:left"':'')+' id="'+id+'" value="'+E(v||'')+'" placeholder="'+E(placeholder||'')+'" maxlength="'+max+'" autocomplete="off"'+(ltr?' dir="ltr" autocapitalize="none" spellcheck="false"':'')+'>'+(id==='co-un'?'</span>':'')+btn(d.saved?T('تم الحفظ','Saved'):T('حفظ','Save'),'saveProfile','co-primary co-rowsave')+'</div>';}
function galleryCard(){
 var ph=d.photos||{items:[]},items=ph.items||[];
 var cell=function(x,i){
  var up=i>0,down=i<items.length-1,pri=i===0;
  var slot=function(on,act,label,glyph,cls){return '<button type="button" class="co-mini-btn'+(cls?' '+cls:'')+'" data-co="'+E(act)+'" aria-label="'+E(label)+'"'+(on?'':' disabled tabindex="-1" aria-hidden="true"')+'>'+glyph+'</button>';};
  return '<div class="co-galit">'
   +'<button type="button" class="co-galthumb" data-co="'+E('view:'+x.id)+'" aria-label="'+E(T('عرض الصورة','View photo'))+'"><img alt="" loading="lazy" decoding="async" src="'+photo(x.photo)+'"></button>'
   +'<span class="co-galbadge">'+(pri?'<span class="co-pill co-ok">'+T('الأساسية','Primary')+'</span>':'')+'</span>'
   +slot(up,'mvphoto:'+x.id+':-1',T('قدّم الصورة','Move up'),UPI)
   +slot(down,'mvphoto:'+x.id+':1',T('أخّر الصورة','Move down'),DNI)
   +slot(true,'delphoto:'+x.id,T('حذف الصورة','Delete photo'),XI,'co-danger')
   +'</div>';};
 return '<h2 class="co-section">'+T('صوري','My photos')+'</h2><div class="card">'
  +small(T('الصورة الأولى هي التي تظهر في المحادثة وقوائم المشاركين. يمكنك رفع حتى 6 صور وتغيير ترتيبها.','The first photo is the one shown in chat and member lists. You can keep up to 6 and reorder them.'))
  +(items.length?'<div class="co-gal">'+items.map(cell).join('')+'</div>':'')
  +'<div class="co-actions">'+btn(T('أضف صورة','Add photo'),'pickAvatar','co-primary')+'</div>'
  +(items.length?'':'<p class="co-meta">'+T('يلزم حفظ صورة واحدة على الأقل لحفظ الملف الشخصي.','At least one photo is needed to save the profile.')+'</p>')
  +pPick('co-avatar')+'</div>';
}
/* توثيق صاحب التطبيق: اسم المستخدم محجوز له في السيرفر */
/* هدايا مجسّمة أصلية (SVG من تصميمنا، مش من تيليجرام): خفيفة وبتتكبر من غير ما تفقد الجودة */
var GIFTS={
 trophy:{ar:'كأس ذهبي',en:'Golden trophy',st:5000},
 necklace:{ar:'قلادة قلب',en:'Heart necklace',st:3500},
 star:{ar:'نجمة ضوئية',en:'Sparkle star',st:2500},
 bear:{ar:'دبدوب محشو',en:'Plush bear',st:1800},
 cap:{ar:'قبعة',en:'Cap',st:1200},
 lion:{ar:'أسد صغير',en:'Little lion',st:900}
};
var GIFT_ORDER=['trophy','necklace','star','bear','cap','lion'];
function giftArt(id){
 var G={
 trophy:'<defs><linearGradient id="tg1" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff0bb"/><stop offset=".45" stop-color="#f0c052"/><stop offset="1" stop-color="#a9741a"/></linearGradient><linearGradient id="tg2" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff6d4"/><stop offset="1" stop-color="#dfa52c"/></linearGradient></defs>'
  +'<path d="M21 11h22v9.5A11 11 0 0 1 21 20.5Z" fill="url(#tg1)"/>'
  +'<path d="M21 14c-4.6 0-7 1.8-7 5.2s3 6 7 6" fill="none" stroke="url(#tg2)" stroke-width="3" stroke-linecap="round"/>'
  +'<path d="M43 14c4.6 0 7 1.8 7 5.2s-3 6-7 6" fill="none" stroke="url(#tg2)" stroke-width="3" stroke-linecap="round"/>'
  +'<path d="M29.5 32h5v8h-5z" fill="url(#tg2)"/><path d="M22 42h20l2.5 6h-25z" fill="url(#tg1)"/>'
  +'<path d="M25 14v5c0 4 2.4 6.6 5.5 7.4" stroke="#fffbe8" stroke-width="2.2" fill="none" stroke-linecap="round" opacity=".8"/>',
 star:'<defs><radialGradient id="sg1" cx=".38" cy=".32" r=".8"><stop offset="0" stop-color="#fffbe0"/><stop offset=".5" stop-color="#ffd75e"/><stop offset="1" stop-color="#e09a12"/></radialGradient></defs>'
  +'<circle cx="32" cy="33" r="20" fill="#ffd75e" opacity=".18"/>'
  +'<path d="M32 7.5 38.9 24l17.6 1.4-13.4 11.6 4.1 17.2L32 45.2 16.8 54.2l4.1-17.2L7.5 25.4 25.1 24Z" fill="url(#sg1)"/>'
  +'<path d="M32 7.5 38.9 24l17.6 1.4-13.4 11.6 4.1 17.2L32 45.2Z" fill="#fff3bf" opacity=".45"/>'
  +'<path d="M22 17.5 19 12M45 15l4-4M50 40l6 2M14 38l-6 3" stroke="#fff7cf" stroke-width="2.4" stroke-linecap="round" opacity=".9"/>'
  +'<circle cx="32" cy="33" r="3" fill="#fffdf0" opacity=".9"/>',
 necklace:'<defs><radialGradient id="ng1" cx=".35" cy=".3" r=".8"><stop offset="0" stop-color="#ff9fb4"/><stop offset=".55" stop-color="#e0395e"/><stop offset="1" stop-color="#8c1130"/></radialGradient></defs>'
  +'<path d="M15 11c0 15 6.5 23 17 23s17-8 17-23" fill="none" stroke="#e9d7a2" stroke-width="2.4" stroke-linecap="round"/>'
  +'<circle cx="32" cy="35" r="2.1" fill="#f6e7bb"/>'
  +'<path d="M32 52c-7-4.6-10.5-8-10.5-12.2A5.6 5.6 0 0 1 32 36a5.6 5.6 0 0 1 10.5 3.8C42.5 44 39 47.4 32 52Z" fill="url(#ng1)"/>'
  +'<path d="M26 40.5a3.4 3.4 0 0 1 3.4-3.2" stroke="#ffdbe3" stroke-width="1.9" fill="none" stroke-linecap="round"/>',
 lion:'<defs><radialGradient id="lg1" cx=".35" cy=".3" r=".85"><stop offset="0" stop-color="#ffd79a"/><stop offset=".55" stop-color="#e0913a"/><stop offset="1" stop-color="#9c561a"/></radialGradient><radialGradient id="lg2" cx=".4" cy=".3" r=".8"><stop offset="0" stop-color="#ffe3b8"/><stop offset="1" stop-color="#d98b34"/></radialGradient></defs>'
  +'<circle cx="32" cy="33" r="21" fill="url(#lg1)"/>'
  +'<circle cx="32" cy="34" r="14.5" fill="url(#lg2)"/>'
  +'<circle cx="26.5" cy="31" r="2.3" fill="#2b1a0c"/><circle cx="37.5" cy="31" r="2.3" fill="#2b1a0c"/>'
  +'<path d="M32 36.5c-2.2 0-3.6 1.2-3.6 2.4 0 1.6 1.8 2.6 3.6 2.6s3.6-1 3.6-2.6c0-1.2-1.4-2.4-3.6-2.4Z" fill="#8a4a18"/>'
  +'<path d="M32 41.5v2.4M28.6 44.4c1 1.2 2.2 1.8 3.4 1.8s2.4-.6 3.4-1.8" stroke="#7a4214" stroke-width="1.4" fill="none" stroke-linecap="round"/>'
  +'<path d="M20 18a14 14 0 0 1 9-6" stroke="#ffe9c9" stroke-width="2.4" fill="none" stroke-linecap="round" opacity=".7"/>',
 cap:'<defs><linearGradient id="kg1" x1="0" y1="0" x2=".6" y2="1"><stop offset="0" stop-color="#2f9a70"/><stop offset=".6" stop-color="#1f6b4d"/><stop offset="1" stop-color="#123f2d"/></linearGradient></defs>'
  +'<path d="M13 41a19 17.5 0 0 1 38 0Z" fill="url(#kg1)"/>'
  +'<path d="M13 41h40c5 0 8 3.2 8 6.6S58 54 53 54H15c-5 0-8-3 0-6.4S13 41 13 41Z" fill="#17553c"/>'
  +'<circle cx="32" cy="24.5" r="3.1" fill="#e6c77c"/>'
  +'<path d="M22 36a11 11 0 0 1 6-9" stroke="#8fe0bd" stroke-width="2.2" fill="none" stroke-linecap="round" opacity=".7"/>',
 bear:'<defs><radialGradient id="bg1" cx=".35" cy=".28" r=".85"><stop offset="0" stop-color="#e0a978"/><stop offset=".55" stop-color="#b8763f"/><stop offset="1" stop-color="#7d4a22"/></radialGradient><radialGradient id="bg2" cx=".4" cy=".35" r=".8"><stop offset="0" stop-color="#ffdfc0"/><stop offset="1" stop-color="#e0a97b"/></radialGradient></defs>'
  +'<circle cx="18" cy="20" r="8" fill="url(#bg1)"/><circle cx="46" cy="20" r="8" fill="url(#bg1)"/>'
  +'<circle cx="18" cy="20" r="4" fill="#e8bb92"/><circle cx="46" cy="20" r="4" fill="#e8bb92"/>'
  +'<circle cx="32" cy="34" r="18" fill="url(#bg1)"/>'
  +'<ellipse cx="32" cy="41" rx="10" ry="8" fill="url(#bg2)"/>'
  +'<circle cx="25.5" cy="30" r="2.4" fill="#2b1a0c"/><circle cx="38.5" cy="30" r="2.4" fill="#2b1a0c"/>'
  +'<ellipse cx="32" cy="38" rx="3.2" ry="2.4" fill="#3a2413"/>'
  +'<path d="M32 40.5v2M29.4 43c.8 1 1.7 1.4 2.6 1.4s1.8-.4 2.6-1.4" stroke="#5c3a1e" stroke-width="1.4" fill="none" stroke-linecap="round"/>'
  +'<path d="M21 20a12 12 0 0 1 7-5" stroke="#ffd9b8" stroke-width="2.2" fill="none" stroke-linecap="round" opacity=".55"/>',
 };
 return '<svg viewBox="0 0 64 64" aria-hidden="true" focusable="false">'+(G[id]||G.trophy)+'</svg>';
}
function fxOf(x){var f=x&&x.fx;if(!f||typeof f!=='object')return null;return f;}
function fxParts(x){var f=fxOf(x);return f&&(f.particles==='gold'||f.particles==='green')?f.particles:'';}
function fxGifts(x){var f=fxOf(x);var g=f&&Array.isArray(f.gifts)?f.gifts.filter(function(i){return !!GIFTS[i];}):[];return g.slice(0,5);}
function chGifts(){return '';}
function chShelfHtml(){return '';}
function giftShelf(x){return '';}
var giftIO=null;
function giftAnimBoot(){
 try{
  var sh=document.querySelector('.co-giftshelf');if(!sh)return;
  if(!('IntersectionObserver' in window)){sh.classList.add('live');return;}
  if(!giftIO)giftIO=new IntersectionObserver(function(es){es.forEach(function(e){e.target.classList.toggle('live',e.isIntersecting);});},{threshold:0.15});
  giftIO.disconnect();giftIO.observe(sh);
 }catch(e){}
}
function giftView(id){var g=GIFTS[id];if(!g)return;var o=document.querySelector('.co-giftview');if(o)o.remove();
 o=document.createElement('div');o.className='rm-co co-giftview';o.setAttribute('role','dialog');o.setAttribute('aria-modal','true');
 o.innerHTML='<div class="gv-card"><div class="gv-art">'+giftArt(id)+'</div><b>'+E(T(g.ar,g.en))+'</b><small>'+c(g.st)+' ★</small></div>';
 o.addEventListener('click',function(){o.remove();});
 document.body.appendChild(o);}
function fxBoot(){var cv=document.querySelector('.co-prof .co-fxcv');if(!cv||cv._run)return;cv._run=1;
 var dpr=Math.min(2,window.devicePixelRatio||1),S=124;cv.width=Math.round(S*dpr);cv.height=Math.round(S*dpr);cv.style.width=S+'px';cv.style.height=S+'px';
 var ctx=cv.getContext('2d');if(!ctx)return;var green=cv.getAttribute('data-kind')==='green';
 var P=[],i;for(i=0;i<18;i++)P.push({a:Math.random()*Math.PI*2,r:42+Math.random()*15,s:0.004+Math.random()*0.008,sz:1.2+Math.random()*2.2,ph:Math.random()*6.28});
 var last=0;
 function frame(t){
  if(!cv.isConnected)return;
  if(document.hidden){requestAnimationFrame(frame);return;}
  if(t-last<32){requestAnimationFrame(frame);return;}last=t;
  ctx.setTransform(dpr,0,0,dpr,0,0);ctx.clearRect(0,0,S,S);
  var cx=S/2,cy=S/2;
  for(var k=0;k<P.length;k++){var p=P[k];p.a+=p.s;
   var rr=p.r+Math.sin(p.a*2+p.ph)*2.4,x=cx+Math.cos(p.a)*rr,y=cy+Math.sin(p.a)*rr;
   var al=0.42+0.5*(0.5+0.5*Math.sin(p.a*3+p.ph));
   var g=ctx.createRadialGradient(x,y,0,x,y,p.sz*5);
   g.addColorStop(0,green?'rgba(120,215,168,'+al+')':'rgba(240,214,150,'+al+')');
   g.addColorStop(1,green?'rgba(120,215,168,0)':'rgba(240,214,150,0)');
   ctx.fillStyle=g;ctx.beginPath();ctx.arc(x,y,p.sz*5,0,6.2832);ctx.fill();
   ctx.fillStyle=green?'rgba(190,245,215,'+(al*0.9)+')':'rgba(255,247,225,'+(al*0.9)+')';
   ctx.beginPath();ctx.arc(x,y,p.sz,0,6.2832);ctx.fill();
  }
  requestAnimationFrame(frame);
 }
 requestAnimationFrame(frame);
}
function fxPanel(target){var src=target==='ch'?(ch&&ch.info)||{}:(my||{}),p=fxPick.p||'none',sel=fxPick.g||[];
 var row=function(label,items,cur,act){return '<div class="co-fxrow"><span>'+label+'</span><div class="co-fxopts">'+items.map(function(it){return btn(it[1],act+':'+it[0],cur===it[0]?'co-primary':'');}).join('')+'</div></div>';};
 return '<div class="card co-fxpanel"><h2 class="co-section">'+T('حركات البروفايل','Profile effects')+'</h2>'
  +row(T('جزيئات حول الصورة','Particles around the photo'),[['none',T('مقفولة','Off')],['gold',T('ذهبي','Gold')],['green',T('أخضر','Green')]],p,'fxp')

  +'<div class="co-actions">'+btn(T('احفظ الحركات','Save effects'),target==='ch'?'chfxsave':'fxsave','co-primary')+btn(T('امسح الحركات','Remove effects'),target==='ch'?'chfxclear':'fxclear','co-danger')+'</div>'
  +'<p class="pf-note">'+T('تظهر لكل من يفتح ملفك، والحركات خفيفة ومش بتستهلك بطارية.','Everyone who opens your profile sees these. They are light on battery.')+'</p></div>';
}
var fxPick={p:'none',g:[]};
function fxSave(target){var fx={particles:fxPick.p==='none'?null:fxPick.p,gifts:[]};
 if(target==='ch'){req('chEdit',{name:ch.info.name,about:ch.info.about,fx:fx}).then(function(r){chSet(r);A.toast(T('تم الحفظ','Saved'));chFxOpen=false;chShow();giftAnimBoot();},chFail);return;}
 run('setProfileFx',{fx:fx},function(r){if(my)my.fx=(r&&r.fx)||null;d.profile=my;A.toast(T('تم الحفظ','Saved'));draw();queueMicrotask(fxBoot);});}
var APP_OWNER_ID='b4734e90-61e9-4a2e-b7e2-983377617d6a';
function vf(x){if(!x)return '';var own=(Number(x.owner)===1||String(x.id||'')===APP_OWNER_ID);
 var ok=(Number(x.verified)===1||own||String(x.username||'').toLowerCase()==='oliver');
 var b=ok?'<span role="button" tabindex="0" class="co-vbtn" onclick="__vpopOpen(\''+E(String(x.id||''))+'\')" aria-label="'+E(T('علامة التوثيق','Verification'))+'">'+badgeImg(x.vc)+'</span>':'';
 return b+(own?'<img class="co-ownbadge" src="images/owner-badge.jpg" alt="">':'');}
function tag(u){return '<bdi dir="ltr">@'+E(u||'')+'</bdi>';}
function invPerson(x){return '<div class="co-row co-item" data-co="invite:'+x.id+'">'+av(x,'',false)+'<div class="co-flex"><b class="co-trunc co-title">'+E(x.name)+vf(x)+'</b>'+small(tag(x.username))+'</div>'+btn(T('الملف','Profile'),'profile:'+x.id)+'</div>';}
function person(x,extra){return '<div class="co-row co-item">'+av(x,'',true)+'<div class="co-flex"><b class="co-trunc co-title">'+E(x.name)+vf(x)+'</b>'+small(tag(x.username))+(x.seen&&!(my&&x.id===my.id)&&typeof seenLine==='function'?seenLine(x):'')+'</div>'+(extra||'')+'</div>';}
function head(h,sub,ico){return '<div class="co-head"><div><h1>'+h+'</h1>'+(sub?small(sub):'')+'</div>'+(ico?'<span class="co-mark" style="background:var(--sf2);color:var(--gr)">'+A.ic(ico)+'</span>':'')+'</div>';}
function empty(t,action){return '<div class="card co-empty">'+t+(action?'<div class="co-actions" style="justify-content:center">'+action+'</div>':'')+'</div>';}
function field(id,label,v,placeholder,max,ltr){return '<div class="co-fld"><label for="'+id+'">'+label+'</label><input class="co-in" id="'+id+'" value="'+E(v||'')+'" placeholder="'+E(placeholder||'')+'" maxlength="'+max+'" autocomplete="off"'+(ltr?' dir="ltr" autocapitalize="none" spellcheck="false"':'')+'></div>';}
function pPick(){return '';}
/* اختيار الصور والفيديو: داخل التطبيق ينسخ أندرويد الملف بنفسه (مثل ودجت الصور) ثم يقرؤه التطبيق؛ وفي المتصفح حقل ملف ثابت خارج الصفحة */
function pickFile(id,accept,capture){
 if(!capture&&window.__rmNativeCall){
  window.__rmNativeCall('pickMedia',{video:/video/.test(accept||'')}).then(function(r){
   if(r&&r.pickErr){A.toast(r.pickErr==='big'?T('المقطع أكبر من ١٢ ميجابايت. اختر مقطعًا أقصر.','This clip is over 12 MB. Choose a shorter one.'):T('تعذّر فتح هذا الملف.','Could not open this file.'));return;}
   if(!r||!r.pickFile){A.toast(T('تعذّر فتح هذا الملف.','Could not open this file.'));return;}
   return fetch('/pick/'+r.pickFile).then(function(x){if(!x.ok)throw 0;return x.blob();}).then(function(bl){
    var pf=new File([bl],r.pickFile,{type:r.pickMime||'image/jpeg'});if(r.pickHd)pf.__hd=1;
    picked({id:id,value:'',files:[pf],getAttribute:function(){return null;}});});
  }).catch(function(){A.toast(T('تعذّر فتح هذا الملف.','Could not open this file.'));});
  return;
 }
 var i=node(id);
 if(!i){i=document.createElement('input');i.type='file';i.id=id;i.className='co-pfile';document.body.appendChild(i);}
 i.accept=accept||'image/*';if(capture)i.setAttribute('capture',capture);else i.removeAttribute('capture');i.value='';i.click();}
/* صلاحية الميكروفون/الكاميرا: تُطلب قبل الاستخدام، ومع الرفض تظهر رسالة تشرح السبب */
function needPerm(name,go){
 if(!window.__rmNativeCall){go();return;}
 window.__rmNativeCall('perm',{name:name}).then(function(r){
  var p=r&&r.perm;if(p==='ok'){go();return;}
  var what=name==='camera'?T('الكاميرا والميكروفون','the camera and microphone'):T('الميكروفون','the microphone');
  var msg=T('التطبيق محتاج صلاحية '+what+' عشان '+(name==='camera'?'تصوّر':'تسجّل')+' وترسل في المحادثة.','The app needs permission for '+what+' to record and send in the chat.');
  if(p==='blocked'){appAsk(msg+'\n'+T('الصلاحية مقفولة من الإعدادات. تفتح إعدادات التطبيق؟','Permission is blocked. Open the app settings?'),function(){window.__rmNativeCall('openAppSettings');});}
  else A.toast(msg);
 });
}
function action(t,act){return btn(t,act,'co-primary co-full');}
function req(op,args){if(op==='saveProfile'&&args&&args.bio!==undefined){var a2=Object.assign({},args);delete a2.bio;try{localStorage.setItem('rm-bio',args.bio);}catch(e){}return req0(op,args).catch(function(err){if(err==='bad_input')return req0(op,a2);throw err;}).then(bioKeep);}return req0(op,args).then(bioKeep);}
function bioKeep(d){try{if(d&&d.me&&d.me.bio===undefined)d.me.bio=localStorage.getItem('rm-bio')||'';}catch(e){}return d;}
function req0(op,args){return new Promise(function(ok,no){
 if(!B||typeof B.postMessage!=='function'){no('unavailable');return;}
 var id='co_'+(++seq),t=setTimeout(function(){delete pending[id];no('offline');},op==='mediaUp'?90000:18000);
 pending[id]=function(r){clearTimeout(t);if(r.ok)ok(r.data||{});else no(r.error||'offline');};
 var ax=args||{};if(!('imgs' in ax))ax.imgs=1;
 try{B.postMessage(JSON.stringify({id:id,op:op,args:ax}));}catch(e){clearTimeout(t);delete pending[id];no('offline');}
});}
if(B&&typeof B.addEventListener==='function')B.addEventListener('message',function(e){try{var r=JSON.parse(e.data),fn=pending[r.id];if(fn){delete pending[r.id];fn(r);}}catch(e){}});
var err={story_limit:['وصلت لأقصى عدد قصص خلال ٢٤ ساعة.','You reached the story limit for 24 hours.'],daily_limit:['بلغت الختمة والمحادثة الحد اليومي. حاول غدًا؛ بقية التطبيق تعمل.','Chat and group khatmas reached their daily limit. Try tomorrow; the rest of the app still works.'],profile_required:['أكمل ملفك الشخصي أولًا.','Set up your profile first.'],group_limit:['بلغت الحد الأقصى للمجموعات.','You reached the group limit.'],offline:['تعذّر الاتصال. حاول مرة أخرى.','Could not connect. Try again.'],unavailable:['الخدمة غير متاحة حاليًا.','Service is not available right now.'],signed_out:['سجّل الدخول أولًا.','Sign in first.'],username_taken:['اسم المستخدم مستخدم بالفعل. اختر اسمًا آخر.','Username taken. Try another.'],bad_username:['اكتب من 5 إلى 24 حرفًا إنجليزيًا أو رقمًا؛ يُسمح بالنقطة والشرطة السفلية.','Use 5–24 letters or numbers; dots and underscores are allowed.'],photo_required:['اختر صورة لملفك الشخصي أولًا.','Choose your profile photo first.'],bad_input:['راجع البيانات وحاول مرة أخرى.','Check the details and try again.'],bad_image:['تعذّرت قراءة هذه الصورة. اختر صورة أخرى.','Could not read this image. Choose another.'],bad_video:['تعذّر قراءة هذا المقطع. اختر مقطعًا أصغر من ١٢ ميجابايت.','Could not read this clip. Choose one under 12 MB.'],no_mic:['لم يُسمح باستخدام الميكروفون. اسمح للتطبيق بالميكروفون ثم جرّب مرة أخرى.','Microphone access was not allowed. Allow it for the app and try again.'],too_large:['الملف أكبر من المسموح.','The file is too large.'],not_found:['هذا العنصر غير متاح.','This is no longer available.'],banned:['هذا الحساب محظور من استخدام رفيق.','This account is blocked from using Rafiq.'],not_member:['أنت لست عضوًا في المجموعة الآن.','You are no longer in this group.'],group_full:['اكتملت المجموعة بالخمسة.','The group already has five members.'],not_started:['تبدأ الختمة عند اكتمال 5 أعضاء.','The khatma starts when five members have joined.'],forbidden:['هذا الإجراء غير مسموح.','You do not have permission.'],muted:['تم إيقاف إرسال الرسائل مؤقتًا.','You are temporarily muted.'],prohibited:['تحتوي الرسالة على كلمة غير مسموحة.','The message contains a blocked word.'],rate_limited:['انتظر قليلًا قبل المحاولة مرة أخرى.','Wait a moment before trying again.'],already_member:['المستخدم عضو بالفعل.','This person is already a member.'],blocked:['لا يمكن التعامل مع هذا الحساب.','You cannot interact with this account.'],owner:['لا يمكن حظر المالك.','The owner cannot be banned.'],sticker_full:['مكتبة الملصقات وصلت الحد الأقصى (٣٠٠). احذف ملصقًا وأضف غيره.','Your sticker library is full (300). Delete one and add another.'],pack_full:['وصلت الحد الأقصى لعدد الحزم.','You reached the pack limit.']};
function error(e){var txt=err[e]||err.offline;return T(txt[0],txt[1]);}
function hubTop(){return '<header class="hub-top"><h1>'+T('الختمة','Khatma')+'</h1><button type="button" class="hub-me" data-co="'+E('profile:'+my.id)+'" aria-label="'+E(T('ملفي الشخصي','My profile'))+'">'+av(my)+'</button></header>';}
function hubRow(act,icon,label){return '<button type="button" class="hub-link" data-co="'+act+'">'+ico(icon)+'<span>'+label+'</span><i aria-hidden="true"></i></button>';}
function home(){if(!userId&&!window.__rmAuthSignedIn())return head(T('الختمة','Khatma'),'', 'coBook')+empty(T('سجّل الدخول للانضمام إلى ختمة والتحدث مع أعضائها','Sign in to join a khatma group and chat with its members'),btn(T('تسجيل الدخول','Sign in'),'login','co-primary'));
 if(!my&&!meLoaded&&!failure)return head(T('محادثة الختمة','Khatma chat'),'', 'coChat')+empty(T('جاري تحميل حسابك…','Loading your profile…'));
 if(!my)return head(T('محادثة الختمة','Khatma chat'),'', 'coChat')+empty(T('أكمل ملفك الشخصي لتظهر باسمك وصورتك للأعضاء.','Set up your profile so group members can see your name and photo.'),btn(T('إعداد الملف الشخصي','Set up profile'),'setup','co-primary'));
 var gs=(d.groups||[]).map(function(g){return '<button type="button" class="co-chatrow" data-co="'+E((g.kind==='dm'?'openchat:':'khatmaFrom:')+g.id)+'">'+av(g)+'<span class="co-flex"><b class="co-trunc co-title">'+E(g.name)+'</b><span class="co-meta co-trunc">'+(g.last_text?preview(g):T('لا توجد رسائل بعد','No messages yet'))+'</span></span><span class="co-when">'+when(g.last_at)+(g.unread?'<b class="co-unread">'+n(g.unread)+'</b>':'')+'</span></button>';}).join('');
 var iv=(d.invites||[]).map(function(g){var ow=g.owner||{id:g.owner_id||('i:'+g.id),name:g.owner_name||'',username:g.owner_username||'',photo:g.owner_photo||''};return '<div class="card">'+person(ow)+'<p>'+T('دعاك إلى ختمة ','Invited you to the khatma ')+'«'+E(g.name)+'»</p>'+small(T('لن ترى الرسائل ولا أجزاء الختمة حتى تقبل.','You will not see its messages or parts until you accept.'))+'<div class="co-actions">'+btn(T('اقبل الدعوة','Accept'),'join:'+g.id,'co-primary')+btn(T('رفض','Decline'),'decline:'+g.id)+'</div></div>';}).join('');
 return '<div class="co-hub">'+hubTop()+storiesRow()+'<section class="hub-hero"><h2>'+T('نُكمل الختمة معًا','Finish the Quran together')+'</h2><p>'+T('حدّد العدد، ولكل عضو أجزاؤه.','Choose the size; every member gets their parts.')+'</p>'+btn('<span aria-hidden="true">+</span> '+T('ختمة جديدة','New khatma'),'create','hub-cta')+'</section>'+(iv?'<h2 class="co-section">'+T('الدعوات','Invitations')+'</h2>'+iv:'')+'<h2 class="co-section">'+T('ختماتك','Your khatmas')+'</h2>'+(gs||empty(T('لا توجد مجموعات بعد','No groups yet.')))+(d.create?'<div class="card">'+field('co-gn',T('اسم الختمة','Khatma name'),'','',48)+'<div class="co-fld"><label for="co-gm">'+T('عدد المشاركين','Participants')+'</label><input class="co-in" id="co-gm" type="number" inputmode="numeric" min="2" max="30" value="'+(d.size||5)+'"></div><div class="co-fld"><label>'+T('نوع الختمة','Khatma type')+'</label><div class="co-seg co-kinds">'+[['family','العائلة','Family'],['friends','الأصدقاء','Friends'],['public','مفتوحة','Open'],['dedication','إهداء','Dedication']].map(function(x){return '<button type="button" data-co="'+E('kind:'+x[0])+'" aria-pressed="'+((d.kind||'friends')===x[0])+'" class="'+((d.kind||'friends')===x[0]?'on':'')+'">'+T(x[1],x[2])+'</button>';}).join('')+'</div></div>'+((d.kind||'friends')==='dedication'?field('co-dedn',T('إهداء لـ','Dedicated to'),'','',60)+'<div class="co-fld"><label for="co-duan">'+T('دعاء الختمة','Khatma dua')+'</label><textarea class="co-text" id="co-duan" maxlength="300"></textarea></div>':'')+action(T('إنشاء الختمة','Create khatma'),'make')+'</div>':'')+'<div class="hub-links">'+hubRow('ach','<path d="M12 3l2.7 5.6 6.1.8-4.500 4.2 1.100 6L12 16.700 6.600 19.600l1.100-6-4.500-4.200 6.1-.8z"/>',T('إنجازاتي','My achievements'))+'</div></div>';}
var unState={value:null,valid:false,taken:false,checking:false};
function unMsg(){
 var st=unState,v=st.value||'';
 if(!v)return '';
 if(!/^[A-Za-z0-9_.]{5,24}$/.test(v))return T('اسم المستخدم من 5 إلى 24 حرفًا إنجليزيًا أو رقمًا، ويُسمح بالنقطة والشرطة السفلية فقط.','Username must be 5–24 letters, numbers, dots or underscores.');
 if(st.checking)return T('جارٍ التحقق من اسم المستخدم…','Checking the username…');
 if(st.taken)return T('اسم المستخدم هذا محجوز، اختر غيره.','That username is taken.');
 return T('اسم المستخدم متاح.','That username is available.');
}
function unPaint(){
 var h=node('co-unhint'),b=node('co-save'),v=unState.value||'';
 var ok=/^[A-Za-z0-9_.]{5,24}$/.test(v)&&!unState.taken&&!unState.checking;
 if(h){h.textContent=unMsg();h.style.color=ok?'var(--gr)':(/^[A-Za-z0-9_.]{5,24}$/.test(v)?'#c45f58':'var(--mu)');}
 if(b)b.disabled=!ok;
}
var unTimer=null;
function unInput(v){
 unState.value=v;d.formUser=v;
 if(unTimer){clearTimeout(unTimer);unTimer=null;}
 if(!/^[A-Za-z0-9_.]{5,24}$/.test(v)){unState.checking=false;unState.taken=false;unPaint();return;}
 if(my&&my.username&&v.toLowerCase()===(my.username||'').toLowerCase()){unState.checking=false;unState.taken=false;unState.valid=true;unPaint();return;}
 unState.checking=true;unState.taken=false;unPaint();
 unTimer=setTimeout(function(){
  unTimer=null;var q=v;
  req('nameCheck',{username:q}).then(function(r){
   if(unState.value!==q)return;
   var c=(r&&r.check)||{valid:false,taken:false};
   unState.checking=false;unState.taken=!!c.taken;unState.valid=!!c.valid&&!c.taken;unPaint();
  },function(){
   if(unState.value!==q)return;
   unState.checking=false;unState.taken=false;unPaint();
  });
 },450);
}
function loadPhotos(){
 return req('photos',{}).then(function(r){if(r&&r.me)my=r.me;if(r&&r.photos){d.photos=r.photos;draw();}},function(){});
}
var TG_PERSON='<svg viewBox="0 0 24 24"><path d="M12 12a5 5 0 1 0 0-10 5 5 0 0 0 0 10Zm0 2c-4.4 0-8 2.2-8 5v1h16v-1c0-2.8-3.6-5-8-5Z"/></svg>';
var TG_BELL='<svg viewBox="0 0 24 24"><path d="M12 22a2.5 2.5 0 0 0 2.5-2.5h-5A2.5 2.5 0 0 0 12 22Zm7-6v-5a7 7 0 1 0-14 0v5l-2 2v1h18v-1l-2-2Z"/></svg>';
var TG_CHAT='<svg viewBox="0 0 24 24"><path d="M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H8l-4 4V5a2 2 0 0 1 2-2Z"/></svg>';
var TG_CHEV='<svg class="co-tgchev" viewBox="0 0 24 24"><path d="M9 5l7 7-7 7"/></svg>';
var IG={arch:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="4" width="18" height="5" rx="1.5"/><path d="M5 9v9a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V9M10 13h4"/></svg>',at:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M16 8v5.5a2.5 2.5 0 0 0 5 0V12a9 9 0 1 0-4 7.5"/></svg>',bell:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M18 9a6 6 0 0 0-12 0c0 6-2.5 7.5-2.5 7.5h17S18 15 18 9M10 20a2.2 2.2 0 0 0 4 0"/></svg>',group:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="8" r="3.3"/><path d="M6 19.500c0-3.500 2.700-5.500 6-5.500s6 2 6 5.500M4.500 7.500a2.500 2.500 0 0 0 0 5M19.500 7.500a2.500 2.500 0 0 1 0 5"/></svg>',globe:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c3 3 3 15 0 18-3-3-3-15 0-18"/></svg>',pick:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="9" cy="8" r="3.500"/><path d="M3 20c0-4 2.500-6 6-6s6 2 6 6M15 10.500l2 2 4-4.500"/></svg>',shot:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 8V6a2 2 0 0 1 2-2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1-2 2h-2M8 20H6a2 2 0 0 1-2-2v-2"/><circle cx="12" cy="12" r="3.500"/></svg>',pin:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 3h6l-1 6 3.500 3.500v1.500h-11v-1.500L10 9ZM12 14v7"/></svg>',eye:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2.500 12S6 5.500 12 5.500 21.500 12 21.500 12 18 18.500 12 18.500 2.500 12 2.500 12Z"/><circle cx="12" cy="12" r="3"/></svg>',ban:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M5.700 5.700l12.600 12.600"/></svg>'};
function tgRow(icon,color,label,note,control,act){
 var body='<span class="co-tgico" style="background:'+color+'">'+icon+'</span><div class="co-tgtxt"><div class="co-tglab">'+label+'</div>'+(note?'<div class="co-tgsub">'+note+'</div>':'')+'</div>';
 var tail=control||TG_CHEV;
 return act?'<div class="co-tgrow"><button type="button" class="co-tgbtn" data-co="'+E(act)+'" aria-label="'+E(label)+'">'+body+tail+'</button></div>':'<div class="co-tgrow">'+body+tail+'</div>';
}
function tgSwitch(on,act,label){return '<button type="button" class="co-switch'+(on?' on':'')+'" role="switch" aria-checked="'+on+'" aria-label="'+E(label)+'" data-co="'+E(act)+'"><i></i></button>';}
function hl(t){return E(t).replace(/@([A-Za-z0-9_.]{5,24})/g,function(_,u){var id='';try{var ms=(window.__coMembers&&window.__coMembers())||[];for(var i=0;i<ms.length;i++){if(String(ms[i].username||'').toLowerCase()===String(u).toLowerCase()){id=String(ms[i].id||'');break;}}}catch(e){}return '<b class="co-mention"'+(id?' data-muser="'+id+'"':'')+'>@'+u+'</b>';});}
function settingsBody(){
 var st=d.settings;
 if(!st)return small(T('جاري التحميل…','Loading…'));
 var h='<h2 class="co-section">'+T('القصص','Stories')+'</h2><div class="co-tggroup">'+tgRow(IG.arch,'#6a5a94',T('أرشيف قصصي','My story archive'),T('ثبّت قصصك أو أرشفها أو احذفها','Pin, archive or delete your stories'),'','myarch')+'</div>'
  +'<h2 class="co-section">'+T('الخصوصية','Privacy')+'</h2><div class="co-tggroup">'
  +tgRow(IG.at,'#2f7a58',T('الظهور باسم المستخدم','Findable by username'),T('عند إيقافه لن يتمكن أحد من العثور عليك باسم المستخدم.','When off, nobody finds you by username.'),tgSwitch(st.findable,'setFindable:'+(st.findable?0:1),T('الظهور باسم المستخدم','Findable by username')))
  +(st.lastSeen===undefined?'':tgRow(IG.eye,'#436c94',T('إظهار آخر ظهور','Show last seen'),'',tgSwitch(st.lastSeen,'setSeen:'+(st.lastSeen?0:1),T('إظهار آخر ظهور','Show last seen'))))
  +'</div>'
  +(d.blockedList?'<h2 class="co-section">'+T('المحظورون','Blocked')+'</h2><div class="co-tggroup">'+(d.blockedList.length?d.blockedList.map(function(x){return tgRow(IG.ban,'#a8483f',E(x.name)+vf(x),'@'+E(x.username),btn(T('إلغاء الحظر','Unblock'),'unblock:'+x.id,'co-mini-btn'));}).join(''):tgRow(IG.ban,'#a8483f',T('لا توجد حسابات محظورة','No blocked accounts'),'','<span></span>'))+'</div>':'')
  +'<h2 class="co-section">'+T('الإشعارات','Notifications')+'</h2><div class="co-tggroup">'
  +tgRow(IG.bell,'#986d37',T('إشعارات المجموعات','Group notifications'),T('هذا هو الافتراضي للمجموعات الجديدة.','This is the default for new groups.'),tgSwitch(st.notify,'setNotify:'+(st.notify?0:1),T('إشعارات المجموعات','Group notifications')))
  +'</div>';
 if(st.groups&&st.groups.length){
  h+='<h2 class="co-section">'+T('إشعارات كل مجموعة','Notifications per group')+'</h2><div class="co-tggroup">'
   +st.groups.map(function(g){return tgRow(IG.group,'#436c94',E(g.name),'',tgSwitch(g.on,'setGNotify:'+g.id+':'+(g.on?0:1),g.name));}).join('')
   +'</div>';
 }
 return h;
}
function settingsCard(){
 var h=settingsBody(),parts=h.split(/(?=<h2 class="co-section">)/);if(parts.length<2)return h;
 return '<div class="co-secs">'+parts.filter(Boolean).map(function(p,i){var m=p.match(/^<h2 class="co-section">([\s\S]*?)<\/h2>([\s\S]*)$/);if(!m)return p;var k='s'+i,on=d.sec===k;return '<button type="button" class="co-opt" data-co="sec:'+k+'" aria-expanded="'+on+'"><span>'+m[1]+'</span><span>'+(on?'▴':'▾')+'</span></button>'+(on?m[2]:'');}).join('')+'</div>';
}
function pfRow(id,label,v,ph,max,ltr){return '<div class="pf-row"><label for="'+id+'">'+label+'</label><div class="pf-in"'+(ltr?' dir="ltr"':'')+'>'+(ltr?'<b aria-hidden="true">@</b>':'')+'<input id="'+id+'" value="'+E(v||'')+'" placeholder="'+E(ph)+'" maxlength="'+max+'" autocomplete="off"'+(ltr?' autocapitalize="none" spellcheck="false"':'')+'></div></div>';}
function setup(){var x=my||{},nm=d.formName==null?(x.name||window.__rmAuthUserName()):d.formName,un=d.formUser==null?x.username:d.formUser;
 return '<div class="pf">'+bannerBlock()+'<div class="co-avwrap">'+av({name:x.name||window.__rmAuthUserName(),photo:editPhoto||x.photo},'co-xl')+'<button type="button" class="co-cam co-avcam" data-co="plusprofile" aria-label="'+E(T('إضافة صورة أو ستوري','Add a photo or story'))+'">'+PLI+'</button></div>'+pPick('co-avatar')
 +'<div class="pf-group">'+pfRow('co-name',T('الاسم','Name'),nm,T('اسمك','Your name'),48)+pfRow('co-un',T('اسم المستخدم','Username'),un,'example.name',24,true)+'</div>'+bioBlock()
 +'<p class="co-meta" id="co-unhint" role="status" aria-live="polite"></p><p class="pf-note">'+T('من 5 إلى 24 حرفًا إنجليزيًا أو رقمًا، ويُسمح بالنقطة والشرطة السفلية.','5–24 letters or numbers. Dots and underscores are allowed.')+'</p>'
 +btn(d.saved?T('تم الحفظ','Saved'):T('حفظ الملف الشخصي','Save profile'),'saveProfile','co-primary pf-save','id="co-save"')
 +'<p class="pf-note">'+T('اسم المستخدم والاسم والصورة ظاهرة لمن يجدك باسم المستخدم. رسائل المحادثة لأعضاء المجموعة، ويمكن للإدارة الاطلاع على الرسائل المبلَّغ عنها.','Members who find your exact username can see your name and photo. Group messages are for group members; moderators may see reported messages.')+'</p>'
 +settingsCard()
 +'<h2 class="pf-title">'+T('إخفاء صورتي عن','Hide my photo from')+'</h2><div class="pf-group">'+pfRow('co-hide',T('اسم مستخدم الشخص','Their username'),'','example.name',24,true)+'<button type="button" class="pf-action" data-co="addHide">'+T('أخفِ صورتي عنه','Hide from this person')+'</button></div>'
 +((d.hidden&&d.hidden.length)?'<div class="co-actions">'+d.hidden.map(function(u){return btn('@'+E(u)+' ✕','delHide:'+u);}).join('')+'</div>':'')
 +'<p class="pf-note">'+T('تختفي صورتك عند هذا الشخص في المحادثة وقوائم المشاركين والملف الشخصي.','Your photo disappears for that person in chat, member lists and profiles.')+'</p></div>';}
function seenText(ts){if(!ts)return '';var now=Date.now(),s=new Date(ts),en=T(false,true),loc=en?'en':'ar-EG',hm=s.toLocaleTimeString(loc,{hour:'numeric',minute:'2-digit'});
 if(now-ts<120000)return T('متصل الآن','Online now');
 var today=new Date(),y=new Date(now-86400000);
 if(s.toDateString()===today.toDateString())return T('آخر ظهور ','Last seen ')+hm;
 if(s.toDateString()===y.toDateString())return T('آخر ظهور امس ','Last seen yesterday ')+hm;
 return T('آخر ظهور ','Last seen ')+s.toLocaleDateString(loc,{day:'numeric',month:'short'});}
function seenLine(x){
 if(!x||!x.seen)return '';
 var now=Date.now(),s=new Date(x.seen),hm=s.toLocaleTimeString(T(false,true)?'en':'ar-EG',{hour:'numeric',minute:'2-digit'});
 if(now-x.seen<120000)return '<div class="co-seen on"><i></i><span>'+T('متصل','Online')+'</span></div>';
 var today=new Date(),y=new Date(now-86400000);
 if(s.toDateString()===today.toDateString())return '<div class="co-seen"><span>'+T('آخر ظهور اليوم ','Last seen today ')+hm+'</span></div>';
 if(s.toDateString()===y.toDateString())return '<div class="co-seen"><span>'+T('آخر ظهور أمس ','Last seen yesterday ')+hm+'</span></div>';
 return '<div class="co-seen"><span>'+T('آخر ظهور ','Last seen ')+String(s.getDate()).padStart(2,'0')+'/'+String(s.getMonth()+1).padStart(2,'0')+'</span></div>';
}
function hexA(h,a){h=String(h||'').replace('#','');if(h.length!==6)return 'transparent';var r=parseInt(h.slice(0,2),16),g2=parseInt(h.slice(2,4),16),b2=parseInt(h.slice(4,6),16);return 'rgba('+r+','+g2+','+b2+','+a+')';}
var PCOL=['#0f5b42','#1f6b4d','#2f8f6a','#4f9d7a','#7aa87a','#c9a227','#e0b74a','#b98a3c','#8a5a44','#a4705a','#3c5a6e','#5b6b8c','#6b4a7a','#8d5a6b'];
var pcolOpen=false;
function pcolSheet(){
 return '<div class="co-sheetwrap" data-co="closesheet"><div class="co-sheet inv"><h3>'+T('لون البروفايل','Profile colour')+'</h3>'
 +'<div class="co-swatches">'+PCOL.map(function(c){return '<button type="button" class="co-sw'+(d.profile&&d.profile.color===c?' on':'')+'" data-co="setcol:'+c+'" style="background:linear-gradient(145deg,'+c+',#0b2b22)" aria-label="'+c+'"></button>';}).join('')+'</div>'
 +(d.profile&&d.profile.color?'<button type="button" class="co-b co-full" data-co="setcol:">'+T('بدون لون','No colour')+'</button>':'')+'</div></div>';
}
function profile(){var x=d.profile;if(!x)return head(T('الملف الشخصي','Profile'),'','');if(my&&x.id===my.id)queueMicrotask(publishLevel);queueMicrotask(fxBoot);queueMicrotask(giftAnimBoot);var bn=x.banner?photo(x.banner):'',self=!!(my&&x.id===my.id);
 var menu=self?'':'<div class="co-morewrap"><button type="button" class="co-b co-icon co-morebtn" data-co="pmenu" aria-label="'+E(T('خيارات الملف','Profile options'))+'" aria-expanded="'+(pmenu?'true':'false')+'">'+DV+'</button>'+(pmenu?'<div class="co-pmenu" role="menu">'+btn(T('حظر الحساب','Block account'),'block:'+x.id,'co-danger')+btn(x.photo_hidden?T('إظهار الصورة','Show photo'):T('إخفاء الصورة','Hide photo'),'togghide:'+x.username)+btn(T('نسخ اسم المستخدم','Copy username'),'copyuser:'+x.username)+'</div>':'')+'</div>';
 /* المستوى لا يظهر على حسابات المجتمع */
 return '<div class="co-prof"'+(x.color?' style="--pc:'+E(x.color)+'"':'')+'>'+(x.color?'<div class="co-tint"></div>':'')+'<div class="co-procard"><div class="co-cover">'+(bn?'<div class="co-banner" style="--bn:url('+bn+')"></div>':'<div class="co-banner co-banner-empty"></div>')+menu+'</div>'
  +'<div class="co-avwrap'+(fxParts(x)?' co-fxon':'')+'">'+(fxParts(x)?'<canvas class="co-fxcv" data-kind="'+E(fxParts(x))+'" aria-hidden="true"></canvas>':'')+((function(){var it=((d.pstories&&d.pstories.items)||[]).filter(function(i){return !i.archived;});return it.length?'<button type="button" class="co-avbtn" data-co="pstory" aria-label="'+E(T('القصة','Story'))+'">'+av(x,'co-xl')+'</button>':av(x,'co-xl');})())+'</div>'+(x.photoFull?'<button type="button" class="co-pfbig" data-co="pfbig">'+T('الصورة كاملة','Full photo')+'</button>':'')+'<div class="co-id"><h2>'+E(x.name)+vf(x)+'</h2>'+tag(x.username)+(self?'':seenLine(x))+(x.bio?'<p class="co-bio">'+E(x.bio)+'</p>':'')+'</div>'
  +(x.owner&&!self?'<div class="co-actions co-dmwrap"><button type="button" class="co-dmbtn" data-co="dm" aria-label="'+E(T('مراسلة','Message'))+'">'+MSGICO+'<span>'+T('مراسلة','Message')+'</span></button></div>':'')
  +(self?'<div class="co-actions">'+btn(T('تعديل الملف الشخصي','Edit profile'),'setup','co-primary')+btn(T('الأرشيف','Archive'),'storyarchive')+'</div>':'')+'</div>'
  +(fxOpen?fxPanel():'')+(PFV?'<div class="co-pfv" data-co="pfvclose"><img class="co-pfvph" alt="" aria-hidden="true" src="'+E(x.photo||'')+'"><img class="co-pfvfull" alt="" src="'+E(PFV)+'" onload="this.classList.add(&quot;on&quot;)"></div>':'')+storyTiles()+(self?'<div class="co-actions co-profend">'+btn(T('حذف ملف المحادثة','Delete chat profile'),'erase','co-danger')+'</div>':'')+'</div>';}
function group(){var g=d.group;if(!g)return head(T('الختمة','Khatma'),'', 'coChat');
 var role=function(r){return r==='owner'?T('المالك','Owner'):r==='admin'?T('مشرف','Admin'):T('عضو','Member');};
 var muted=function(m){return !!(m.muted_until&&m.muted_until>Date.now());};
 var canMod=function(m){return m.id!==(my&&my.id)&&m.role!=='owner'&&!m.app&&(g.role==='owner'||(g.role==='admin'&&m.role==='member'));};
 var ms=(g.members||[]).map(function(m){var a='<span class="co-pill">'+role(m.role)+'</span>'+(muted(m)?'<span class="co-pill co-warn">'+T('مكتوم','Muted')+'</span>':'');if(canMod(m))a+=btn(DH,'mod:'+m.id,'','aria-label="'+T('إدارة العضو','Manage member')+'"');return person(m,a);}).join('');
 var log=(g.log||[]), logLabel=function(x){var act=x.action==='mute'?T('كتم','muted'):x.action==='unmute'?T('إلغاء الكتم','unmuted'):x.action==='ban'?T('حظر','banned'):x.action==='promote'?T('تعيين مشرف','made admin'):T('إزالة صلاحية الإشراف من','removed admin from');return E(x.actor)+' '+act+' '+E(x.target);};
 var logHtml=(g.role==='owner'||g.role==='admin')?'<h2 class="co-section">'+T('سجل الإدارة','Moderation log')+'</h2><div class="card">'+(log.length?log.map(function(x){return '<div class="co-row co-item co-between"><b class="co-trunc">'+logLabel(x)+'</b>'+small(when(x.at))+'</div>';}).join(''):small(T('لا توجد إجراءات بعد.','No moderation actions yet.')))+'</div>':'';
 var need=Math.max(0,(g.max_members||5)-g.member_count);
 var boss=g.role==='owner'||g.role==='admin',max=g.max_members||5;
 var tile=function(act,path,label){return '<button type="button" class="gp-tile" data-co="'+act+'"><i>'+ico(path)+'</i><span>'+label+'</span></button>';};
 return '<div class="gp">'+storiesRow()+'<header class="gp-head">'+(g.role==='owner'?'<button type="button" class="gp-photo" data-co="gpsheet" aria-label="'+E(T('غيّر صورة المجموعة','Change group photo'))+'">'+av(g,'co-xl')+'<i>'+PLI+'</i></button>':av(g,'co-xl'))+'<h1>'+E(g.name)+'</h1><p>'+'<bdi dir="ltr">'+c(g.member_count)+' / '+c(max)+'</bdi>'+' '+T('مشاركين','participants')+'</p><div class="gp-bar"><i style="width:'+Math.min(100,Math.round(g.member_count*100/max))+'%"></i></div><small>'+(need?T('متبقي ','Still needed: ')+c(need)+T(' لبدء توزيع الأجزاء',''):T('الختمة بدأت','The khatma has started'))+'</small></header>'
 +'<div class="gp-tiles">'+tile('khatma','<path d="M12 6C9.8 4.4 6.8 4 3.5 4.8v8.6c3.3-.7 6.2-.3 8.5 1.3 2.3-1.6 5.2-2 8.5-1.3V4.8C17.2 4 14.2 4.4 12 6Z"/><path d="M12 6v8.6"/><path d="M7 16.2l10 4.8M17 16.2L7 21"/>',T('الختمة','Khatma'))+tile('chat','<path d="M4 5h16v11H9l-5 4z"/>',T('المحادثة','Chat'))+(boss&&need?tile('invopen','<circle cx="9" cy="8" r="3.5"/><path d="M3 20c0-4 2.700-6 6-6s6 2 6 6M18 8v6M15 11h6"/>',T('دعوة','Invite')):'')+(g.role==='owner'?tile('groupEdit','<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>',T('الإعدادات','Settings')):'')+'</div>'
 +(menu==='groupEdit'?'<div class="card co-settings">'+field('co-rename',T('اسم المجموعة','Group name'),g.name,'',48)+btn(T('احفظ الاسم','Save name'),'saveGroupName')+field('co-ded',T('إهداء الختمة لـ','Khatma dedicated to'),g.dedication_name||'','',60)+'<div class="co-fld"><label for="co-dua">'+T('دعاء الختمة','Khatma dua')+'</label><textarea class="co-text" id="co-dua" maxlength="300">'+E(g.dedication_dua||'')+'</textarea></div>'+btn(T('احفظ الإهداء والدعاء','Save dedication and dua'),'saveDedication')+'<div class="co-actions">'+btn(T('غيّر صورة المجموعة','Change group photo'),'pickGroup')+btn(T('غيّر خلفية المحادثة','Change chat background'),'pickWall')+(g.wall?btn(T('امسح الخلفية','Remove background'),'clearWall'):'')+'</div>'+pPick('co-gphoto')+pPick('co-wall')+'</div>':'')+'<h2 class="gp-title">'+T('المشاركون','Participants')+'</h2><div class="gp-list">'+ms+'</div>'+logHtml+'<button type="button" class="gp-leave" data-co="leave">'+T('مغادرة المجموعة','Leave group')+'</button></div>';}
function kindLabel(k){return k==='family'?T('ختمة العائلة','Family khatma'):k==='public'?T('ختمة مفتوحة','Open khatma'):k==='dedication'?T('ختمة إهداء','Dedication khatma'):T('ختمة الأصدقاء','Friends khatma');}
function tabbar(){
 var items=[['home','الرئيسية','Home','coBook'],['parts','الأجزاء','Parts','coList'],['chat','المحادثة','Chat','coChat'],['people','المشاركون','Members','coPerson'],['duas','الأدعية','Duas','dua']];
 return '<nav class="co-tabs" aria-label="'+T('أقسام الختمة','Khatma sections')+'">'+items.map(function(x){var on=x[0]===gtab;return '<button type="button" class="co-tab'+(on?' on':'')+'" data-co="'+(x[0]==='chat'?'chat':'ktab:'+x[0])+'"'+(on?' aria-current="page"':'')+'>'+A.ic(x[3])+'<span>'+T(x[1],x[2])+'</span></button>';}).join('')+'</nav>';
}
function inviteSheet(){
 var g=d.group;if(!g)return '';var owner=g.role==='owner';
 var _td=Math.floor(Date.now()/86400000);
 if(d.link&&d.linkDay!==_td){d.link=null;d.linkDay=0;d.linkFetch=0;}
 if(owner&&!d.link&&!d.linkFetch){d.linkFetch=1;setTimeout(function(){run('link',{group:groupId},function(r){d.link=r.link;d.linkDay=_td;draw();});},0);}
 return '<div class="co-sheetwrap" data-co="closesheet"><div class="co-sheet inv"><h3>'+T('دعوة مشاركين','Invite people')+'</h3>'
 +(owner?'<div class="inv-pill" dir="ltr"><b aria-hidden="true">@</b><input id="co-search" value="'+E(d.query||'')+'" placeholder="username" maxlength="25" autocomplete="off" autocapitalize="none" spellcheck="false" aria-label="'+E(T('اسم مستخدم الشخص','Their username'))+'"><button type="button" data-co="usersearch">'+T('بحث','Search')+'</button></div><div id="co-sug"></div>'
 +(searchResult?invPerson(searchResult)+'<div class="inv-acts">'+btn(T('ادعُه مع الشات القديم','Invite + old chat'),'invite:'+searchResult.id,'co-primary')+btn(T('من غير القديم','Without old chat'),'invitenh:'+searchResult.id)+'</div>':d.searched?'<p class="co-meta">'+T('لا يوجد مستخدم بهذا الاسم.','No matching username.')+'</p>':''):'')
 +(failure?'<p class="co-meta" role="status">'+E(error(failure))+'</p>':'')
 +(d.link?'<p class="co-meta inv-link" dir="ltr">'+E(d.link)+'</p>'+btn(T('انسخ رابط الدعوة','Copy invite link'),'copylink'):btn(T('أنشئ رابط دعوة','Create invite link'),'link'))+'</div></div>';
}
var fwdMsg=null,calling=false;
function fwdSheet(){var gs=((d.groups&&d.groups.length?d.groups:(cache.groups||[]))||[]).filter(function(g){return g.id!==groupId;});
return '<div class="co-sheetwrap" data-co="closesheet"><div class="co-sheet inv"><h3>'+T('تحويل إلى','Forward to')+'</h3>'
+(gs.length?gs.map(function(g){return '<button type="button" class="co-chatrow" data-co="fwdsend:'+g.id+'">'+av(g)+'<span class="co-flex"><b class="co-trunc co-title">'+E(g.name)+'</b></span></button>';}).join(''):'<p class="co-meta">'+T('مفيش جروبات تانية','No other groups yet')+'</p>')+'</div></div>';}
function khWait(g){
 var max=g.max_members||5,cnt=g.member_count||1,need=Math.max(0,max-cnt),ms=g.members||[],can=g.role==='owner'||g.role==='admin';
 var slots='';for(var i=0;i<Math.min(max,6);i++){var m=ms[i];slots+=m?av(m):(i<cnt?'<span class="co-av">✓</span>':'<span class="kw-slot" aria-hidden="true">+</span>');}
 if(max>6)slots+='<span class="kw-slot">'+c(max-6)+'+</span>';
 return '<div class="kw"><header class="kw-top">'+btn(A.ic('back'),'chatBack','co-icon','aria-label="'+T('رجوع','Back')+'"')+''+'<div><h1 class="co-trunc">'+E(g.name)+'</h1><p>'+E(kindLabel(g.kind))+'</p></div></header>'
 +'<section class="kw-card"><div class="kw-ring" style="--p:'+Math.round(cnt*100/max)+'"><div><b dir="ltr">'+c(cnt)+' / '+c(max)+'</b><span>'+T('مشاركين','joined')+'</span></div></div>'
 +'<h2>'+(need?T('في انتظار اكتمال المجموعة','Waiting for your group'):T('المجموعة اكتملت','The group is complete'))+'</h2><p>'+(need?T('يبدأ توزيع الأجزاء عند انضمام الباقين. العدد المتبقي: ','Parts are assigned when everyone joins. Still needed: ')+c(need):T('يجري تجهيز الأجزاء.','Preparing the parts.'))+'</p><div class="kw-avs">'+slots+'</div>'
 +(need&&can&&!d.link?btn(T('ادعُ المشاركين','Invite people'),'invopen','co-primary kw-cta'):'')
 +(need&&d.link?'<p class="kw-link" dir="ltr">'+E(d.link)+'</p>'+btn(T('انسخ رابط الدعوة','Copy invite link'),'copylink','co-primary kw-cta'):'')+'</section>'
 +'<div class="hub-links">'+hubRow('chat','<path d="M4 5h16v11H9l-5 4z"/>',T('محادثة المجموعة','Group chat'))+hubRow('group:'+E(g.id),'<circle cx="9" cy="8" r="3.5"/><path d="M3 20c0-4 2.700-6 6-6s6 2 6 6M17 8v6M14 11h6"/>',T('المجموعة والمشاركون','Group and members'))+'</div></div>';
}
function khatma(){
 var g=d.group,k=d.progress;
 if(!g&&!userId&&!window.__rmAuthSignedIn())return head(T('الختمة','Khatma'),'', 'coBook')+empty(T('سجّل الدخول للانضمام إلى ختمة والتحدث مع أعضائها','Sign in to join a khatma group and chat with its members'),btn(T('تسجيل الدخول','Sign in'),'login','co-primary'));
 if(!g)return head(T('الختمة','Khatma'),'', 'coBook');
 if(!k)return khWait(g);
 var pct=Math.round(k.completed*100/30), mine=(k.parts||[]), doneMine=mine.filter(function(x){return x.state==='done';}).length;
 var body='';
 var per=c(pct)+(T(false,true)?'%':'٪');
 var states=[['todo',T('لم يبدأ','Not started')],['reading',T('أقرأ الآن','Reading')],['done',T('اكتمل','Done')]];
 var card=function(p){return '<article class="kj'+(p.state==='done'?' done':'')+'"><div class="kj-top"><b class="kj-num">'+c(p.part)+'</b><div><h3>'+T('الجزء ','Part ')+c(p.part)+'</h3><span>'+(p.state==='help'?T('بانتظار مساعدة','Needs help'):p.state==='done'?T('أتممته، تقبّل الله','Completed'):p.state==='reading'?T('قيد القراءة','Reading'):T('لم تبدأ بعد','Not started yet'))+'</span></div><button type="button" class="kj-read" data-co="readjuz:'+p.part+'">'+T('اقرأ','Read')+'</button></div>'
  +'<div class="kj-seg" role="group" aria-label="'+E(T('حالة الجزء ','State of part ')+p.part)+'">'+states.map(function(st){return '<button type="button" data-co="part:'+p.part+':'+st[0]+'" aria-pressed="'+(p.state===st[0])+'">'+st[1]+'</button>';}).join('')+'</div>'
  +(p.state!=='done'&&p.state!=='help'?'<button type="button" class="kj-help" data-co="part:'+p.part+':help">'+T('لم أتمكن، أحتاج مساعدة','I need help with this part')+'</button>':'')+'</article>';};
 var myParts=mine.length?mine.map(card).join(''):empty(T('لا توجد أجزاء لك في هذه الختمة.','You have no parts in this khatma.'));
 var hs=(k.help||[]).filter(function(h){return !my||h.by!==my.id;});
 var helps=hs.length?'<h2 class="gp-title">'+T('أجزاء تحتاج مساعدة','Parts that need help')+'</h2><div class="gp-list">'+hs.map(function(h){return '<div class="kj-hrow"><b>'+T('الجزء ','Part ')+c(h.part)+'</b>'+btn(T('اقرأ','Read'),'readjuz:'+h.part)+btn(T('قرأته عنه','I read it'),'part:'+h.part+':done','co-primary')+'</div>';}).join('')+'</div>':'';
 var members=(k.members||[]).slice().sort(function(a,b){return b.completed-a.completed;});
 var row=function(x){var m=(g.members||[]).find(function(y){return y.id===x.id;})||x;return person(m,'<span class="co-pill">'+c(x.completed)+' '+T('جزء','parts')+'</span>');};
 var body='';
 if(gtab==='home'){
  body='<section class="kw-card"><div class="kw-ring" style="--p:'+pct+'" role="progressbar" aria-valuenow="'+pct+'" aria-valuemin="0" aria-valuemax="100"><div><b>'+per+'</b><span>'+'<bdi dir="ltr">'+c(k.completed)+' / '+c(30)+'</bdi>'+' '+T('جزء','parts')+'</span></div></div><h2>'+(k.completed>=30?T('اكتملت الختمة','Khatma complete'):T('التقدّم الكلي','Total progress'))+'</h2><p>'+T('أنجزت ','You finished ')+c(doneMine)+T(' من ',' of ')+c(mine.length)+T(' من أجزائك',' of your parts')+'</p>'+(k.completed>=30?btn(T('لوحة الإنجاز','Completion board'),'board','co-primary kw-cta'):'')+'</section>'
   +'<h2 class="gp-title">'+T('أجزاؤك','Your parts')+'</h2>'+myParts+helps
   +'<div class="hub-links">'+hubRow('chat','<path d="M4 5h16v11H9l-5 4z"/>',T('محادثة المجموعة','Group chat'))+hubRow('tad','<path d="M12 6c-2-1.5-5-2-8-1v13c3-1 6-.5 8 1 2-1.5 5-2 8-1V5c-3-1-6-.5-8 1zv13"/>',T('مجلس التدبر','Reflection'))+'</div>'
   +(members.length?'<h2 class="gp-title">'+T('أعلى المشاركين','Top participants')+'</h2><div class="gp-list">'+members.slice(0,3).map(row).join('')+'</div>':'');
  body+=wirdCard()+dailyCards();
 } else if(gtab==='parts'){
  body='<h2 class="gp-title">'+T('أجزاؤك','Your parts')+'</h2>'+myParts+helps+'<h2 class="gp-title">'+T('تقدّم المشاركين','Participants progress')+'</h2><div class="gp-list">'+members.map(row).join('')+'</div>';
 } else if(gtab==='people'){
  var role=function(r){return r==='owner'?T('المالك','Owner'):r==='admin'?T('مشرف','Admin'):T('عضو','Member');};
  body='<h2 class="co-section">'+T('المشاركون','Participants')+'</h2><div class="card">'+(g.members||[]).map(function(m){var pr=(k.members||[]).find(function(x){return x.id===m.id;})||{completed:0};return person(m,'<span class="co-pill">'+role(m.role)+' · '+c(pr.completed)+' '+T('جزء','parts')+'</span>');}).join('')+'</div>'+'<div class="co-actions">'+btn(T('مغادرة المجموعة','Leave group'),'leave','co-danger co-full')+'</div>';
 } else if(gtab==='duas'){
  var src=(A.communityKit&&A.communityKit.adhkar)?A.communityKit.adhkar():null,cats=(src&&src.categories||[]).slice(0,4);
  body='<h2 class="co-section">'+T('أذكار وأدعية من التطبيق','Dhikr and duas from the app')+'</h2>'+(cats.length?cats.map(function(c){var items=(src.items||[]).filter(function(x){return x.cat===c.id;}).slice(0,2);return '<div class="card"><b>'+E(c.name)+'</b>'+(c.note?'<p class="co-meta">'+E(c.note)+'</p>':'')+items.map(function(x){return '<p class="co-dua" dir="auto">'+E(x.text||'')+'</p>'+(x.src?'<p class="co-meta">'+E(x.src)+'</p>':'');}).join('')+'</div>';}).join(''):empty(T('تعذّر تحميل الأذكار.','Could not load the dhikr.')));
 }
 return '<header class="kw-top">'+btn(A.ic('back'),'chatBack','co-icon','aria-label="'+T('رجوع','Back')+'"')+''+'<div><h1 class="co-trunc">'+E(g.name)+'</h1><p>'+E(kindLabel(g.kind))+' · '+c(g.member_count)+' '+T('من','of')+' '+c(g.max_members||5)+'</p></div></header>'+tabbar()+'<div class="co-kbody">'+body+'</div>';
}
function searchPage(){
 var K=[['','الكل','All'],['text','نصوص','Text'],['photo','صور','Photos'],['video','فيديو','Video'],['voice','صوتيات','Voice'],['ayah','آيات','Verses']];
 var D=[[0,'كل الوقت','Any time'],[7,'٧ أيام','7 days'],[30,'٣٠ يومًا','30 days'],[365,'سنة','A year']];
 var res=(d.search&&d.search.messages)||[];
 var rows=res.map(function(m){var a=(d.search.authors||{})[m.author_id]||{name:T('عضو','Member')};
  var t=m.text?m.text:(m.media?(m.media.kind==='photo'?T('صورة','Photo'):m.media.kind==='video'?T('فيديو','Video'):T('رسالة صوتية','Voice message')):T('رسالة','Message'));
  return '<button type="button" class="co-chatrow co-item" data-co="'+E('jump:'+m.id)+'"><span class="co-flex"><b class="co-title co-trunc">'+E(a.name)+vf(a)+'</b><span class="co-meta co-trunc">'+E(t)+'</span></span><span class="co-when">'+when(m.at)+'</span></button>';}).join('');
 return '<header class="co-chathead">'+btn(A.ic('back'),'chatBack','co-icon','aria-label="'+T('رجوع','Back')+'"')+''+'<div class="co-flex"><b class="co-chatname co-title">'+T('بحث في المحادثة','Search the chat')+'</b></div></header>'
  +'<div class="card"><div class="co-fld"><label for="co-sq">'+T('كلمة في الرسالة','Words in the message')+'</label><input class="co-in" id="co-sq" maxlength="80" value="'+E(sq.q)+'" placeholder="'+T('اكتب كلمة…','Type a word…')+'"></div>'
  +'<div class="co-fld"><label for="co-sp">'+T('اسم مرسل بعينه (اختياري)','One sender (optional)')+'</label><input class="co-in" id="co-sp" dir="ltr" maxlength="24" value="'+E(sq.person)+'" placeholder="@username"></div>'
  +'<div class="co-fld"><label>'+T('نوع الرسالة','Message type')+'</label><div class="co-seg">'+K.map(function(x){return '<button type="button" data-co="'+E('skind:'+x[0])+'" aria-pressed="'+(sq.kind===x[0])+'" class="'+(sq.kind===x[0]?'on':'')+'">'+T(x[1],x[2])+'</button>';}).join('')+'</div></div>'
  +'<div class="co-fld"><label>'+T('المدة','Period')+'</label><div class="co-seg">'+D.map(function(x){return '<button type="button" data-co="'+E('sdays:'+x[0])+'" aria-pressed="'+(sq.days===x[0])+'" class="'+(sq.days===x[0]?'on':'')+'">'+T(x[1],x[2])+'</button>';}).join('')+'</div></div>'
  +btn(T('ابحث','Search'),'sgo','co-primary co-full')+'</div>'
  +(d.search?(rows?'<h2 class="co-section">'+T('النتائج','Results')+'</h2><div class="card">'+rows+'</div>':'<p class="co-notice">'+T('لا توجد رسائل مطابقة.','No matching messages.')+'</p>'):'');
}
function searchLoad(){
 if(sq.busy)return;sq.busy=true;d.search=null;draw();
 req('searchMsg',{group:groupId,q:sq.q||undefined,kind:sq.kind||undefined,days:sq.days||undefined,person:sq.person||undefined}).then(function(r){sq.busy=false;d.search=r||{messages:[],authors:{}};draw();},function(e){sq.busy=false;failure=e;draw();});
}
function markRead(){
 var h=d.history;if(!h||!h.messages||!h.messages.length||!groupId)return;
 var top=h.messages[h.messages.length-1];
 if(!top||!top.seq)return;
 if(markRead.last===top.seq)return;markRead.last=top.seq;
 req('read',{group:groupId,seq:top.seq}).catch(function(){});
}
function headSub(g){
 var num=function(v){return T(false,true)?String(v):Number(v).toLocaleString('ar-EG');},ms=g.members||[],n=g.member_count||ms.length,now=Date.now();
 if(g.kind==='dm'){
  var other=(g.members||[]).filter(function(m){return !my||m.id!==my.id;})[0]||{};
  if(String(g.dm||other.id||'')===APP_OWNER_ID)return T('الحساب الرسمي','Official account');
  var st=seenText(other.seen);
  return st||T('محادثة خاصة','Private chat');
 }
 var t=n===1?T('عضو واحد','1 member'):n===2?T('عضوان','2 members'):num(n)+T(n<=10?' أعضاء':' عضوًا',' members');
 if(!ms.some(function(m){return m.seen!==undefined;}))return t;
 var on=ms.filter(function(m){return (my&&m.id===my.id)||(m.seen&&now-m.seen<120000);}).length;
 return t+' · '+num(on)+T(' متصل',' online');
}
/* تحديث «متصل» والمحادثة مفتوحة: طلب خفيف كل ٦٥ ثانية */
setInterval(function(){if(tab()!=='coChat'||document.hidden||!groupId||working)return;var g=groupId,ep=epoch;
 req('group',{group:g}).then(function(r){if(ep!==epoch||g!==groupId||!r.group)return;d.group=r.group;var e=node('co-chatsub');if(e)e.textContent=headSub(r.group);},function(){});},65000);
/* الإرسال الظاهر في المحادثة + التحميل بالضغط */
var ups=[],upSeq=0,sendChain=Promise.resolve();
function textStart(text,reply){var u={id:'up'+(++upSeq),group:groupId,user:userId,kind:'text',cap:text,reply:reply,nonce:crypto.randomUUID(),t0:Date.now()};ups.push(u);upRun(u);upBottom();/* الفقاعة ظهرت خلاص: مفيش إعادة رسم كاملة بعد 330ms (كانت بتأخر الإحساس بالإرسال) */}
function upStart(kind,file,cap,prep,group){var u={id:'up'+(++upSeq),group:group||groupId,user:userId,kind:kind,url:URL.createObjectURL(file),cap:cap||'',prep:prep,nonce:crypto.randomUUID()};ups.push(u);upRun(u);upBottom();}
function upBottom(){
 /* الإرسال الفوري: بنضيف الرسالة المؤقتة كعنصر واحد في آخر القايمة بدل إعادة بناء الشات كله */
 var l=node('co-chatlog');
 if(l&&tab()==='coChat'){
  try{
   [].forEach.call(l.querySelectorAll('[data-up="1"]'),function(n){n.parentNode&&n.parentNode.removeChild(n);});
   var html=upHTML();
   if(html){
    var t=document.createElement('div');t.innerHTML=html;
    while(t.firstChild){var ch=t.firstChild;if(ch.nodeType===1){ch.setAttribute('data-up','1');l.appendChild(ch);}else{t.removeChild(ch);}}
   }
   l.scrollTop=l.scrollHeight;return;
  }catch(e){}
 }
 draw();var l2=node('co-chatlog');if(l2)l2.scrollTop=l2.scrollHeight;
}
function upDrop(u){var i=ups.indexOf(u);if(i>=0){ups.splice(i,1);if(u.url)URL.revokeObjectURL(u.url);}}
function upRun(u){u.err='';var ep=epoch,fail=function(e){if(ep!==epoch)return;u.err=e||'offline';draw();};
 var up=u.media||u.kind==='text'?Promise.resolve():u.prep().then(function(p){return req('mediaUp',{group:u.group,kind:u.kind,mime:p.mime,data:p.data}).then(function(r){u.media=Object.assign({path:r.path,kind:u.kind,mime:p.mime,bytes:r.bytes,hd:0},p.meta);});});
 var post=function(){return req('send',{group:u.group,text:u.cap,nonce:u.nonce,kind:'text',media:u.media,reply:u.reply?u.reply.id:undefined});};
 up.then(function(){if(u.kind!=='text')return post();var p=sendChain.then(post);sendChain=p.catch(function(){});return p;}).then(function(r){if(ep!==epoch)return;u.sentId=r.id;if(!r.id)upDrop(u);if(u.group===groupId){if(r.message&&d.history&&d.history.messages&&!d.history.messages.some(function(x){return x.id===r.message.id;}))d.history.messages.push(r.message);apply(r);upBottom();updateChat();}},fail);}
function upHTML(){ups.slice().forEach(function(u){if(u.sentId&&msgOf(u.sentId))upDrop(u);});
 return ups.filter(function(u){return u.group===groupId&&u.user===userId;}).map(function(u){
 if(u.kind==='text'){var mark=u.err?'<span class="co-tick fail" role="img" aria-label="'+E(T('فشل الإرسال','Failed'))+'"><svg viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M5 5l8 8M13 5l-8 8"></path></svg></span>':'<span class="co-tick wait" role="img" aria-label="'+E(T('جارٍ الإرسال','Sending'))+'"><svg viewBox="0 0 18 12" fill="none" stroke="currentColor" stroke-width="1.3" stroke-linecap="round"><circle cx="9" cy="6" r="4.800"/><path d="M9 3.500V6h2"/></svg></span>';return '<article class="co-msg mine co-pending" data-id="'+u.id+'" style="direction:ltr;flex-direction:row;flex-wrap:nowrap;align-items:flex-start;gap:6px;justify-content:flex-end"><div class="co-card">'+(u.reply?'<div class="co-upq"><b>'+(my&&u.reply.aid===my.id?T('أنت','You'):E(u.reply.name))+'</b><span>'+E(u.reply.text||'')+'</span></div>':'')+'<p dir="auto">'+E(u.cap)+'</p><span class="co-msgtime">'+new Date().toLocaleTimeString(T(false,true)?'en':'ar-EG',{hour:'numeric',minute:'2-digit'})+mark+'</span></div>'+(u.err?btn(T('أعد المحاولة','Retry'),'upretry:'+u.id):'')+'</article>';} var body=u.kind==='text'?'':u.kind==='video'?'<video muted playsinline preload="metadata" src="'+u.url+'#t=0.1"></video>':u.kind==='voice'?'<b>🎤 '+T('رسالة صوتية','Voice message')+'</b>':'<img alt="" loading="lazy" decoding="async" src="'+u.url+'">';
 return '<article class="co-up" data-mid="'+u.id+'"><div class="co-upbox">'+body+(u.cap?'<p dir="auto">'+E(u.cap)+'</p>':'')+(u.err?'<div class="co-uprow err"><span>'+E(error(u.err))+'</span>'+btn(T('أعد المحاولة','Retry'),'upretry:'+u.id)+btn(T('إلغاء','Cancel'),'upcancel:'+u.id)+'</div>':'<div class="co-uprow" role="status"><i class="co-spin"></i>'+T('جارٍ الإرسال…','Sending…')+'</div>')+'</div></article>';}).join('');}
function lsList(k){try{return JSON.parse(localStorage.getItem(k)||'[]');}catch(e){return [];}}
function noDl(kind){return lsList('co_nodl_'+groupId).indexOf(kind)>=0;}
function held(m){var k=m.media&&m.media.kind;return (k==='photo'||k==='video')&&!(my&&m.author_id===my.id)&&!(m.author&&my&&m.author.id===my.id)&&noDl(k)&&lsList('co_got').indexOf(String(m.id))<0;}
function holdHTML(m){return '<button type="button" class="co-hold" data-co="dl:'+m.id+'"><span>⬇</span><b>'+(m.media.kind==='photo'?T('اضغط لتحميل الصورة','Tap to load photo'):T('اضغط لتحميل الفيديو','Tap to load video'))+'</b><small dir="ltr">'+mb(m.media.bytes)+'</small></button>';}
function dlRows(){return '<div class="card co-dlrows">'+[['photo',T('تحميل الصور تلقائيًا','Auto-download photos')],['video',T('تحميل الفيديوهات تلقائيًا','Auto-download videos')]].map(function(x){return '<div class="co-opt"><span>'+x[1]+'</span>'+tgSwitch(!noDl(x[0]),'nodl:'+x[0],x[1])+'</div>';}).join('')+'</div>';}
var PLAY='<svg viewBox="0 0 24 24" fill="currentColor" stroke="currentColor" stroke-width="2.5" stroke-linejoin="round" aria-hidden="true"><path d="M8 5.5v13l11-6.5z"/></svg>',PAUSE='<svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M7 5h4v14H7zM13 5h4v14h-4z"/></svg>';
function delClose(){var x=document.querySelector('.co-delwrap');if(x)x.remove();}
function delSheet(id){delClose();var m=msgOf(id),g=d.group;if(!m)return;var own=!!(my&&(m.author_id===my.id||(m.author&&m.author.id===my.id))),all=own||!!(g&&(g.role==='owner'||g.role==='admin'));
 var b=function(a,l,c){return '<button type="button" class="'+c+'" data-co="'+a+'">'+l+'</button>';};
 document.body.insertAdjacentHTML('beforeend','<div class="co-delwrap" data-co="delx"><div class="co-delbox" role="dialog"><b>'+T('حذف الرسالة؟','Delete message?')+'</b>'+(all?b('delall:'+id,T('حذف للجميع','Delete for everyone'),'red'):'')+b('delme:'+id,T('حذف لدي','Delete for me'),'red')+b('delx',T('إلغاء','Cancel'),'')+'</div></div>');}
function delMe(id){try{localStorage.setItem('co_hidden',JSON.stringify(lsList('co_hidden').concat(String(id)).slice(-2000)));}catch(e){}draw();}
function delAll(id){var gid=groupId;req('delete',{group:gid,message:id}).then(function(){if(gid!==groupId)return;var m=msgOf(id);if(m){m.text=null;m.media=null;m.poll=null;m.reactions=[];}if(d.history&&d.history.pins)d.history.pins=d.history.pins.filter(function(p){return String(p.id)!==String(id);});draw();load('coChat');},function(e){A.toast(error(e));});}
function vdClose(){var x=document.querySelector('.co-vdfull');if(x)x.remove();}
function vdOpen(url){vdClose();vp.pause();var w=document.createElement('div');w.className='co-vdfull';w.dir='ltr';w.innerHTML='<video playsinline autoplay></video><button type="button" class="x" data-co="vdx" aria-label="'+T('إغلاق','Close')+'">'+XI+'</button><div class="bar"><button type="button" class="p" aria-label="'+T('تشغيل أو إيقاف','Play or pause')+'">'+PAUSE+'</button><span class="a">0:00</span><input type="range" min="0" max="1000" value="0" aria-label="'+T('موضع الفيديو','Seek')+'"><span class="z">0:00</span></div>';
 var v=w.querySelector('video'),r=w.querySelector('input'),p=w.querySelector('.p'),t=function(s){s=Math.floor(s||0);return Math.floor(s/60)+':'+('0'+s%60).slice(-2);};
 var flip=function(){if(v.paused)v.play();else v.pause();};v.onclick=p.onclick=flip;v.onplay=function(){p.innerHTML=PAUSE;};v.onpause=function(){p.innerHTML=PLAY;};
 v.ontimeupdate=v.onloadedmetadata=function(){var n=isFinite(v.duration)?v.duration:0;r.value=n?v.currentTime/n*1000:0;w.querySelector('.a').textContent=t(v.currentTime);w.querySelector('.z').textContent=t(n);};
 r.oninput=function(){if(isFinite(v.duration))v.currentTime=r.value/1000*v.duration;};v.src=url;document.body.appendChild(w);}
/* سلاسة: الرسالة التي لم تتغير لا يُعاد بناؤها، والفيديو لا يُحمَّل إلا حين يقترب من الشاشة */
var vdSee=window.IntersectionObserver?new IntersectionObserver(function(list){list.forEach(function(x){var nc=navigator.connection;if((nc&&(nc.saveData||nc.type==='cellular'))||(window.__rmSaver&&window.__rmSaver()))return;if(x.isIntersecting){x.target.preload='metadata';vdSee.unobserve(x.target);}});},{rootMargin:'200px'}):null;
function chatLight(root){[].forEach.call(root.querySelectorAll('article[data-id]'),function(a){if(a._k)return;a._k=a.outerHTML;[].forEach.call(a.querySelectorAll('img'),function(i){i.decoding='async';});var v=a.querySelector('.co-vd video');if(v){if(vdSee)vdSee.observe(v);else if(!(window.__rmSaver&&window.__rmSaver())&&(!navigator.connection||navigator.connection.type!=='cellular'))v.preload='metadata';}});}
/* ضغطة مطولة على الميكروفون: سجّل، ارفع إصبعك للإرسال، اسحب للإلغاء */
var hold=null,holdClick=false;
function holdEnd(send){var h=hold;if(!h)return;hold=null;clearTimeout(h.wait);clearInterval(h.tick);var bar=document.querySelector('.co-holdbar');if(bar)bar.remove();if(!h.on)return;
 window.__rmNativeCall('voiceStop',{send:send}).then(function(r){if(r.voiceErr){A.toast(T('التسجيل قصير جدًا.','The recording is too short.'));return;}if(!r.voiceFile)return;
  return fetch('/pick/'+r.voiceFile).then(function(x){if(!x.ok)throw 0;return x.arrayBuffer();}).then(function(buf){sendVoice(new Blob([buf],{type:'audio/mp4'}),r.voiceMs,h.group);});}).catch(function(){A.toast(T('تعذّر إرسال التسجيل.','Could not send the recording.'));});}
function holdBegin(){var h=hold;if(!h)return;holdClick=true;vp.pause();
 window.__rmNativeCall('perm',{name:'mic'}).then(function(p){if(hold!==h)return;if(!p||p.perm!=='ok'){hold=null;needPerm('mic',function(){});return;}
  return window.__rmNativeCall('voiceStart',{}).then(function(r){if(!r||!r.started){hold=null;A.toast(error('no_mic'));return;}
   if(hold!==h){window.__rmNativeCall('voiceStop',{send:false});return;}
   h.on=true;var t0=Date.now();document.body.insertAdjacentHTML('beforeend','<div class="co-holdbar" role="status"><i></i><b>0:00</b><span>'+T('ارفع إصبعك للإرسال، أو اسحب للإلغاء','Release to send, slide to cancel')+'</span></div>');
   h.tick=setInterval(function(){var s=Math.floor((Date.now()-t0)/1000),b=document.querySelector('.co-holdbar b');if(b)b.textContent=Math.floor(s/60)+':'+('0'+s%60).slice(-2);if(s>=180)holdEnd(true);},250);});}).catch(function(){hold=null;});}
document.addEventListener('pointerdown',function(e){holdClick=false;if(!window.__rmNativeCall||!e.target.closest||!e.target.closest('#co-compose .co-mic'))return;hold={x:e.clientX,group:groupId};hold.wait=setTimeout(holdBegin,280);});
document.addEventListener('pointermove',function(e){if(hold&&hold.on&&Math.abs(e.clientX-hold.x)>90)holdEnd(false);});
document.addEventListener('pointerup',function(){holdEnd(true);});
document.addEventListener('pointercancel',function(){holdEnd(false);});
document.addEventListener('visibilitychange',function(){if(document.hidden)holdEnd(false);});
document.addEventListener('contextmenu',function(e){if(e.target.closest&&e.target.closest('.co-mic'))e.preventDefault();});
document.addEventListener('mousedown',function(e){if(e.target.closest&&e.target.closest('#co-compose .co-send'))e.preventDefault();});
document.addEventListener('click',function(e){if(holdClick&&e.target.closest&&e.target.closest('.co-mic')){e.preventDefault();e.stopImmediatePropagation();}holdClick=false;},true);
function tickHTML(m){var h=d.history,others=Math.max(1,(h&&h.members?h.members:2)-1);if(!m.seq)return '';var k=(Number(m.seen||0)>=others)?'all':((Number(m.deliv||0)>=others)?'got':'sent');
 return '<span class="co-tick '+k+'" role="img" aria-label="'+(k==='all'?T('قرأها الجميع','Read by all'):k==='got'?T('وصلت','Delivered'):T('أُرسلت','Sent'))+'"><svg viewBox="0 0 18 12" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round">'+(k==='sent'?'<path d="M4 6.200l3.600 3.600L15 2"/>':'<path d="M1 6.200l3.600 3.600L12 2M8.300 9.400l.4.400L16.800 2"/>')+'</svg></span>';}
/* دعوة جديدة تظهر داخل التطبيق: قبول أو رفض */
function checkInvites(){if(!userId||document.hidden||document.querySelector('.co-delwrap'))return;var who=userId;
 req('home').then(function(r){if(who!==userId||document.querySelector('.co-delwrap'))return;var seen=lsList('co_invseen'),g=(r.invites||[]).filter(function(x){return seen.indexOf(x.id)<0;})[0];if(!g)return;
  var w=document.createElement('div');w.className='co-delwrap';w.innerHTML='<div class="co-delbox" role="alertdialog"><p></p><button type="button">'+T('اقبل الدعوة','Accept')+'</button><button type="button" class="red">'+T('رفض','Decline')+'</button><button type="button">'+T('لاحقًا','Later')+'</button></div>';
  w.querySelector('p').textContent=(g.owner_name||'')+' '+T('دعاك إلى','invited you to')+' «'+g.name+'»';var b=w.querySelectorAll('button');
  var done=function(){w.remove();try{localStorage.setItem('co_invseen',JSON.stringify(seen.concat(g.id).slice(-100)));}catch(e){}};
  b[0].onclick=function(){done();handle('join:'+g.id);};b[1].onclick=function(){done();handle('decline:'+g.id);};b[2].onclick=done;document.body.appendChild(w);},function(){});}
document.addEventListener('visibilitychange',function(){if(!document.hidden)setTimeout(checkInvites,800);});
/* ===== القناة الرسمية: للجميع، بلا زر خروج ===== */
var ch=null,chShot='',chFor='',fxOpen=false,chFxOpen=false;
/* The verification mark: one seal shape, twenty colours chosen per account from the admin page. */
var VCOL=[['green','#12a866'],['pink','#e0457b'],['purple','#7a3ea8'],['black','#111417'],['white','#ffffff'],['brown','#8b5a2b'],['blue','#2563eb'],['yellow','#f2c200'],['orange','#f07c1f'],['sky','#38bdf8'],['red','#d92d20'],['teal','#0d9488'],['navy','#1e3a8a'],['gold','#b8860b'],['maroon','#9f1239'],['lime','#65a30d'],['violet','#6d28d9'],['gray','#6b7280'],['turquoise','#06b6d4'],['magenta','#c026d3']];
var VCHEX={};VCOL.forEach(function(c){VCHEX[c[0]]=c[1]});
var __badgeCache={};
function vKey(k){return VCHEX[String(k||'')]?String(k):'green';}
function vLum(h){var r=parseInt(h.slice(1,3),16)/255,g=parseInt(h.slice(3,5),16)/255,b=parseInt(h.slice(5,7),16)/255;return 0.2126*r+0.7152*g+0.0722*b;}
function badgeImg(k){k=vKey(k);if(__badgeCache[k])return __badgeCache[k];
 var f=VCHEX[k],L=vLum(f),ink=L>0.72?'#12231c':'#fff',ring=L>0.72?'rgba(0,0,0,.34)':(L<0.26?'rgba(255,255,255,.62)':'rgba(0,0,0,.16)');
 var svg='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="M12.00 3.45 Q14.78 1.62 16.27 4.60 Q19.60 4.40 19.40 7.72 Q22.38 9.22 20.55 12.00 Q22.38 14.78 19.40 16.27 Q19.60 19.60 16.27 19.40 Q14.78 22.38 12.00 20.55 Q9.22 22.38 7.73 19.40 Q4.40 19.60 4.60 16.28 Q1.62 14.78 3.45 12.00 Q1.62 9.22 4.60 7.72 Q4.40 4.40 7.72 4.60 Q9.22 1.62 12.00 3.45 Z" fill="'+f+'" stroke="'+ring+'" stroke-width="0.9"/><path d="M7.9 12.3l2.9 2.9 5.6-6.1" fill="none" stroke="'+ink+'" stroke-width="3.1" stroke-linecap="round" stroke-linejoin="round"/></svg>'.replace('SEAL','M12.00 3.45 Q14.78 1.62 16.27 4.60 Q19.60 4.40 19.40 7.72 Q22.38 9.22 20.55 12.00 Q22.38 14.78 19.40 16.27 Q19.60 19.60 16.27 19.40 Q14.78 22.38 12.00 20.55 Q9.22 22.38 7.73 19.40 Q4.40 19.60 4.60 16.28 Q1.62 14.78 3.45 12.00 Q1.62 9.22 4.60 7.72 Q4.40 4.40 7.72 4.60 Q9.22 1.62 12.00 3.45 Z');
 var img='<img class="co-verified" alt="موثّقة" src="data:image/svg+xml,'+encodeURIComponent(svg)+'">';
 __badgeCache[k]=img;return img;}
var BADGE=badgeImg('green');
var MSGICO='<svg class="co-dmico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5.20 21.60 L5.07 15.60 A8.00 8.00 0 1 1 9.93 19.33 Z"/><path d="M8.6 9.6h7.2"/><path d="M8.6 12.4h7.2"/><path d="M8.6 15.2h4.6"/></svg>';
window.MSGICO=MSGICO;/* أيقونة زر «كلمني خاص» متاحة لزر «المحادثات» في الوصول السريع */
var CH_LOGO='data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAQDAwMDAgQDAwMEBAQFBgoGBgUFBgwICQcKDgwPDg4MDQ0PERYTDxAVEQ0NExoTFRcYGRkZDxIbHRsYHRYYGRj/2wBDAQQEBAYFBgsGBgsYEA0QGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBgYGBj/wAARCADwAPADASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDwalpDS1B+WhmjNJzmg0gFzSUZzRQAtFB6U2gBaWkpaYBRS4pO9IBc0ZpKKAF4pM0tJ3pgLScUcUcUgCl/GkoNMBRSGiikAUUUUABoopKAF4ozxSUtABRSUZ4pgGeaXtTaXmgAzxR2paSgBaSgUUgDNFFANMBaKKO1IBeMUgoooAU4pKKKACiiigAooopgFHejNAoAKKKQ0IBaKQGikAtFIc0dqYC02lzRSAO1GKDRzimNCUoNGOaO9IQtJS0Y70AJQaDSUALijvR2oFMA5paSjrQAtLSUUgCiigUABpKU0UwAUUlLQAYooooAKKWk70gENANLRTASiiigAGKXApMUYoAWkIpaQ0gA0dKWkpgHajPNL2pMGgBaTFFHekAUUUd6YBxRQaBQAtFFFIAopM0tABSHpQaM0wClFIOtLQAUUUn1oAXNHekpQKACijFFIAooooAKKKKYBRSZooAKKWikAUUUtACGkxS0UAH0ooozQAlFBo7UwCjqfWrFhp99qmp2+m6baTXd3cSCKG3gQu8jnoqgck19d/Cf9k7T7GCDW/igFvrwjcuiQv8AuIvTznH+sb/ZB2j1aolNR3O3BYCtjJctJer6I+YPCXw+8a+OrwweE/Dl9qe1trzRpthj/wB6RsKPzzXt/h79jbxjeokviXxPpOkqeTDao93IPqflXP0Jr7Ks7Kz07T4rDT7SC0tYVCxwW8YjRB6BRwKnxXPKu3sfWYbhvDwV6rcn9y/z/E+aLT9jHwekYF94z1+du5hhhiB/Ahq4z4pfs/8Awm+Gfhb+1dU8d+IYp5craWAiglmumHUKuFwBxliQB9cA/VnjTxbpXgXwJqXirWXItbKLfsU4aVzwka/7TMQB9c9q/Nzx143134heNrvxP4guC9xOdscKk+XbRg/LEg7KP1OSeTV03OWrehyZvTwWCgoQppzfrp57nOnG446e9JR9aO9dJ8kFFL0opCClxR0pc0gEIoxS0hoASilxSGgBKKWimAlFFFAC0UUUgCil70UAJRRRQAUUUUAJUtpaXN/qEFjZQSXFzPIsUMMS7mkdjhVUdySQKir6t/ZJ+Fscxm+KGtWwYRu1tpCSLwGHEk49xyin/fPpUylyq52YHByxdZUo/PyR6l8CfgdYfDHQU1fWIornxXdx/wCkTcMtmp6wxH/0Jh948dAK9lpKWuKUnJ3Z+k4fD08PTVOmrJBRRk0h4FI3PkT9snxnLLrGieAbaXEEEX9p3ag/ekYlIgfooc/8CFfK4r1L9o2/lv8A9pvxU0jEiCaK2QeipCg/nn868tFd9NWij8zzSs62KqSfe33aBV/QtJm1/wATafodsD5t7cJbqQOm44J/AZP4V2Xw78M+AfFt0mka5r2p6Tqrt+7x5XkT+iqzD5W9j17HtXuvhH4JeGvB/iu38QWuo6ld3NsriNLnZsVmUru+VQcgE4+teBmvEWHwPPSldVLO2js3012tc9fJ+GMTmDhVhZ07q+qul103vY8V+OPheDw38TA9jD5dlfWscsSqOFKARsPr8qn/AIFXmlfaHjz4daN8QLOyg1W5u7Y2bu8clrtDEMACDuB44B/CvFfHnw0+HHgOx33vifWZ72Rcw6dEITK/ox+X5F9z+ANefkXEdGpQpYapd1EraJvbb8Nz0+I+Fq9LEVcVTsqTd7tpWvureuyPGc0UpxnjpSV9ifCi+9J1paO1IAopKWgBDSU40mKYCDpRS0UgCik70tABRRiigAoopO9ABR3oAoxQBd0bSbzXvEdhoenruu7+5jtYR/tuwUfzz+FfqF4b0Cw8K+ENN8N6WgS0062S2iA7hRgsfcnJPuTXwp+y7oSaz+0lpc8qb49Mt59QIP8AeVdif+PSA/hX3+BXNXlqkfacM4dRpzrPdu33C0Zo7UVgfUBQeQaKKAPzz/aT02TTf2m/Em9SFumhvEJ7h4U/qrD8K8or63/bG8ETTW2jfEGzhLJbj+zb8qPuqWLQufbcXX/gS18kV3U3eKPzXNqDo4ucX1d/v1Exnj1r7F+Dsmsz/BzS7rXNRmu5Zg8kTznLJADhAW6kYUnJ7H2r47wGYAttU8EjtXoXjP4q6nr+jw+GdDWTSvDttClvHbqcSzqihQZWHY4ztHHrmvB4gy2rmUKeHppJXu5Pol+rv+Gp6vDOa0crnVxNVtu1lFdW318lb8dLn1itzFq2iSTaLqUEnnRukF1busqh8EAg8g4b+VfC2qT6jd61dXGr3E1xftIwuJZ2LOzg4OSfcVveCvH/AIi8Can5+j3WbVyDPYzZMMo+n8LejDn69KpeLdV03XPGmo6zpVpLaW17L9o+zykExuwBcZHBG7dg+h6CsMiyapleIqQdpQklaXXTo/v9NDq4iz6lnGGpTV4zi2nHpr1X3eupiUUUV9QfHC0lFLSASiil7UAJRS4o7UAJRS0h6UAFGcUUoFACZopfxooAbiilooAKSl60mKYH0n+xlCjfFPxJcEfNHpCqD/vTrn/0EV9oivib9je8SH4xa3ZMcG50csvuUmQn9Gr7ZrjrfEfoHDzX1NW7sKKM0tZHuCUUUUAZviDQdK8T+F77w/rdqtzp99C0E8R7qe4PYg4IPYgGvzn+Kfww134W+N5NF1RXns5SZLDUAuEuos9fZxwGXsfYg1+lVYfizwh4d8b+GJ/D/ifTIr6xm52tw0bDo6MOUYdiP5VrTqch5Oa5XHGwTWkls/0Z+XFGK+i/iB+yV4u0S5lvPAlwniLTslhayssN3GPTBwkn1BB9q8M1fwn4o0G6a31vw5q2nyqcFbq0kj/UjB/OutTUtj4TEYKvh3arFr8vvMeg1Ygsb66mEVrZXNxITgJDCzk/gBXpXg79nn4qeMZo3j8OS6RZMRuvNYBtlA9QhG9vwX8aHJLcyo4erWfLTi2/I8ztLS6v9QgsrK2lubmeQRQwQqXeRycBVA5JJ7V3vxQ+F178L7Hwza6vNv1fU7KW7vIUIKW5EgVYwR1IH3j0znHA5+yvhN8BfCfwtQaghOr6+ylW1S4QL5QPVYU58sepyWPc44rwD9sq9SX4t6DYKwJttI3sB2LzOR+i1mqnNKyPZr5Q8Jg5Vq3xu1l21/M+cRRQKXHFaHgCClFJS0ABo7UUdqACmmnUlABSikooAM80tJRQAUUUUAJSiiimB6X8APEkfhf9ojw3ezyBLe5mbT5mJwAsylAT9GKGv0Ywe45r8nVZ0cPG5R1IZXXqpHII+hr9K/hJ47h+I3wk0nxKsim8aP7PfIP+WdygAkH48MPZhXNXjsz6/hjEq08O/Vfr+h29FFFc59aFFFFABR3o70UABx0o5KbSTt9D0oooARVWM/u1Cf7ox/Klzk5PX1opKAF5PSvzq/aE8SR+J/2ivEd1BIHt7SVdOhIOQRCuxiP+B76+4fiv46g+HXwm1bxM7L9qjj8myjJ/1ly/EY/A/MfZTX5oySSSytLNI0kjks7scliTkk/U5rpoR6nyfE+JVoUFvu/0EpaSlFbnx4DpRxRiigAoNLRQA2jrQetFACUtJ3p1ACUvSkpetAAaSiigAooooATmvZP2dvi4vw08fNYazOV8N6sVju2PItZBwk+PQZ2t/snP8IrxuihpNWZvh8RPD1FVp7o/WJHSSNZI3V0YBlZSCGB5BB7inV8Yfs/ftEr4WgtvA/ju6Y6IvyWOqOSxsR2jk7mL0PVP93p9lwTwXVrHc2s0c0Eqh45YmDK6nkMpHBB9RXFODiz9HwGPp4ynzw36rsSUdKSl7VB3BRRRQAUUUlABSO6xxtJIyoigksxwAB1JPYU2aaG2tpLi4ljhhjUu8kjBVRRySSeAB6mvjX9oH9opfE9vc+CPAd0w0Vsx3+pplTe+scfcRerdX/3etwg5PQ4cfj6eDp883r0Xc5D9ov4uL8SPHaaZo1wW8OaQzR2rA8XUp4ef6HG1f9nJ/irxkUZzQK7UlFWR+cYjETxFR1Z7sKUUlLQYAaTpSmkoAKWkooAU0lLSUAJ3paMUnagBaM0maWgApKWigA70UUUAJS0UUwE616h8Lvjt41+F7rZWUy6poectpN4x2L6mJusZ+mVPcGvMBRSaT0ZrRr1KElOm7M/QjwN+0d8MvGqRW76uNB1JsA2WrERZPokv3G/MH2r1lHSWFZYmV42GVdTlSPUEcGvycIBGCMg9Qa3NC8Y+LfDDA+HfE2r6UB/DaXbxr/3yDj9KxlQXQ+lw3E84q1aF/NaH6kZz3oyPWvzstf2i/jRaIETx3dygcf6RbwSn82TNF1+0X8abtCj+O7uIH/nhbwRn8wmaj2Eu53f6zYe3wy/D/M/RJ3WOJpZGCRqMs7HCge57V5R46/aL+GfgmOWBdXXXtSTIFjpLCXB/25fuJ+ZPtXwhrnjTxf4nJ/4SLxRq+qA/wXd28if98k7f0rDHAwOAOw7VcaC6nDieJ5yVqMLeb1PUvij8d/GnxQZ7G8lXS9D3ZXSbNjsbHQyv1kP1wo7CvLjkmijHNbJJbHzVavUrS56juwxRS0negyCiiigBaSiigAzRRRQAtJ0ooPSgBCaBQRzRQACloooAKKKQUALRRRQAtHFJRQAUUUZoAOlJSmjHFMBOooxS0YoAKQ06kxQACjNFFIAo70d6WgBKKKKACiiigAoopc0wEpD0paQ9KBoKKDRSEFLSCloAKBRRQAUUd6KYBRRRSAKKM0UAFFFFABRRiigBaSilpgJS0lL2oAKSl6daSgAoxRRmkAlLRSGmAtFAozSAKTFLRQAhooNJTAWlzTaWgBaTNLRQAUlLSUgFoopM80wFooopAFFFFAC5pKXjFJTADRRRQAUopKBQAvFApKKAA0CiikAGig0mKYBRRR3oAWikpe1ACGkoooGKKWkFFAgoo6Uc9qAFopM4ozQAtJiijPNAC0YpKUdKQBRRmimAUUUUAFFJ3paACjpRmigAzmigdcUGgAopBmlpAJR2o60UwDHNLR2pM0gCloyKaTTA/9k=';
function chAv(i){return '<img class="co-chav" alt="" loading="lazy" decoding="async" src="'+(i&&photo(i.photo)?i.photo:CH_LOGO)+'">';}
function chRow(){var i=ch&&ch.info,last=ch&&ch.posts[ch.posts.length-1];return '<button type="button" class="card co-chrow'+(chStoryNew()?' chring':'')+'" data-co="chopen">'+chAv(i)+'<span><b>'+E(i?i.name:'رفيق المسلم')+BADGE+'</b><small>'+E(last?last.text:T('كل جديد في التطبيق','What is new in the app'))+'</small></span></button>';}
function openPhoto(url){if(!url)return;var o=document.createElement('div');o.className='co-lightbox';o.setAttribute('role','dialog');o.setAttribute('aria-modal','true');o.innerHTML='<img alt="" loading="lazy" decoding="async" src="'+E(url)+'"><button type="button" aria-label="'+E(T('إغلاق','Close'))+'">'+XI+'</button>';o.addEventListener('click',function(){o.remove();});document.body.appendChild(o);}
function chCardPaint(){var el=document.getElementById('chcard-sub');if(!el)return;var p=ch&&ch.posts&&ch.posts[ch.posts.length-1];if(!p)return;var t=p.text?Array.from(String(p.text).replace(/\s+/g,' ')).slice(0,70).join(''):T('صورة','Photo');el.textContent=t+' · '+when(p.at);}
function chSet(r){ch=r;chCardPaint();var row=document.querySelector('.co-chrow');if(row)row.outerHTML=chRow();if(document.querySelector('.co-chview'))chShow();}
function chLoad(){return req('channel',{}).then(chSet,function(){});}
var chSock=null,chRetry=null;
function chStop(){if(chRetry){clearTimeout(chRetry);chRetry=null;}if(chSock){var s=chSock;chSock=null;s.onclose=null;try{s.close();}catch(e){}}}
function chLive(){if(chSock||chRetry||!userId)return;var ep=epoch;
 req('ticket',{channel:true}).then(function(r){
  if(ep!==epoch||!document.querySelector('.co-chview')||chSock)return;
  if(!r||!r.url||!/^wss:\/\/[a-z0-9.-]+\/v1\/live$/.test(r.url)||!/^[0-9a-f-]{36}$/i.test(r.ticket||''))return;
  var s=new WebSocket(r.url,['rafiq-v1',r.ticket]);chSock=s;
  s.onmessage=function(){if(chSock!==s)return;chLoad();};
  s.onclose=function(){if(chSock===s){chSock=null;chRetry=setTimeout(function(){chRetry=null;if(document.querySelector('.co-chview'))chLive();},3000);}};
 },function(){});
}
var chEd=null,chText='';
function chIc(p){return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'+p+'</svg>';}
var chPref={};
function chPrefs(set){set=set||{};if(set.notify!==undefined)chPref.chNotify=!!set.notify;if(set.bubble!==undefined)chPref.chBubble=!!set.bubble;
 function paint(){if(document.querySelector('.co-chview'))chShow();if(document.querySelector('.co-chinfo'))chInfoPaint();}
 if(!window.__rmNativeCall){paint();return Promise.resolve();}
 return window.__rmNativeCall('channelPrefs',set).then(function(r){chPref=r||{};paint();},function(){});}
function chBell(){delClose();var n=chPref.chNotify!==false,b=!!chPref.chBubble,w=document.createElement('div');w.className='co-delwrap';w.innerHTML='<div class="co-delbox"><b>'+T('إشعارات القناة','Channel notifications')+'</b><button type="button">'+(n?T('تعطيل الإشعارات','Turn notifications off'):T('تفعيل الإشعارات','Turn notifications on'))+'</button><button type="button">'+(b?T('إيقاف الفقاعة','Turn bubble off'):T('تشغيل الفقاعة فوق التطبيقات','Show bubble over apps'))+'</button><button type="button">'+T('إغلاق','Close')+'</button></div>';var k=w.querySelectorAll('button');k[0].onclick=function(){w.remove();chPrefs({notify:!n});};k[1].onclick=function(){w.remove();chPrefs({bubble:!b});};k[2].onclick=function(){w.remove();};document.body.appendChild(w);}
/* ===== معلومات القناة: صفحة فوق القناة، مع بطاقة دعوة تحمل صورة القناة ===== */
var CH_LINK='https://rafiqmuslimapp.github.io';
function chInfoPaint(){var w=document.querySelector('.co-chinfo');if(w)w.innerHTML=chInfoPage();}
function chInfoPage(){var i=ch&&ch.info,own=ch&&ch.owner,n=ch&&ch.posts?ch.posts.length:0,pic=i?photo(i.photo):'';
 var chFxPanel=(own&&chFxOpen)?fxPanel('ch'):'';
 var top='<header class="co-ihead">'+btn(chIc(CHI.back),'chiback','co-icon','aria-label="'+T('رجوع','Back')+'"')+'<b>'+T('معلومات القناة','Channel info')+'</b></header>';
 if(!i)return top+'<p class="co-notice">'+T('جاري التحميل…','Loading…')+'</p>';
 var notify=chPref.chNotify!==false;
 return top+'<div class="co-ibody"><div class="co-itop">'
 +'<div class="co-iav"><'+(own?'button type="button" data-co="chedit" aria-label="'+T('غيّر صورة القناة','Change channel photo')+'"':'span')+' class="co-ipic">'+(pic?'<img alt="" loading="lazy" decoding="async" src="'+pic+'">':'<span>'+E(String(i.name||'?').trim().slice(0,1))+'</span>')+(own?'<i>'+sv(MI.cam)+'</i>':'')+'</'+(own?'button':'span')+'></div>'
 +'<div class="co-iname"><h2>'+E(i.name)+BADGE+'</h2></div>'
 +'<span class="co-meta">'+T('قناة رسمية','Official channel')+' · '+c(n)+' '+T('منشور','posts')+'</span></div>'
 +(i.about?'<div class="card"><p dir="auto" style="margin:0">'+E(i.about)+'</p></div>':'')
 +chFxPanel
 +'<div class="card co-irows">'
  +pop('chibell',chIc(CHI[notify?'bell':'mute']),T('إشعارات القناة','Channel notifications')+' · '+(notify?T('مفعّلة','On'):T('متعطّلة','Off')))
  +(own?pop('chistpost',chIc(CHI.img),T('إضافة ستوري','Add a story'))+pop('chwallpick',chIc(CHI.wall||CHI.img),T('خلفية محادثة القناة','Channel chat wallpaper'))+(i.wall?pop('chwallclear',chIc(CHI.del),T('امسح خلفية القناة','Remove channel wallpaper')):'')+item('chedit','edit',T('تعديل القناة','Edit channel')):'')
 +'</div>'
 +'<h2 class="co-section">'+T('شارك القناة','Share the channel')+'</h2>'
 +'<div class="card co-inv"><div class="co-row">'+av({id:'ch',name:i.name,photo:i.photo},'',false)+'<div class="co-flex"><b class="co-trunc co-title">'+E(i.name)+BADGE+'</b><span class="co-meta">'+T('قناة رفيق المسلم الرسمية','The official Rafiq Muslim channel')+'</span></div></div>'
 +'<div class="co-actions">'+btn(T('مشاركة القناة','Share the channel'),'chishare','co-primary')+btn(T('نسخ الرابط','Copy link'),'chicopy')+'</div></div>'
 +'</div>';}
function chInfoOpen(){if(document.querySelector('.co-chinfo'))return;var w=document.createElement('div');w.className='rm-co co-chinfo';w.innerHTML=chInfoPage();document.body.appendChild(w);}
function chInfoClose(){var w=document.querySelector('.co-chinfo');if(w)w.remove();}
/* ===== ستوري القناة ===== */
var chStory={idx:0};
function chStorySeen(){try{return JSON.parse(localStorage.getItem('ch_story_seen')||'{}');}catch(e){return {};}}
function chStoryMark(id){try{var o=chStorySeen();o.last=id;localStorage.setItem('ch_story_seen',JSON.stringify(o));}catch(e){}}
function chStoryPaintRing(){var n=chStoryNew(),b=document.querySelector('.co-chview header .co-chcap');if(b)b.classList.toggle('chring',n);var r=document.querySelector('.co-chrow');if(r)r.classList.toggle('chring',n);}
/* شريط الستوري ظاهر دايمًا طالما فيه ستوري، مش مخبّي في حلقة الأفاتار بس */
function chStoryStrip(){var st=chStoryList();if(!st.length)return '';var own=ch&&ch.owner;
 var cells=st.slice(-8).map(function(x,k){var idx=st.length-Math.min(8,st.length)+k;return '<button type="button" class="chst'+(idx===st.length-1&&chStoryNew()?' fresh':'')+'" data-co="chstoryopen:'+idx+'" aria-label="'+E(T('ستوري القناة','Channel story'))+'"><img alt="" loading="lazy" decoding="async" src="'+photo(x.photo)+'"></button>';}).join('');
 var add=own?'<button type="button" class="chst chst-add" data-co="chistpost" aria-label="'+E(T('أضف ستوري','Add a story'))+'">'+chIc(CHI.img)+'</button>':'';
 return '<div class="chstrip">'+add+cells+'<span class="chstrip-lb">'+T('ستوري القناة','Channel story')+'</span></div>';}
function chStoryList(){return (ch&&ch.stories)||[];}
function chStoryNew(){var st=chStoryList();if(!st.length)return false;return chStorySeen().last!==st[st.length-1].id;}
function chStoryClose(){var w=document.querySelector('.co-chstory');if(w)w.remove();}
function chStoryPaint(){var st=chStoryList(),s=st[chStory.idx];if(!s)return chStoryClose();
 var w=document.querySelector('.co-chstory');if(!w){w=document.createElement('div');w.className='rm-co co-chstory';document.body.appendChild(w);}
 w.innerHTML='<div class="co-stwrap"><div class="co-sthead"><span class="co-stbars">'+st.map(function(x,k){return '<i class="'+(k<chStory.idx?'on':k===chStory.idx?'run':'')+'"></i>';}).join('')+'</span><div class="co-row co-between"><div class="co-row">'+chAv(ch&&ch.info)+'<b class="co-stname">'+E((ch&&ch.info&&ch.info.name)||'')+BADGE+'</b><span class="co-sttime">'+when(s.at)+'</span></div><button type="button" class="co-b co-icon co-stclose" data-co="chstoryclose" aria-label="'+E(T('إغلاق','Close'))+'">'+XI+'</button></div></div>'
 +'<div class="co-stbody"><img alt="" class="co-stblur" loading="lazy" decoding="async" src="'+E(s.photo)+'"><img alt="" class="co-stimg" loading="lazy" decoding="async" src="'+E(s.photo)+'">'+(s.caption?'<p class="co-stcap">'+E(s.caption)+'</p>':'')
 +'<button type="button" class="co-stzone co-stnext" data-co="chstorynext" aria-label="'+E(T('التالي','Next'))+'"></button></div></div>';
 chStoryMark(s.id);chStoryPaintRing();req('chStoryView',{id:s.id});}
function chStoryOpen(i){if(!chStoryList().length)return;chStory.idx=i||0;chStoryPaint();}
function chStoryNext(){if(chStory.idx+1>=chStoryList().length)return chStoryClose();chStory.idx++;chStoryPaint();}
function chCard(cb){var i=ch&&ch.info||{},W=1080,H=1350,cv=document.createElement('canvas');cv.width=W;cv.height=H;
 var x=cv.getContext('2d'),SF='"IBM Plex Sans Arabic","Noto Naskh Arabic",Tahoma,sans-serif';
 var g=x.createLinearGradient(0,0,W,H);g.addColorStop(0,'#104631');g.addColorStop(1,'#216d50');x.fillStyle=g;x.fillRect(0,0,W,H);
 x.strokeStyle='rgba(230,199,124,.35)';x.lineWidth=3;x.beginPath();x.arc(W/2,470,255,0,Math.PI*2);x.stroke();
 x.strokeStyle='rgba(230,199,124,.16)';x.beginPath();x.arc(W/2,470,292,0,Math.PI*2);x.stroke();
 x.textAlign='center';x.fillStyle='rgba(230,199,124,.95)';x.font='600 36px '+SF;x.fillText(T('قناة رسمية','Official channel'),W/2,150);
 function rest(img){var R=200,cx=W/2,cy=470;
  x.save();x.beginPath();x.arc(cx,cy,R,0,Math.PI*2);x.closePath();x.clip();
  if(img){x.drawImage(img,cx-R,cy-R,R*2,R*2);}
  else{x.fillStyle='#1f6b4d';x.fillRect(cx-R,cy-R,R*2,R*2);x.fillStyle='#fff';x.font='700 170px '+SF;x.textAlign='center';x.textBaseline='middle';x.fillText(String(i.name||'ر').trim().charAt(0),cx,cy+10);x.textBaseline='alphabetic';}
  x.restore();
  var name=String(i.name||''),size=68;x.font='700 '+size+'px '+SF;
  while(size>32&&x.measureText(name).width>W-200){size-=4;x.font='700 '+size+'px '+SF;}
  var lines=[name];
  if(x.measureText(name).width>W-200){var wds=name.split(' '),a='',b='';for(var k=0;k<wds.length;k++){var t=a?a+' '+wds[k]:wds[k];if(x.measureText(t).width<=W-200)a=t;else b=b?b+' '+wds[k]:wds[k];}lines=[a,b];}
  x.fillStyle='#fff';x.textAlign='center';var y=790;lines.forEach(function(l,k){if(l)x.fillText(l,W/2,y+k*(size+12));});
  y+=lines.length*(size+12);
  x.fillStyle='rgba(255,255,255,.85)';x.font='500 34px '+SF;x.fillText(T('قناة رفيق المسلم الرسمية','The official Rafiq Muslim channel'),W/2,y+20);
  x.fillStyle='rgba(230,199,124,.95)';x.font='600 30px '+SF;x.fillText('rafiqmuslimapp.github.io',W/2,H-150);
  x.fillStyle='rgba(255,255,255,.55)';x.font='500 30px '+SF;x.fillText('رفيق المسلم',W/2,H-90);
  var u='';try{u=cv.toDataURL('image/jpeg',.92);}catch(e){}
  cb(u);}
 var p=photo(i.photo);
 if(p){var im=new Image();im.crossOrigin='anonymous';im.onload=function(){rest(im);};im.onerror=function(){rest(null);};im.src=p;}
 else rest(null);}
function chShare(){var cap=T('قناة رفيق المسلم الرسمية','The official Rafiq Muslim channel')+'\n'+CH_LINK;
 chCard(function(u){
  if(u&&window.AndroidNative&&AndroidNative.call){try{AndroidNative.call('shareimg','shareImage',JSON.stringify({data:u.split(',')[1],text:cap,title:T('مشاركة القناة','Share the channel')}));return;}catch(e){}}
  if(navigator.share){navigator.share({text:cap}).catch(function(){});return;}
  try{navigator.clipboard.writeText(cap);A.toast(T('تم النسخ','Copied'));}catch(e){}});}
var CHI={info:'<circle cx="12" cy="12" r="9"/><path d="M12 10.9v6M12 7.3v.2"/>',star:'<path d="M12 3.6l2.6 5.3 5.9.8-4.3 4.1 1.1 5.8L12 16.9l-5.3 2.7 1.1-5.8-4.3-4.1 5.9-.8Z"/>',eye:'<path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z"/><circle cx="12" cy="12" r="3.1"/>',pin:'<path d="M9 3.5h6l-.8 5.2 3.3 3.1-3.3.7v5l-2.2 3-2.2-3v-5l-3.3-.7 3.3-3.1z"/>',bell:'<path d="M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4"/>',mute:'<path d="M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4M4 4l16 16"/>',back:'<path d="M9 5l7 7-7 7"/>',edit:'<path d="M4 20l4-1L19 8a2.100 2.100 0 0 0-3-3L5 16zM14 7l3 3"/>',del:'<path d="M5 7h14M10 4h4M7 7l1 13h8l1-13"/>',img:'<rect x="3" y="4" width="18" height="16" rx="4"/><circle cx="9" cy="10" r="1.600"/><path d="M4 18l5-5 4 4 3-3 4 4"/>',send:'<path d="M20 12L5 5l2.500 7L5 19z M7.500 12H13"/>',x:'<path d="M7 7l10 10M17 7L7 17"/>',copy:'<rect x="9" y="9" width="11" height="11" rx="2.5"/><path d="M15 6.5v-1A2.5 2.5 0 0 0 12.5 3h-6A2.5 2.5 0 0 0 4 5.5v6A2.5 2.5 0 0 0 6.5 14h1"/>',reply:'<path d="M4 13v6a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-6"/><path d="M12 16V3"/><path d="M8 7l4-4 4 4"/>',more:'<circle cx="5.2" cy="12" r="1.5"/><circle cx="12" cy="12" r="1.5"/><circle cx="18.8" cy="12" r="1.5"/>',lock:'<rect x="5" y="10" width="14" height="10" rx="3"/><path d="M8 10V8a4 4 0 0 1 8 0v2"/>'};
function heartBurst(btn){
 try{
  var r=(btn&&btn.getBoundingClientRect)?btn.getBoundingClientRect():{left:innerWidth/2-21,top:innerHeight-120,width:42,height:42};
  var box=document.createElement('div');box.className='co-hburst';box.setAttribute('aria-hidden','true');
  box.style.left=(r.left+r.width/2)+'px';box.style.top=(r.top+r.height/2)+'px';
  var glyph=rxImg('❤️');
  for(var i=0;i<14;i++){
   var h=document.createElement('span');h.className='co-hb';h.innerHTML=glyph;
   var dx=(Math.random()*2-1)*70, dy=-(40+Math.random()*70), sc=0.6+Math.random()*0.7, rot=(Math.random()*2-1)*40;
   h.style.setProperty('--dx',dx.toFixed(1)+'px');h.style.setProperty('--dy',dy.toFixed(1)+'px');
   h.style.setProperty('--sc',sc.toFixed(2));h.style.setProperty('--rot',rot.toFixed(0)+'deg');
   h.style.animationDelay=(i*18)+'ms';box.appendChild(h);
  }
  document.body.appendChild(box);
  setTimeout(function(){try{box.remove();}catch(e){}},1000);
 }catch(e){}
}
var VPOP=null;window.__vpopOpen=function(id){try{vpopOpen(id);}catch(e){window.__vpopErr=String(e);}};
function vpopClose(){var e=document.getElementById('co-vpop');if(e)e.remove();VPOP=null;}
function vpopOwner(){var id=VPOP&&VPOP.oid;if(!id)return;vpopClose();personId=id;d.profile=(my&&id===my.id)?my:null;if(tab()==='coProfile')load('coProfile');else show('coProfile');}
function vpopDur(u){if(!u)return '';
 if(u.vud!==undefined&&u.vud!==null){var dd=Number(u.vud)||0;if(!dd)return T('دائم','Permanent');if(dd<=31)return T('باقي ','Remaining ')+c(dd)+T(' يوم',' days');return T('باقي ','Remaining ')+c(Math.max(1,Math.round(dd/30)))+T(' شهر',' months');}
 var vu=Number(u.vu||0);if(!vu)return T('دائم','Permanent');var left=vu-Date.now();if(left<=0)return T('منتهي','Expired');var days=Math.ceil(left/86400000);
 if(days<=31)return T('باقي ','Remaining ')+c(days)+T(' يوم',' days');
 var months=Math.max(1,Math.round(days/30));return T('باقي ','Remaining ')+c(months)+T(' شهر',' months');}
function vpopOpen(uid){
 vpopClose();
 req('profile',{person:uid}).then(function(r){
  var u=(r&&r.profile)||{};var oid=(r&&r.oid)||(u.owner?u.id:null);
  VPOP={oid:oid};
  var el=document.createElement('div');el.id='co-vpop';el.className='co-vpopshade';el.setAttribute('data-co','vpopclose');
  el.innerHTML='<div class="co-vpop" role="dialog" aria-label="'+E(T('علامة التوثيق','Verification'))+'" data-stop="1">'
   +'<div class="co-vpopbig">'+badgeImg(u.vc)+'</div>'
   +'<b class="co-vpopttl">'+E(u.owner?T('مطور التطبيق','App developer'):T('حساب موثّق','Verified account'))+'</b>'
   +(u.owner?'':'<p class="co-vpopln">'+E(T('هدية من ','A gift from '))+(oid?'<button type="button" class="co-vpoplink" data-co="vpopowner">'+E(T('مطور رفيق المسلم','the Rafiq Muslim developer'))+'</button>':E(T('مطور رفيق المسلم','the Rafiq Muslim developer')))+'</p>')
   +(u.owner?'':'<p class="co-vpopdur">'+E(vpopDur(u))+'</p>')
   +'<button type="button" class="co-vpopok" data-co="vpopclose">'+E(T('تمام','OK'))+'</button></div>';
  el.addEventListener('click',function(ev){if(ev.target===el)vpopClose();});
  document.body.appendChild(el);
 }).catch(function(){});
}
function chMi(act,ic,label,cls){return '<button type="button" class="co-mi'+(cls?' '+cls:'')+'" data-co="'+act+'"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'+CHI[ic]+'</svg><span>'+label+'</span></button>';}
function chBtn(act,ic,label,cls){return '<button type="button" class="'+(cls||'')+'" data-co="'+act+'" aria-label="'+label+'">'+chIc(CHI[ic])+'</button>';}
function chShow(){var old=document.querySelector('.co-chview'),w=document.createElement('div'),i=ch&&ch.info,own=ch&&ch.owner,t=old&&old.querySelector('textarea'),om=old&&old.querySelector('main'),pos=om&&om.scrollHeight-om.scrollTop-om.clientHeight>60?om.scrollTop:null;if(t)chText=t.value;w.className='rm-co co-chview';if(i&&i.color){w.classList.add('ch-tint');w.style.setProperty('--chpc',i.color);}
 var posts=ch?ch.posts.map(function(p){return '<article data-pid="'+p.id+'"'+(p.pinned?' class="chpinned"':'')+'>'+(p.pinned?'<i class="co-pin" aria-label="'+E(T('مثبّت','Pinned'))+'">'+chIc(CHI.pin)+'</i>':'')+(photo(p.photo)?'<button type="button" class="chpbtn" data-co="viewch:'+p.id+'"><img alt="" src="'+p.photo+'"></button>':'')+(p.text?'<p dir="auto">'+E(p.text)+'</p>':'')+'<div><small>'+when(p.at)+'</small>'+((own&&typeof p.views==='number')?'<button type="button" class="chvw" data-co="chviews:'+p.id+'" aria-label="'+E(T('من شاهد المنشور','Who saw this post'))+'">'+chIc(CHI.eye)+c(p.views)+'</button>':'')+(own?chBtn('chmenu:'+p.id,'more',T('خيارات المنشور','Post options'),'ownact'):'')+'</div></article>';}).join(''):'<p class="about">'+T('تعذّر التحميل، تأكد من الإنترنت.','Could not load. Check your connection.')+'</p>';
 var foot=own?'<footer class="write">'+(chEd||chShot?'<div class="extra">'+(chShot?'<img alt="" src="'+chShot+'">':'')+'<span>'+(chEd?T('تعديل منشور','Editing a post'):T('صورة مرفقة','Photo attached'))+'</span>'+chBtn('chcancel','x',T('إلغاء','Cancel'))+'</div>':'')+'<div>'+chBtn('chimg','img',T('إرفاق صورة','Attach photo'))+'<textarea rows="1" maxlength="1500" placeholder="'+T('اكتب منشورًا…','Write a post…')+'"></textarea>'+chBtn('chsend','send',chEd?T('حفظ','Save'):T('نشر','Post'),'go')+'</div></footer>'
  :'<footer class="read">'+chIc(CHI.lock)+'<span>'+T('وحده رفيق المسلم يستطيع ارسال الرسائل','Only Rafiq Muslim can send messages')+'</span></footer>';
 var pinBar=(function(){var pin=ch&&ch.pinned&&ch.posts.filter(function(x){return String(x.id)===String(ch.pinned);})[0];return pin?'<button type="button" class="co-pinbar" data-co="chjump:'+pin.id+'"><b>'+T('مثبّت','Pinned')+'</b><span class="co-trunc">'+E(pin.text||T('منشور','Post'))+'</span></button>':'';})();
 var wallUrl=i?photo(i.wall):'';
 w.innerHTML='<header>'+chBtn('chclose','back',T('رجوع','Back'))+'<div role="button" tabindex="0" class="co-chcap co-chavcap'+(chStoryNew()?' chring':'')+'" data-co="'+(chStoryList().length?'chstory':(own?'chedit':'chpic'))+'" aria-label="'+T(chStoryList().length?'ستوري القناة':'صورة القناة',chStoryList().length?'Channel story':'Channel photo')+'">'+chAv(i)+'</div><div role="button" tabindex="0" class="co-chcap co-chncap" data-co="'+(chStoryList().length?'chstory':(own?'chedit':'chpic'))+'" aria-label="'+E(T('اسم القناة','Channel name'))+'"><span><b><span class="co-chnm">'+E(i?i.name:'رفيق المسلم')+'</span><span role="button" tabindex="0" class="co-vbtn" onclick="__vpopOpen(\''+E(String(ch&&ch.oid||''))+'\')" aria-label="'+E(T('علامة التوثيق','Verification'))+'">'+BADGE+'</span></b><small>'+T('قناة رسمية','Official channel')+'</small></span></div>'+chBtn('chbell',chPref.chNotify===false?'mute':'bell',T('إشعارات القناة','Channel notifications'))+chBtn('chinfo','info',T('معلومات القناة','Channel info'))+'</header>'+pinBar+'<main'+(wallUrl?' class="chwall-wait" style="--chwall:url('+wallUrl+')"':'')+(i&&i.color?' style="--chpc:'+E(i.color)+';"'+(wallUrl?'':'') :'')+'>'+chStoryStrip()+(i&&i.about?'<p class="about">'+E(i.about)+'</p>':'')+posts+'</main>'+foot;
 if(old)old.remove();document.body.appendChild(w);var pbs=w.querySelectorAll('.chpbtn');for(var pk=0;pk<pbs.length;pk++){pbs[pk].addEventListener('click',function(ev){ev.preventDefault();ev.stopPropagation();var im=this.querySelector('img');if(im)openPhoto(im.getAttribute('src'));});}
 var box=w.querySelector('textarea');if(box)box.value=chText;var m=w.querySelector('main');m.scrollTop=pos==null?m.scrollHeight:pos;
 chTrack();giftAnimBoot();
 if(wallUrl){var pim=new Image();pim.onload=function(){m.classList.remove('chwall-wait');m.classList.add('chwall-on');};pim.onerror=function(){m.classList.remove('chwall-wait');m.classList.remove('chwall-on');m.style.removeProperty('--chwall');};pim.src=wallUrl;}}
function chReset(){chEd=null;chShot='';chText='';var t=document.querySelector('.co-chview textarea');if(t)t.value='';}
function chFail(e){A.toast(error(e));}
function chPicked(file){if(!file)return;var target=chFor;
 if(target==='wall'){var wr=new FileReader();wr.onload=function(){cropOpen(String(wr.result),'chwall');};wr.readAsDataURL(file);return;}
 if(target==='story'){var sr=new FileReader();sr.onload=function(){cropOpen(String(sr.result),'chstory');};sr.readAsDataURL(file);return;}
 var img=new Image(),u=URL.createObjectURL(file);img.onload=function(){var max=target==='photo'?240:target==='wall'?720:900,k=Math.min(1,max/Math.max(img.width,img.height)),c=document.createElement('canvas');c.width=img.width*k;c.height=img.height*k;c.getContext('2d').drawImage(img,0,0,c.width,c.height);URL.revokeObjectURL(u);var q=.85,o=c.toDataURL('image/jpeg',q),lim=target==='photo'?29000:target==='wall'?89000:59000;while(o.length>lim&&q>.2){q-=.1;o=c.toDataURL('image/jpeg',q);}
 if(target==='story'){req('chStoryPost',{photo:o}).then(function(r){chSet(r);A.toast(T('تم نشر الستوري','Story posted'));},chFail);}
 else if(target!=='post'){var ga={name:ch.info.name,about:ch.info.about};ga[target]=o;req('chEdit',ga).then(chSet,chFail);}else{chShot=o;chShow();}};img.src=u;}
/* قائمة منشور القناة: نفس شكل قائمة رسالة المجموعة بالظبط */
function chMenu(pid){var p=ch&&ch.posts.filter(function(x){return String(x.id)===String(pid);})[0];if(!p)return;
 var v=document.querySelector('.co-chview');if(!v)return;
 var old=v.querySelector('.co-chfloat');if(old){old.remove();var s0=v.querySelector('.co-chshade');if(s0)s0.remove();}
 var rows=chMi('chmod:'+p.id,'edit',T('تعديل المنشور','Edit post'))
  +chMi('chpin:'+p.id,'pin',p.pinned?T('إلغاء التثبيت','Unpin'):T('تثبيت المنشور','Pin post'))
  +(typeof p.views==='number'?chMi('chviews:'+p.id,'eye',T('من شاهد المنشور','Who saw this post')):'')
  +chMi('chdel:'+p.id,'del',T('حذف المنشور','Delete post'),'red');
 rows+=chMi('chmenuclose','x',T('إغلاق','Close'));
 v.insertAdjacentHTML('beforeend','<div class="co-chshade" data-co="chmenuclose"></div><div class="co-float co-chfloat" role="menu" aria-label="'+E(T('خيارات المنشور','Post options'))+'">'+rows+'</div>');
 var art=v.querySelector('article[data-pid="'+p.id+'"]'),menu=v.querySelector('.co-chfloat');if(!art||!menu)return;
 var sc0=v.querySelector('main');if(sc0&&!sc0.__chMenuSc){sc0.__chMenuSc=1;sc0.addEventListener('scroll',function(){if(v.querySelector('.co-chfloat'))chMenuClose();},{passive:true});}
 var sh0=v.querySelector('.co-chshade');if(sh0){var sy=0,sx=0,on=false;sh0.addEventListener('pointerdown',function(ev){on=true;sy=ev.clientY;sx=ev.clientX;},{passive:true});sh0.addEventListener('pointermove',function(ev){if(!on)return;if(Math.abs(ev.clientY-sy)>24||Math.abs(ev.clientX-sx)>24){on=false;chMenuClose();}},{passive:true});sh0.addEventListener('pointerup',function(){on=false;},{passive:true});}
 var a=art.getBoundingClientRect(),w=menu.offsetWidth,h=menu.offsetHeight;
 var hd=v.querySelector('header'),hb=hd?Math.max(66,hd.getBoundingClientRect().bottom+8):66;
 var x=Math.max(8,Math.min(a.left+8,innerWidth-w-8));
 var y;
 if(a.bottom+10+h<=innerHeight-8)y=a.bottom+10;
 else if(a.top-10-h>=hb)y=a.top-10-h;
 else y=Math.max(hb,Math.min(a.top+8,innerHeight-8-h));
 menu.style.left=x+'px';menu.style.top=y+'px';art.classList.add('co-sel');
 try{var r2=menu.getBoundingClientRect();if(r2.bottom>innerHeight-8)menu.style.top=Math.max(8,innerHeight-8-r2.height)+'px';if(r2.right>innerWidth-8)menu.style.left=Math.max(8,innerWidth-8-r2.width)+'px';}catch(e){}
 menu.addEventListener('touchstart',function(e){var t=e.touches[0];menu.__sy=t.clientY;}, {passive:true});
 menu.addEventListener('touchmove',function(e){if(menu.__sy==null)return;var dy=e.touches[0].clientY-menu.__sy;if(dy>48){menu.__sy=null;chMenuClose();}}, {passive:true});
}
function chMenuClose(){var v=document.querySelector('.co-chview');if(!v)return;
 var f=v.querySelector('.co-chfloat');if(f)f.remove();var sh=v.querySelector('.co-chshade');if(sh)sh.remove();
 [].forEach.call(v.querySelectorAll('.co-sel'),function(e){e.classList.remove('co-sel');});}
/* عداد المشاهدات وقائمة من شاهد (للمالك فقط) */
function chViewsOpen(pid){chMenuClose();if(!ch)return;
 var v=document.querySelector('.co-chview');if(!v)return;
 var sheet=document.createElement('div');sheet.className='co-chviews';sheet.innerHTML='<div class="co-cvs-head"><b>'+T('من شاهد المنشور','Who saw this post')+'</b><button type="button" data-co="chviewsclose" aria-label="'+E(T('إغلاق','Close'))+'">'+XI+'</button></div><div class="co-cvs-body"><p class="co-notice">'+T('جاري التحميل…','Loading…')+'</p></div>';
 v.appendChild(sheet);
 req('chViews',{post:pid}).then(function(r){
  var b=sheet.querySelector('.co-cvs-body');if(!b)return;
  var vs=(r&&r.viewers)||[],total=(r&&r.total)||0;
  b.innerHTML='<p class="co-cvs-n">'+c(total)+' '+T('شاهدوا المنشور','people saw this post')+'</p>'+(vs.length?vs.map(function(x){return '<div class="co-cvs-row">'+av({id:x.id,name:x.name||T('زائر','Guest'),photo:x.photo},'co-mini',false)+'<div class="co-flex"><b class="co-trunc">'+E(x.name||T('زائر','Guest'))+'</b>'+(x.username?'<span class="co-meta" dir="ltr">@'+E(x.username)+'</span>':'<span class="co-meta">'+T('زائر','Guest')+'</span>')+'</div><small>'+when(x.at)+'</small></div>';}).join(''):'<p class="co-notice">'+T('لسه محدش شاف المنشور.','Nobody has seen this post yet.')+'</p>')
   +((r&&r.more)?'<p class="co-meta">'+T('أول ٥٠ واحد بس.','First 50 only.')+'</p>':'');
 },function(e){var b=sheet.querySelector('.co-cvs-body');if(b)b.innerHTML='<p class="co-notice">'+E(error(e))+'</p>';});
}
function chViewsClose(){var w=document.querySelector('.co-chviews');if(w)w.remove();}
/* تسجيل المشاهدة والمشتركين: مرة واحدة لكل منشور كل ١٢ ساعة، وللمشتركين مرة كل ١٢ ساعة */
function chTrack(){
 try{
  var now=Date.now(),last=+(localStorage.getItem('ch_sub_at')||0);
  if(now-last>43200000){localStorage.setItem('ch_sub_at',String(now));req('chSub',{}).then(function(){},function(){});}
  var seen={};try{seen=JSON.parse(localStorage.getItem('ch_seen')||'{}');}catch(e){}
  var v=document.querySelector('.co-chview');if(!v)return;
  var arts=v.querySelectorAll('article[data-pid]'),changed=false;
  for(var i=0;i<arts.length;i++){var r=arts[i].getBoundingClientRect();if(r.bottom<70||r.top>innerHeight-70)continue;
   var id=arts[i].getAttribute('data-pid'),k='p'+id;
   if(seen[k]&&now-seen[k]<43200000)continue;
   seen[k]=now;changed=true;req('chView',{post:+id}).then(function(){},function(){});}
  if(changed)try{localStorage.setItem('ch_seen',JSON.stringify(seen));}catch(e){}
 }catch(e){}
}
function chEditBox(){var w=document.createElement('div');w.className='co-delwrap';w.innerHTML='<div class="co-delbox"><b>'+T('تعديل القناة','Edit channel')+'</b><input maxlength="48"><textarea rows="5" maxlength="600"></textarea><button type="button">'+T('تغيير الصورة','Change photo')+'</button><button type="button">'+T('حفظ','Save')+'</button><button type="button">'+T('خلفية القناة','Channel wallpaper')+'</button><button type="button">'+T('امسح الخلفية','Remove wallpaper')+'</button><button type="button">'+T('إلغاء','Cancel')+'</button></div>';
 var n=w.querySelector('input'),a=w.querySelector('textarea'),b=w.querySelectorAll('button');n.value=ch.info.name;a.value=ch.info.about;b[0].onclick=function(){w.remove();chFor='photo';pickFile('co-chfile','image/*');};b[1].onclick=function(){req('chEdit',{name:n.value,about:a.value}).then(function(r){w.remove();chSet(r);},chFail);};b[2].onclick=function(){w.remove();chFor='wall';pickFile('co-chfile','image/*');};b[3].onclick=function(){w.remove();req('chEdit',{name:ch.info.name,about:ch.info.about,wall:''}).then(chSet,chFail);};b[4].onclick=function(){w.remove();};document.body.appendChild(w);}
/* شاشة نشر الستوري: معاينة كاملة + تعليق + زر نشر واضح */
var chStoryDraft=null;
function chStoryCompose(src){chStoryDraft={src:src,caption:''};chStoryPaintCompose();}
function chStoryPaintCompose(){var w=document.querySelector('.co-stcompose');
 if(!chStoryDraft){if(w)w.remove();return;}
 if(!w){w=document.createElement('div');w.className='rm-co co-stcompose';document.body.appendChild(w);}
 var d=chStoryDraft;
 w.innerHTML='<img class="stc-bg" alt="" src="'+d.src+'"><div class="stc-scrim"></div>'
 +'<header class="stc-head"><button type="button" class="stc-ib" data-co="stcclose" aria-label="'+E(T('إلغاء','Cancel'))+'">'+XI+'</button><b>'+T('ستوري القناة','Channel story')+'</b><button type="button" class="stc-ib" data-co="stccrop" aria-label="'+E(T('قص الصورة','Crop photo'))+'">'+chIc(CHI.img)+'</button></header>'
 +'<div class="stc-foot"><div class="stc-cap"><textarea id="co-stcap" rows="1" maxlength="140" placeholder="'+E(T('اكتب تعليقًا… (اختياري)','Add a caption… (optional)'))+'"></textarea><span id="co-stcount" class="stc-count">0 / 140</span></div>'
 +'<button type="button" class="stc-send" data-co="stcsend">'+chIc(CHI.send)+'<span>'+T('نشر الستوري','Post story')+'</span></button></div>';
 var ta=w.querySelector('#co-stcap');if(ta)ta.value=d.caption||'';
}
function chStoryComposeClose(){chStoryDraft=null;chStoryPaintCompose();}
var chBusy=false;
function chAct(key,v){var p=ch&&ch.posts.filter(function(x){return String(x.id)===String(v);})[0];
 if(key==='chopen'){chShow();chLoad();chPrefs();chLive();}else if(key==='chbell')chBell();else if(key==='chpic'){if(ch&&ch.info&&photo(ch.info.photo)){var z=document.createElement('div');z.className='co-delwrap';z.innerHTML='<img alt="" style="max-width:100%;width:280px;border-radius:24px" src="'+ch.info.photo+'">';z.onclick=function(){z.remove();};document.body.appendChild(z);}}else if(key==='chclose'){chInfoClose();chStop();var x=document.querySelector('.co-chview');if(x)x.remove();}
 else if(key==='chstory')chStoryOpen(0);else if(key==='chstoryopen')chStoryOpen(+v||0);else if(key==='chstorynext')chStoryNext();else if(key==='chstoryclose')chStoryClose();else if(key==='chistpost'){chFor='story';pickFile('co-chfile','image/*');}else if(key==='chinfo')chInfoOpen();else if(key==='chiback')chInfoClose();else if(key==='chibell')chPrefs({notify:!(chPref.chNotify!==false)});else if(key==='chishare')chShare();else if(key==='chicopy'){try{navigator.clipboard.writeText(CH_LINK);A.toast(T('تم النسخ','Copied'));}catch(e){}}else if(key==='chedit')chEditBox();else if(key==='chimg'){chFor='post';pickFile('co-chfile','image/*');}
 else if(key==='stcclose')chStoryComposeClose();
 else if(key==='stccrop'){var cd=chStoryDraft;if(cd)cropOpen(cd.src,'chstory');}
 else if(key==='stcsend'){var cd2=chStoryDraft;if(!cd2||chBusy)return;var ta=document.getElementById('co-stcap'),cap=ta?ta.value.trim():'';chBusy=true;
  req('chStoryPost',{photo:cd2.src,caption:cap}).then(function(r){chBusy=false;chStoryComposeClose();chSet(r);A.toast(T('تم نشر الستوري','Story posted'));},function(e){chBusy=false;chFail(e);});}
 else if(key==='chcopy'){var cp=ch&&ch.posts.filter(function(x){return String(x.id)===String(v);})[0];chMenuClose();if(cp&&cp.text)copyText(cp.text);}
 else if(key==='chshare'){var sp=ch&&ch.posts.filter(function(x){return String(x.id)===String(v);})[0];chMenuClose();if(sp)copyText((sp.text?sp.text+'\n':'')+CH_LINK);}
 else if(key==='chmenuclose')chMenuClose();
 else if(key==='chviews')chViewsOpen(+v||0);
 else if(key==='chviewsclose')chViewsClose();
 else if(key==='chfxtoggle'){chFxOpen=!chFxOpen;fxPick={p:((ch&&ch.info&&ch.info.fx&&ch.info.fx.particles)||'none'),g:((ch&&ch.info&&ch.info.fx&&ch.info.fx.gifts)||[]).slice()};chInfoClose();chInfoOpen();giftAnimBoot();}
 else if(key==='chfxsave')fxSave('ch');
 else if(key==='chfxclear'){req('chEdit',{name:ch.info.name,about:ch.info.about,fx:null}).then(function(r){chSet(r);chFxOpen=false;chInfoClose();chInfoOpen();A.toast(T('تم المسح','Removed'));},chFail);}
 else if(key==='chwallpick'){chInfoClose();chFor='wall';pickFile('co-chfile','image/*');}
 else if(key==='chwallclear'){chInfoClose();req('chEdit',{name:ch.info.name,about:ch.info.about,wall:''}).then(function(r){chSet(r);A.toast(T('تم مسح الخلفية','Wallpaper removed'));},chFail);}
 else if(key==='chmenu'){var v0=document.querySelector('.co-chview');if(v0&&v0.querySelector('.co-chfloat'))chMenuClose();else chMenu(v);}
 else if(key==='chmod'){if(!p)return;chReset();chEd=p.id;chText=p.text;chShot=photo(p.photo);var t0=document.querySelector('.co-chview textarea');if(t0)t0.value=p.text;chShow();}
 else if(key==='chcancel'){if(chEd)chReset();else{chShot='';}chShow();}
 else if(key==='chsend'){var t=document.querySelector('.co-chview textarea'),text=t.value.trim();if(chBusy||(!text&&!chShot))return;chBusy=true;var a={text:text,photo:chShot};if(chEd)a.id=chEd;
  req('chPost',a).then(function(r){chBusy=false;chReset();chSet(r);},function(e){chBusy=false;chFail(e);});}
 else if(key==='chpin'){req('chPin',{id:+v}).then(chSet,chFail);}else if(key==='chjump'){var art=document.querySelector('.co-chview article.chpinned');if(art&&art.scrollIntoView)art.scrollIntoView({block:'center'});}else if(key==='chdel')appAsk(T('حذف المنشور؟','Delete post?'),function(){req('chDel',{id:+v}).then(function(r){if(chEd===+v)chReset();chSet(r);},chFail);});}
function messages(){var g=d.group,h=d.history;try{window.__coMembers=function(){return (d.group&&d.group.members)||[];};cbgInit();window.__coAv=av;}catch(e){}var wall=photo(g&&g.wall), msgs=h?h.messages:[], last=msgs.length?msgs[msgs.length-1]:null;
 if(g&&h){var prev=d.seen&&d.seen[g.id],cur={};
  msgs.forEach(function(m){cur[m.id]=m.text==null?'gone':'live';});
  animIn={};animOut={};if(window.__rmTitleSync)window.__rmTitleSync();
  if(prev){msgs.forEach(function(m){var was=prev[m.id];if(!was&&cur[m.id]==='live')animIn[m.id]=1;if(was==='live'&&cur[m.id]==='gone')animOut[m.id]=1;});}
  d.seen=d.seen||{};d.seen[g.id]=cur;}
 if(!g)return '<header class="co-chathead">'+btn(A.ic('back'),'chatBack','co-icon','aria-label="'+T('رجوع','Back')+'"')+''+'<div class="co-chatname">'+T('محادثة المجموعة','Group chat')+'</div></header><div class="co-chat"><div class="co-history"><p class="co-notice co-chatempty">'+T('جاري التحميل…','Loading…')+'</p></div></div>';
 var time=function(at){return new Date(at).toLocaleTimeString(T(false,true)?'en':'ar-EG',{hour:'numeric',minute:'2-digit'});};
 var activity=headSub(g);
 var lastDay='';
 var others=Math.max(1,(h&&h.members?h.members:2)-1);
 var gone=lsList('co_hidden');var list=msgs.filter(function(m){return gone.indexOf(String(m.id))<0;}).map(function(m){if(m.text==null)m.media=null;var day=new Date(m.at).toDateString(),sep=day===lastDay?'':'<div class="co-date"><span>'+E(dayLabel(m.at))+'</span></div>';lastDay=day;var has=m.text!=null,author=m.author||(h.authors||{})[m.author_id]||{id:m.author_id,name:T('عضو','Member')};
 var reacted=has?(m.reactions||[]).map(function(r){return '<button class="co-rx" type="button" aria-label="'+E(r.emoji)+'" aria-pressed="'+!!r.mine+'" data-co="'+E('react:'+m.id+':'+r.emoji)+'">'+rxImg(r.emoji)+n(r.count)+'</button>';}).join(''):'';
 var picker=has&&rx===m.id?'<div class="ai-pk" role="group" aria-label="'+T('اختر تفاعلًا','Choose a reaction')+'">'+AI_RX.map(function(r){return btn(rxImg(r),'react:'+m.id+':'+r,'','aria-label="'+E(r)+'"');}).join('')+'</div>':'';
 var pinned=!!(h.pins||[]).find(function(p){return p.id===m.id;});
 var quote=m.reply?(function(){var rq=m.reply,md=rq.media&&rq.media.url?'<img class="co-quote-th" alt="" loading="lazy" src="'+E(rq.media.url)+'">':'';
 var lb=rq.text!=null?rq.text:(rq.media?(rq.media.kind==='sticker'?T('ملصق','Sticker'):rq.media.kind==='photo'?T('صورة','Photo'):rq.media.kind==='video'?T('فيديو','Video'):T('رسالة صوتية','Voice message')):T('رسالة محذوفة','Message deleted'));
 return '<button type="button" class="co-quote'+(md?' co-quote-m':'')+'" data-co="'+E('jump:'+rq.id)+'"><b style="--nc:'+nameColor(rq.author.id)+'">'+(my&&rq.author.id===my.id?T('أنت','You'):E(rq.author.name)+vf(rq.author))+'</b>'+(md?'<span class="co-quote-row">'+md+'<span class="co-trunc">'+E(lb)+'</span></span>':'<span class="co-trunc">'+E(lb)+'</span>')+'</button>';})():'';
 var own=!!(my&&author.id===my.id);
 var mediaOnly=!!(m.media&&m.media.url&&(m.media.kind==='sticker'||m.media.kind==='photo')&&(m.text==null||!String(m.text).trim())&&!m.reply);
 var opts=mediaOnly?('<span class="co-msgtime co-mcap">'+time(m.at)+((own&&m.seq)?tickHTML(m):'')+'</span><button type="button" class="co-more co-more-media" data-co="msgmenu:'+m.id+'" aria-label="'+T('خيارات الرسالة','Message options')+'">⋯</button>'):has?'<span class="co-msgtime">'+time(m.at)+((own&&m.seq)?tickHTML(m):'')+(m.edited?' · '+T('عُدّلت','edited'):'')+'<button type="button" class="co-more" data-co="msgmenu:'+m.id+'" aria-label="'+T('خيارات الرسالة','Message options')+'">⋯</button></span>':'<span class="co-msgtime">'+time(m.at)+'</span>';
 var mine=(author.id===my.id);
 var emo=has&&(!m.kind||m.kind==='text')&&emojiOnly(m.text);
 var cardHTML='<div class="co-card'+(has&&m.media?' co-k-'+m.media.kind:'')+(mediaOnly?' co-mediaonly':'')+(has&&m.media&&m.text&&(m.media.kind==='photo'||m.media.kind==='video')?' co-capt':'')+(has&&m.kind&&m.kind!=='text'&&m.kind!=='poll'?' co-holy':'')+(emo?' co-emoji':'')+'">'+(author.id===my.id?'':'<b class="co-title co-sender" style="color:'+nameColor(author.id)+'">'+E(author.name)+vf(author)+'</b>')+quote+(m.media&&m.media.kind==='sticker'&&m.media.url?'<figure class="co-mstick"><img alt="" src="'+E(m.media.url)+'" loading="lazy"></figure>':'')+(m.media&&m.media.kind==='voice'&&m.media.url?voiceHTML(m):'')+(m.media&&m.media.kind==='video'&&m.media.url&&!held(m)?'<button type="button" class="co-vd" data-co="vd:'+m.id+'" aria-label="'+T('شغّل الفيديو','Play video')+'"><video muted playsinline preload="none" src="'+E(m.media.url)+'#t=0.1"></video><span class="co-vdplay">'+PLAY+'</span><span class="co-vdmeta" dir="ltr">'+dur(m.media.ms)+' · '+mb(m.media.bytes)+'</span></button>':'')+(m.media&&m.media.kind==='photo'&&m.media.url&&!held(m)?'<figure class="co-mpic"><button type="button" class="co-mpicbtn" data-co="viewmsg:'+E(m.id)+'"><img alt="" src="'+E(m.media.url)+'" loading="lazy"></button><figcaption dir="ltr">'+mb(m.media.bytes)+' '+(m.media.hd?' · HD':'')+'</figcaption></figure>':'')+(has&&m.media&&m.media.url&&held(m)?holdHTML(m):'')+(mediaOnly?'':'<p dir="auto"'+(has&&m.kind&&m.kind!=='text'&&m.kind!=='poll'?' class="sp-q"':'')+'>'+(has?hl(m.text):(m.media?T('صورة','Photo'):T('رسالة محذوفة','Message deleted')))+'</p>')+(has&&m.kind&&m.kind!=='text'&&m.kind!=='poll'?'<p class="co-meta">'+(m.kind==='ayah'?T('آية','Verse'):m.kind==='dhikr'?T('ذكر','Dhikr'):T('دعاء','Dua'))+(m.src?' · '+E(m.src):'')+'</p>':'')+(m.poll?pollCard(m.poll):'')+(reacted?'<div class="co-reacts">'+reacted+'</div>':'')+picker+opts+'</div>';
 var avHTML=av(author,'co-mini',true);
 return sep+'<article class="co-msg '+(mine?'mine':'')+(animIn[m.id]?' co-in':'')+(animOut[m.id]?' co-out':'')+'" data-id="'+m.id+'" style="direction:ltr;flex-direction:row;flex-wrap:nowrap;align-items:flex-start;gap:6px;justify-content:'+(mine?'flex-end':'flex-start')+'">'+(mine?cardHTML+avHTML:avHTML+cardHTML)+'</article>';
 }).join('')+upHTML();
 return '<header class="co-chathead">'+btn(A.ic('back'),'chatBack','co-icon','aria-label="'+T('رجوع','Back')+'"')+''+(g.kind&&g.kind!=='dm'&&g.kind!=='channel'
  ?('<button type="button" class="co-chatwho co-capco co-capav" data-co="ginfo" aria-label="'+E(g.name)+'">'+av(g)+'</button>'
    +'<button type="button" class="co-chatwho co-capco co-capnm" data-co="ginfo"><span class="co-flex"><b class="co-chatname co-title co-trunc">'+E(g.name)+'</b>'+'<span class="co-meta" id="co-chatsub">'+E(activity)+'</span></span></button>')
  :('<button type="button" class="co-chatwho" data-co="ginfo">'+av(g)+'<span class="co-flex"><b class="co-chatname co-title co-trunc">'+E(g.name)+'</b>'+'<span class="co-meta" id="co-chatsub">'+E(activity)+'</span></span></button>'))+'<div class="co-chatacts">'+(g.kind==='dm'?'':btn(A.ic('coBook'),'khatma','co-icon','aria-label="'+T('الختمة','Khatma')+'"'))+(btn('<svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="12" cy="5.4" r="1.95"/><circle cx="12" cy="12" r="1.95"/><circle cx="12" cy="18.6" r="1.95"/></svg>','chatmenu','co-icon','aria-label="'+T('خيارات المحادثة','Chat options')+'" aria-expanded="'+(chatmenu?'true':'false')+'"')+(g.role==='owner'&&g.kind!=='dm'?pPick('co-gphoto')+pPick('co-wall'):''))+'</div></header>'+((h&&h.pins&&h.pins.length)?'<button type="button" class="co-pinbar" data-co="'+E('jump:'+h.pins[0].id)+'"><b>'+T('مثبّت','Pinned')+(h.pins.length>1?' ('+c(h.pins.length)+')':'')+'</b><span class="co-trunc">'+E(h.pins[0].text||'')+'</span></button>':'')+'<div id="co-chatlog" class="co-chat" role="log" aria-label="'+T('رسائل المجموعة','Group messages')+'"'+(wall?' style="--bn:url('+wall+')"':'')+'><div class="co-history">'+(h&&h.before?btn(T('رسائل أقدم','Older messages'),'older','co-full'):'')+(list||'<p class="co-notice co-chatempty">'+T('لا توجد رسائل بعد.','No messages yet.')+'</p>')+'<div id="co-typing" class="co-typing" hidden></div></div></div>'+(h&&h.muted?'<p class="co-notice co-chatmute">'+error('muted')+'</p>':(rec?'<div class="co-replybar"><div class="co-flex"><b class="co-title">'+T('جارٍ التسجيل…','Recording…')+'</b><span class="co-meta" id="co-rect">'+dur(0)+'</span></div><button type="button" class="co-b" data-co="recStop">'+T('إرسال','Send')+'</button><button type="button" class="co-b co-icon" data-co="recCancel" aria-label="'+T('إلغاء','Cancel')+'">'+XI+'</button></div>':'')+(editing?'<div class="co-replybar"><div class="co-flex"><b class="co-title co-trunc">'+T('تعديل الرسالة','Editing message')+'</b><span class="co-meta co-trunc">'+E(draft)+'</span></div><button type="button" class="co-b co-icon" data-co="cancelEdit" aria-label="'+T('إلغاء التعديل','Cancel edit')+'">'+XI+'</button></div>':'')+(replyTo?'<div class="co-replybar'+(emoOpen?' emo':'')+'">'+(emoOpen?'<div class="co-emos">'+['😀','😂','😍','🥰','😊','😉','😢','😭','😮','😡','👍','👏','🙏','🤲','❤️','🔥','🌹','✨','🎉','🌙'].map(function(x){return '<button type="button" data-co="emoins:'+x+'">'+x+'</button>';}).join('')+'</div>':'')+'<div class="co-flex"><b class="co-title co-trunc" style="color:'+nameColor(replyTo.id||'')+'">'+(my&&replyTo.aid===my.id?T('أنت','You'):E(replyTo.name)+vf({id:replyTo.aid,name:replyTo.name}))+'</b><span class="co-meta co-trunc">'+E(replyTo.text==null?T('رسالة محذوفة','Message deleted'):replyTo.text)+'</span></div><button type="button" class="co-rstk co-remo" data-co="remoji" aria-label="'+T('إيموجي','Emoji')+'">'+'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M8.500 14.500c1 1.300 2.200 2 3.500 2s2.500-.7 3.500-2M9 9.500v.5M15 9.500v.5"/></svg></button><button type="button" class="co-rstk" data-co="stickers" aria-label="'+T('رد بملصق','Reply with sticker')+'"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M20 12.5V7a3 3 0 0 0-3-3H7a3 3 0 0 0-3 3v10a3 3 0 0 0 3 3h5.500zM12.500 20c0-4.500 3-7.500 7.500-7.500M8.500 9.500v.5M15.500 9.500v.5M9 14c.8.7 1.700 1 2.700 1"/></svg></button><button type="button" class="co-b co-icon" data-co="cancelReply" aria-label="'+T('إلغاء الرد','Cancel reply')+'">'+XI+'</button></div>':'')+(picker?pickPanel():'')+(emojiOpen?emojiPanel():'')
+'<form id="co-compose" class="co-compose'+(draft.trim()?' typing':'')+'"><button type="button" class="co-cb co-plus" data-co="plus" aria-expanded="'+!!plus+'" aria-label="'+T('المزيد','More')+'"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 5v14M5 12h14"/></svg></button><textarea id="co-draft" class="co-text" rows="1" aria-label="'+T('رسالة','Message')+'" maxlength="1000" placeholder="'+T('اكتب رسالة…','Write a message…')+'">'+E(draft)+'</textarea><button type="button" class="co-cb co-mic'+(rec?' co-recon':'')+'" data-co="'+(rec?'recStop':'rec')+'" aria-label="'+T('رسالة صوتية','Voice message')+'">'+MIC+'</button><button type="submit" class="co-cb co-send" aria-label="'+T('إرسال','Send')+'"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 19V5.5M6 11.5l6-6 6 6" stroke-width="2.4"/></svg></button></form>'+'<div id="co-msug" class="co-msug" hidden></div>'+(cbgSheet?cbgSheetHTML():''));}

function achievements(){var a=d.achievements;if(!a)return head(T('الإنجازات','Achievements'),'', 'coStar');
 var badges=(a.badges||[]).map(function(b){return '<div class="co-badge'+(b.earned?' on':'')+'"><span class="co-badge-ic">'+A.ic(b.earned?'coStar':'coLock')+'</span><b>'+T(b.label,b.id==='first_part'?'First part':b.id==='first_khatma'?'First khatma':'5 khatmas')+'</b>'+small(b.earned&&b.at?new Date(b.at).toLocaleDateString(T(false,true)?'en':'ar-EG'):T('لم تكتمل','Not yet'))+'</div>';}).join('');
 var hist=(a.history||[]).map(function(g){return '<button type="button" class="co-chatrow co-item" data-co="'+E('khatmaFrom:'+g.id)+'"><span class="co-flex"><b class="co-title co-trunc">'+E(g.name)+'</b><span class="co-meta">'+String(g.members)+' '+T('مشاركين','participants')+'</span></span><span class="co-when">'+when(g.completed_at)+'</span></button>';}).join('');
 return head(T('الإنجازات','Achievements'),T('حصيلتك في الختمات','Your khatma record'),'coStar')+'<div class="co-hero"><div class="co-kicker">'+T('إجمالي','TOTAL')+'</div><div class="co-row co-between"><h2>'+String(a.parts||0)+' '+T('جزء','parts')+'</h2><b>'+String(a.khatmas||0)+' '+T('ختمة','khatmas')+'</b></div></div><h2 class="co-section">'+T('الشارات','Badges')+'</h2><div class="co-badges">'+badges+'</div><h2 class="co-section">'+T('سجل الختمات','Khatma history')+'</h2><div class="card">'+(hist||'<p class="co-meta">'+T('لم تُكمل ختمة بعد.','No completed khatma yet.')+'</p>')+'</div>';}
function tadabburPage(){var t=d.tadabbur||[];
 var list=t.map(function(x){return '<div class="card"><div class="co-row">'+av(x.author,'co-mini',true)+'<div class="co-flex"><b class="co-title co-trunc">'+E(x.author.name)+vf(x.author)+'</b>'+small(E(x.ref||'')+(x.at?' · '+when(x.at):''))+'</div></div><p dir="auto" style="margin:6px 0 0">'+E(x.text)+'</p></div>';}).join('');
 return head(T('مجلس التدبر','Reflection board'),T('مناقشة معاني الآيات وفوائدها','Discuss meanings and lessons'),'coBook')+'<div class="card"><div class="co-fld"><label for="co-tref">'+T('الآية أو الموضوع','Ayah or topic')+'</label><input class="co-in" id="co-tref" maxlength="60" placeholder="'+T('مثال: الفاتحة 5','e.g. Al-Fatihah 5')+'"></div><div class="co-fld"><label for="co-ttext">'+T('تدبرك','Your reflection')+'</label><textarea class="co-text" id="co-ttext" maxlength="600"></textarea></div>'+btn(T('انشر','Post'),'tpost','co-primary co-full')+'</div>'+(list||empty(T('لا توجد مشاركات بعد.','No posts yet.')))+'<p class="co-meta">'+T('تعتمد المناقشة على ما ورد في التفاسير المعتمدة، ولا يوجد نص من عندنا.','Discussion relies on recognised tafsir; no text is authored here.')+'</p>';}
function board(){var g=d.group,k=d.progress;if(!g||!k)return head(T('لوحة الإنجاز','Completion board'),'', 'coStar');
 var days=g.created_at?Math.max(1,Math.ceil(((k.members&&k.members.length?Date.now():Date.now())-(g.created_at||Date.now()))/86400000)):1;
 return '<section class="co-board" id="co-board"><div class="co-board-in"><div class="co-kicker">'+T('لوحة إنجاز الختمة','KHATMA COMPLETION')+'</div><h1>'+E(g.name)+'</h1>'+(g.dedication_name?'<p class="co-board-ded">'+T('إهداءً لروح ','Dedicated to ')+E(g.dedication_name)+'</p>':'')+'<div class="co-board-stats"><div><b>'+String(g.member_count||0)+'</b><span>'+T('مشاركين','participants')+'</span></div><div><b>'+String(k.completed)+' / 30</b><span>'+T('جزء','parts')+'</span></div><div><b>'+String(days)+'</b><span>'+T('يوم','days')+'</span></div></div>'+(g.dedication_dua?'<p class="co-board-dua" dir="auto">'+E(g.dedication_dua)+'</p>':'')+'<p class="co-board-foot">'+T('تقبّل الله منا ومنكم','May Allah accept from us and from you')+'</p></div></section><div class="co-actions">'+btn(T('رجوع للختمة','Back to khatma'),'khatma','co-primary')+'</div>';}
/* ===== لوحة الإدارة داخل التطبيق (للمالك فقط، والتحقق النهائي على السيرفر) ===== */
var ADM={q:'',users:null,busy:0,sel:null},ADMT=null;
function admAgo(ts){ts=Number(ts)||0;if(!ts)return T('غير معروف','Unknown');var m=Math.max(0,Math.round((Date.now()-ts)/60000));
 if(m<1)return T('الآن','now');if(m<60)return m+' '+T('دقيقة','min');var h=Math.round(m/60);if(h<24)return h+' '+T('ساعة','h');var dd=Math.round(h/24);return dd+' '+T('يوم','d');}
function admDate(ts){ts=Number(ts)||0;if(!ts)return T('غير معروف','Unknown');try{var d=new Date(ts);return d.getDate()+'/'+(d.getMonth()+1)+'/'+d.getFullYear();}catch(e){return T('غير معروف','Unknown');}}
function admLoad(q){
 if(q!==undefined)ADM.q=String(q||'');
 ADM.busy=1;ADM.err=0;admPaint();
 req('adminUsers',{q:ADM.q}).then(function(r){ADM.busy=0;ADM.err=0;ADM.users=(r&&r.users)||[];admPaint();},function(e){ADM.busy=0;ADM.err=1;ADM.users=[];admPaint();});
}
function admRow(u){
 var on=ADM.sel===u.id;
 return '<button type="button"'+(on?' class="on"':'')+' data-adm="sel:'+E(u.id)+'">'
  +'<span class="co-flex" style="align-items:center;gap:10px;min-width:0">'+av({id:u.id,name:u.name,photo:u.img},'co-mini')
  +'<span style="min-width:0"><b class="co-trunc">'+E(u.name||u.username||T('بدون اسم','No name'))+'</b><small class="co-meta" style="display:block">@'+E(u.username||'—')+' · '+c(u.points||0)+' '+T('نقطة','pts')+'</small></span></span>'
  +'<i class="co-chev" aria-hidden="true"></i></button>';
}
function admPaint(){var box=node('adm-list');if(!box)return;
 if(ADM.busy){box.innerHTML='<p class="co-meta">'+(window.__rmSpin?window.__rmSpin('sm'):T('جارٍ التحميل…','Loading…'))+'</p>';return;}
 if(ADM.err){box.innerHTML='<p class="co-meta">'+T('تعذّر تحميل الأعضاء. اتأكد من الاتصال وحاول تاني.','Could not load members. Check your connection and try again.')+'</p>'+btn(T('حاول مرة أخرى','Try again'),'adminretry','co-full');return;}
 if(!ADM.users||!ADM.users.length){box.innerHTML='<p class="co-meta">'+T('مفيش مستخدمين بالاسم ده.','No users match.')+'</p>';return;}
 box.innerHTML=ADM.users.map(admRow).join('');
}
function admCard(u){
 var b=function(t,act,cls){return '<button type="button" class="co-b '+(cls||'')+'" data-adm="'+act+'">'+t+'</button>';};
 return '<div class="card" style="margin-top:10px">'
  +'<div class="co-flex" style="align-items:center;gap:10px">'+av({id:u.id,name:u.name,photo:u.img},'co-mini')
  +'<div style="min-width:0"><b class="co-trunc" style="display:block">'+E(u.name||'')+'</b><small class="co-meta">@'+E(u.username||'—')+' · '+E(u.email||'')+'</small></div></div>'
  +'<div class="co-grid2" style="margin-top:10px">'
  +'<div class="co-kv"><i>'+T('النقاط','Points')+'</i><b>'+c(u.points||0)+'</b></div>'
  +'<div class="co-kv"><i>'+T('الترتيب','Rank')+'</i><b>'+(u.rank?('#'+c(u.rank)):'—')+'</b></div>'
  +'<div class="co-kv"><i>'+T('الموقع','Location')+'</i><b>'+E(u.locName||T('محدّدش موقعه','Not set'))+'</b></div>'
  +'<div class="co-kv"><i>'+T('آخر ظهور','Last seen')+'</i><b>'+E(admAgo(u.last))+'</b></div>'
  +'<div class="co-kv"><i>'+T('تاريخ الانضمام','Joined')+'</i><b>'+E(admDate(u.created))+'</b></div>'
  +'<div class="co-kv"><i>'+T('المجموعات','Groups')+'</i><b>'+c(u.groups||0)+'</b></div>'
  +'</div>'
  +(u.locName?'<p class="co-meta" style="margin:6px 0 0">'+E(T('إحداثيات: ','Coords: '))+E(u.locTxt||'')+'</p>':'')
  +'<p class="co-meta" style="margin:6px 0 0">'+E(T('الحالة: ','Status: '))+(u.lbOff?T('مخفي من المتسابقين','Hidden from leaderboard'):T('ظاهر في المتسابقين','On the leaderboard'))+(u.banned?(' · '+T('محظور','Banned')):'')+'</p>'
  +'<h3 class="co-section" style="margin-top:14px">'+T('النقاط','Points')+'</h3>'
  +'<div class="co-actions" style="flex-wrap:wrap">'+b('+١٠','pts:'+u.id+':10','co-primary')+b('+٥٠','pts:'+u.id+':50')+b('−١٠','pts:'+u.id+':-10')+b('−٥٠','pts:'+u.id+':-50')+b(T('تصفير','Reset'),'zero:'+u.id,'co-danger')+'</div>'
  +'<h3 class="co-section" style="margin-top:14px">'+T('الظهور والحظر','Visibility & ban')+'</h3>'
  +'<div class="co-actions" style="flex-wrap:wrap">'+(u.lbOff?b(T('إرجاع للمتسابقين','Back to leaderboard'),'lb:'+u.id+':0','co-primary'):b(T('إخفاء من المتسابقين','Hide from leaderboard'),'lb:'+u.id+':1'))+(u.banned?b(T('فك الحظر','Unban'),'ban:'+u.id+':0','co-primary'):b(T('حظر','Ban'),'ban:'+u.id+':1','co-danger'))+'</div>'
  +'<button type="button" class="co-b" data-adm="close" style="margin-top:12px;width:100%">'+T('إغلاق البطاقة','Close')+'</button>'
  +'</div>';
}
function admin(){
 var a=d.moderation||{};
 var sel=null;if(ADM.sel&&ADM.users)for(var i=0;i<ADM.users.length;i++)if(ADM.users[i].id===ADM.sel)sel=ADM.users[i];
 return head(T('الإدارة','Admin'),T('للمالك فقط','Owner only'),'coChat')
  +'<h2 class="co-section">'+T('المستخدمون','Users')+'</h2>'
  +'<div class="card"><input class="co-in" id="adm-q" type="search" placeholder="'+E(T('ابحث بالاسم أو @اسم المستخدم','Search by name or @username'))+'" value="'+E(ADM.q)+'" autocomplete="off">'
  +'<div id="adm-list" style="margin-top:8px">'+((ADM.users&&ADM.users.length)?ADM.users.map(admRow).join(''):(ADM.err?'<p class="co-meta">'+T('تعذّر تحميل الأعضاء.','Could not load members.')+'</p>'+btn(T('حاول مرة أخرى','Try again'),'adminretry','co-full'):'<p class="co-meta">'+(window.__rmSpin?window.__rmSpin('sm'):T('جارٍ التحميل…','Loading…'))+'</p>'))+'</div></div>'
  +(sel?admCard(sel):'')
  +'<h2 class="co-section">'+T('الكلمات الممنوعة','Blocked words')+'</h2><div class="card">'+field('co-word',T('أضف كلمة','Add a word'),'','',50)+btn(T('أضف','Add'),'addWord','co-primary')+((a.words||[]).map(function(w){return '<div class="co-row co-item co-between"><b>'+E(w)+'</b>'+btn(T('حذف','Remove'),'removeWord:'+w,'co-danger')+'</div>';}).join(''))+'</div>'
  +'<h2 class="co-section">'+T('البلاغات','Reports')+'</h2>'+(((a.reports||[]).length)?(a.reports||[]).map(function(r){return '<div class="card"><b>'+E(r.group_name||'')+'</b>'+small(E(r.reason||''))+'<p dir="auto">'+E(r.text||'')+'</p><div class="co-actions">'+(r.message_id&&!r.removed?btn(T('احذف الرسالة','Delete message'),'modDelete:'+r.id,'co-danger'):'')+btn(T('إغلاق البلاغ','Close report'),'resolve:'+r.id)+'</div></div>';}).join(''):'<p class="co-meta">'+T('لا بلاغات مفتوحة.','No open reports.')+'</p>');
}
function admAct(act){
 var p=act.split(':'),k=p[0],id=p[1],val=p[2];
 if(k==='sel'){ADM.sel=id;draw();return;}
 if(k==='close'){ADM.sel=null;draw();return;}
 var u=null;for(var i=0;i<(ADM.users||[]).length;i++)if(ADM.users[i].id===id)u=ADM.users[i];
 if(!u)return;
 var who=u.name||u.username||'';
 if(k==='pts'){
  var n=Number(val)||0;
  appAsk(T('تعديل نقاط ','Change points for ')+who+' بمقدار '+n+'؟',function(){
   run('adminPoints',{person:id,delta:n},function(){A.toast(T('تم تعديل النقاط','Points updated'));ADM.sel=id;admLoad();});
  });
  return;
 }
 if(k==='zero'){
  appAsk(T('تصفير نقاط ','Reset points for ')+who+'؟',function(){
   var cur=Number(u.points)||0;
   run('adminPoints',{person:id,delta:-cur},function(){A.toast(T('تم تصفير النقاط','Points reset'));ADM.sel=id;admLoad();});
  });
  return;
 }
 if(k==='lb'){
  var off=val==='1';
  appAsk(off?(T('إخفاء ','Hide ')+who+T(' من لوحة المتسابقين؟',' from the leaderboard?')):(T('إرجاع ','Return ')+who+T(' إلى لوحة المتسابقين؟',' to the leaderboard?')),function(){
   run('adminRace',{person:id,off:off},function(){A.toast(T('تم','Done'));ADM.sel=id;admLoad();});
  });
  return;
 }
 if(k==='ban'){
  var on=val==='1';
  appAsk(on?(T('حظر ','Ban ')+who+T(' من استخدام التطبيق؟',' from using the app?')):(T('فك الحظر عن ','Unban ')+who+'؟'),function(){
   run('adminBan',{email:u.email||'',device:'',reason:on?T('حظر من لوحة الإدارة','Banned by an admin'):'',remove:!on},function(){A.toast(T('تم','Done'));ADM.sel=id;admLoad();});
  });
  return;
 }
}
document.addEventListener('click',function(e){var b=e.target.closest&&e.target.closest('[data-adm]');if(!b)return;e.preventDefault();admAct(b.getAttribute('data-adm'));});
document.addEventListener('input',function(e){if(!e.target||e.target.id!=='adm-q')return;if(ADMT)clearTimeout(ADMT);var v=e.target.value;ADMT=setTimeout(function(){ADMT=null;admLoad(v);},350);});

var templates={coHub:home,coUser:setup,coProfile:profile,coGroup:group,coKhatma:khatma,coChat:messages,coInfo:groupInfo,coSearch:searchPage,coAdmin:admin,coAch:achievements,coBoard:board,coTad:tadabburPage,coWird:wirdPage,coTasbih:tasbihPage,coStory:storyPage,coStoryPost:storyPostPage,coStoryArchive:storyArchivePage};
function nameColor(id){
 var P=['#0f7a5a','#0e7490','#1d4ed8','#6d28d9','#92400e','#b45309','#0f766e','#7c2d12'],h=0;
 id=String(id||'');for(var i=0;i<id.length;i++)h=(h*31+id.charCodeAt(i))|0;
 return P[Math.abs(h)%P.length];
}
function dayIdx(len){return len?Math.floor(Date.now()/86400000)%len:0;}
function dailyCards(){
 var kit=A.communityKit,out='';
 try{
  var hd=kit.hadith?kit.hadith():null;
  if(hd)out+='<h2 class="co-section">'+T('حديث اليوم','Hadith of the day')+'</h2><div class="card"><p dir="auto" class="co-dua">'+E(hd.text)+'</p><p class="co-meta">'+E(hd.rawi)+(hd.src?' · '+E(hd.src):'')+(hd.grade?' · '+E(hd.grade):'')+'</p></div>';
  var ds=kit.duas?kit.duas():null;
  if(ds&&ds.length){var du=ds[dayIdx(ds.length)];out+='<h2 class="co-section">'+T('دعاء اليوم','Dua of the day')+'</h2><div class="card"><b>'+E(du.h)+'</b><p dir="auto" class="co-dua">'+E(du.t)+'</p><p class="co-meta">'+E(du.s||'')+'</p></div>';}
  var ab=kit.asbab?kit.asbab():null;
  var q=TAFSIR_Q[dayIdx(TAFSIR_Q.length)],sn=kit.surahName?kit.surahName(q[0]):'',at=kit.ayah?kit.ayah(q[0],q[1]):'';
  var occ=null;
  if(ab)for(var i=0;i<ab.length;i++)if(ab[i].s&&sn&&String(ab[i].s).indexOf(sn)>=0){occ=ab[i];break;}
  out+='<h2 class="co-section">'+T('فائدة تدبرية','Reflection of the day')+'</h2><div class="card"><p dir="auto" class="co-dua">'+E(at)+'</p><p class="co-meta">'+T('سورة ','Surah ')+E(sn)+' · '+T('الآية ','Ayah ')+c(q[1])+'</p><div id="co-fadl-tafsir"><p class="co-meta">'+(window.__rmSpin?window.__rmSpin('sm'):'…')+'</p></div>'+(occ?'<p dir="auto" class="co-fadl">'+E(occ.b)+'</p><p class="co-meta">'+T('سبب النزول: ','Occasion of revelation: ')+E(occ.src||'')+'</p>':'')+'</div>';
  loadTafsir(q);
 }catch(e){}
 return out;
}
function wirdCard(){
 var w=d.wird;
 if(!w)return '<div class="card co-row co-between"><b>'+T('ورد اليوم','Daily wird')+'</b>'+btn(T('افتح','Open'),'wird')+'</div>';
 var pct=Math.min(100,Math.round(w.pages*100/Math.max(1,w.target)));
 return '<div class="card"><div class="co-row co-between"><div><div class="co-kicker">'+T('ورد اليوم','TODAY’S WIRD')+'</div><b>'+c(w.pages)+' '+T('من','of')+' '+c(w.target)+' '+T('صفحات','pages')+'</b></div>'+(w.done?'<span class="co-pill co-ok">'+T('تم','Done')+'</span>':'<span class="co-pill">'+c(w.challenge.days)+' '+T('من','of')+' '+c(30)+' '+T('يوم','days')+'</span>')+'</div>'
  +'<div class="co-bar" role="progressbar" aria-valuenow="'+pct+'" aria-valuemin="0" aria-valuemax="100"><i style="width:'+pct+'%"></i></div>'
  +'<p class="co-meta">'+(w.remind_at?T('تذكير كل يوم ','Daily reminder ')+'<bdi dir="ltr">'+E(w.remind_at)+'</bdi>':T('لا يوجد تذكير مضبوط','No reminder set'))+'</p>'
  +'<div class="co-actions">'+btn('<bdi dir="ltr">+1</bdi>','wlog:1','co-primary')+btn(T('الورد','Wird'),'wird')+btn(A.ic('coStar')+T('السبحة','Tasbih'),'tasbih')+'</div></div>';
}
function wirdPage(){
 var w=d.wird;
 if(!w)return head(T('ورد اليوم','Daily wird'),'', 'coStar')+empty(T('تعذّر تحميل الورد.','Could not load the wird.'),btn(T('إعادة المحاولة','Retry'),'refresh'));
 var pct=Math.min(100,Math.round(w.pages*100/Math.max(1,w.target)));
 var grid=(w.days||[]).map(function(x){return '<span class="co-day'+(x.done?' on':'')+'">'+c(Number(String(x.day).slice(8,10)))+'</span>';}).join('');
 return head(T('ورد اليوم','Daily wird'),T('قراءة يومية ثابتة مع تذكير','A steady daily portion with a reminder'),'coStar')
  +'<div class="co-hero"><div class="co-kicker">'+T('اليوم','TODAY')+'</div><div class="co-row co-between"><h2>'+c(w.pages)+' '+T('من','of')+' '+c(w.target)+' '+T('صفحات','pages')+'</h2><b>'+c(pct)+(T(false,true)?'%':'٪')+'</b></div><div class="co-bar" role="progressbar" aria-valuenow="'+pct+'" aria-valuemin="0" aria-valuemax="100"><i style="width:'+pct+'%"></i></div>'
  +(w.done?'<p class="co-meta co-ok">'+T('تم تسجيل ورد اليوم، تقبّل الله.','Today’s portion is complete.')+'</p>':'')
  +'<div class="co-actions">'+btn('<bdi dir="ltr">+1</bdi>','wlog:1','co-primary')+btn('<bdi dir="ltr">+2</bdi>','wlog:2')+btn('<bdi dir="ltr">+5</bdi>','wlog:5')+'</div></div>'
  +'<h2 class="co-section">'+T('تحدي ٣٠ يوم','The 30-day challenge')+'</h2><div class="card"><div class="co-row co-between"><b>'+c(w.challenge.days)+' '+T('من','of')+' '+c(30)+' '+T('يوم','days')+'</b><span class="co-pill">'+T('أطول سلسلة ','Streak ')+c(w.streak)+'</span></div><div class="co-days">'+(grid||small(T('لا توجد أيام مسجلة بعد.','No days recorded yet.')))+'</div><p class="co-meta">'+T('تُفتح الشارة عند إكمال 30 يومًا متتالية.','The badge unlocks at 30 days in a row.')+'</p></div>'
  +'<h2 class="co-section">'+T('الإعداد','Settings')+'</h2><div class="card"><div class="co-fld"><label for="co-wtarget">'+T('عدد الصفحات يوميًا','Pages per day')+'</label><input class="co-in" id="co-wtarget" type="number" min="1" max="20" inputmode="numeric" value="'+c(w.target)+'" dir="ltr"></div><div class="co-fld"><label for="co-wremind">'+T('موعد التذكير','Reminder time')+'</label><input class="co-in" id="co-wremind" type="time" value="'+E(w.remind_at||'')+'" dir="ltr"></div>'+action(T('احفظ','Save'),'wsave')+'<p class="co-meta">'+T('يصلك التذكير كإشعار من التطبيق مثل بقية إشعارات رفيق.','The reminder arrives as a normal Rafiq notification.')+'</p></div>';
}
function tasbihPage(){
 var t=d.tasbih,inner='';
 try{inner=A.communityKit.beads?A.communityKit.beads():'';}catch(e){}
 var total=t?c(t.total):'0',mine=t?c(t.mine):'0';
 return '<div class="card co-gt"><div class="co-row co-between"><div><div class="co-kicker">'+T('مجموع الختمة اليوم','GROUP TOTAL TODAY')+'</div><b class="co-total" id="co-gtotal">'+total+'</b></div><div class="co-gt-side"><span class="co-pill">'+T('عدّتك ','Yours ')+'<b id="co-gmine">'+mine+'</b></span><span class="co-meta">'+T('يتحدث مع كل الأعضاء','Shared with every member')+'</span></div></div></div>'
  +'<div class="co-beads">'+inner+'</div>'
  +'<h2 class="co-section">'+T('أعلى المشاركين','Top participants')+'</h2><div class="card">'+((((t&&t.members)||[]).map(function(x){return person(x,'<span class="co-pill">'+c(x.count)+'</span>');}).join(''))||empty(T('لم يسبّح أحد اليوم.','Nobody has counted today yet.')))+'</div>'
  +'<p class="co-meta">'+T('يبدأ العدّاد الجماعي من جديد كل يوم، وعدّك الشخصي محفوظ في سبحة رفيق كما هو.','The group counter resets daily; your personal count stays in Rafiq’s own tasbih.')+'</p>';
}
function draw(){
 secure(coSecure());var root=node('co-root');if(!root)return;var key=tab();try{root.setAttribute('data-cotab',key);}catch(e){}var active=document.activeElement,chat=node('co-chatlog');
 var anchor=null;if(key==='coChat'&&chat){var gap=chat.scrollHeight-chat.scrollTop-chat.clientHeight;scrollerPos=gap>55?gap:null;if(scrollerPos!=null)anchor=chatAnchor(chat);}
 var input=active&&root.contains(active)&&(active.tagName==='INPUT'||active.tagName==='TEXTAREA')?{id:active.id,value:active.value,start:active.selectionStart,end:active.selectionEnd}:null;
 paintPage(root,key,(failure?'<div class="co-notice" role="status">'+E(error(failure))+' '+(failure==='offline'||failure==='unavailable'?btn(T('إعادة المحاولة','Retry'),'refresh'):'')+'</div>':'')+(templates[key]?templates[key]():''));
 if(key!=='coChat'){plus=false;chatmenu=false;msel='';if(stk.open)stk.open=false;}
 if(key==='coChat')chatLight(root);
 if(key==='coChat')chatLight(root);
 vpPaint();
 if(key==='coHub'&&!root.querySelector('.co-chrow')){var hh=root.querySelector('.hub-top');if(hh)hh.insertAdjacentHTML('afterend',chRow());else root.insertAdjacentHTML('afterbegin',chRow());if(!ch)chLoad();}
 if(key!=='coInfo')renaming=false;
 if(key==='coChat'){pollStart();}else{pollStop();}
 if(key==='coChat'){queueMicrotask(callPollStart);queueMicrotask(markRead);queueMicrotask(paintTyping);if(typingTimer)clearTimeout(typingTimer);typingTimer=setTimeout(function(){typingTimer=null;if((d.typers||[]).length){d.typers=[];paintTyping();}},7000);}
 if(key==='coTasbih'){if(A.communityKit.beadsInit)queueMicrotask(function(){try{A.communityKit.beadsInit();}catch(e){}});}
 animIn={};animOut={};
 if(key==='coUser')queueMicrotask(function(){var u=node('co-un');if(u)unInput(u.value.trim());var bb=node('co-bio');if(bb)bioPaint(bb.value);});
 if(mprev&&key!=='coChat')mediaClose();
 if(mprev)root.insertAdjacentHTML('beforeend',mediaPreview());
 if(crop)root.insertAdjacentHTML('beforeend',cropScreen());
  if(avOpen&&key==='coUser')root.insertAdjacentHTML('beforeend',avSheet());
  if(d.plusOpen&&key==='coUser')root.insertAdjacentHTML('beforeend','<div class="co-sheetwrap" data-co="closesheet"><div class="co-sheet">'+btn(T('إضافة صورة','Add photo'),'plusphoto','co-primary co-full')+(my?btn(T('إضافة ستوري','Add story'),'storyadd','co-full'):'')+'</div></div>');
  if(key==='coUser'&&my&&!d.photos){d.photos={items:[]};queueMicrotask(loadPhotos);}
 if(vphoto)root.insertAdjacentHTML('beforeend','<div class="co-viewer" data-co="closeview"><img alt="" src="'+photo(vphoto)+'"><button type="button" class="co-viewclose" data-co="closeview" aria-label="'+E(T('إغلاق','Close'))+'">'+XI+'</button><button type="button" class="co-viewdel" data-co="viewdel">'+TRASH+'<span>'+(vkind==='banner'?T('حذف البانر','Delete banner'):T('حذف الصورة','Delete photo'))+'</span></button></div>');
 if(d.inv&&(key==='coGroup'||key==='coChat'||key==='coKhatma'||key==='coInfo'))root.insertAdjacentHTML('beforeend',inviteSheet());
  if(fwdMsg)root.insertAdjacentHTML('beforeend',fwdSheet());
  if(calling)root.insertAdjacentHTML('beforeend',callSheet());
  if(pcolOpen)root.insertAdjacentHTML('beforeend',pcolSheet());
 if(stk.open&&key==='coChat'){root.insertAdjacentHTML('beforeend',stickerSheet());stkWire(root);}
 if(d.gp&&key==='coGroup')root.insertAdjacentHTML('beforeend','<div class="co-sheetwrap" data-co="closesheet"><div class="co-sheet">'+btn(T('اختيار من المعرض','Choose from gallery'),'gpgal','co-primary co-full')+btn(T('التقاط بالكاميرا','Take a photo'),'gpcam','co-full')+'</div></div>');
 if(umenu)root.insertAdjacentHTML('beforeend',userSheet());
 if(mmenu)root.insertAdjacentHTML('beforeend',modSheet());
 if(story.menuId)root.insertAdjacentHTML('beforeend',storyMenuSheet());
 if(chatmenu||msel||(plus&&!rec))mountFloat(root);
 chat=node('co-chatlog');if(chat){chatStick=scrollerPos==null;var el=anchor&&chat.querySelector('[data-mid="'+anchor.id+'"]');if(el)chat.scrollTop+=el.getBoundingClientRect().top-chat.getBoundingClientRect().top-anchor.off;else chat.scrollTop=scrollerPos==null?chat.scrollHeight:Math.max(0,chat.scrollHeight-chat.clientHeight-scrollerPos);}
 overlaySync();
  try{
   if(d.focusId&&key==='coUser'){var __f=node(d.focusId);
    if(__f&&document.activeElement!==__f){__f.focus({preventScroll:true});var __L=String(__f.value||'').length;if(__f.setSelectionRange)__f.setSelectionRange(__L,__L);}
   }else if(key!=='coUser'){d.focusId=null;}
  }catch(e){}
 if(input&&key==='coChat'&&input.id==='co-draft'&&node(input.id)){var old=node(input.id);if(old===document.activeElement){if(old.value!==draft)old.value=draft;}else{old.value=draft;old.focus({preventScroll:true});try{old.setSelectionRange(input.start,input.end);}catch(e){}}}
}
function publishLevel(){var level=typeof window.__rmCommunityLevel==='function'?window.__rmCommunityLevel():'';if(!my||!level||my.level===level||d.levelTried===level)return;d.levelTried=level;var ep=epoch;req('refreshLevel',{level:level}).then(function(r){if(ep===epoch&&r.me){my=r.me;if(d.profile&&d.profile.id===my.id){d.profile.level=my.level;draw();}}},function(){if(ep===epoch)d.levelTried='';});}
function wirdRemind(w){
 try{
  if(!w||!w.remind_at||!window.__rmNativeCall)return;
  var m=/^([01]\d|2[0-3]):([0-5]\d)$/.exec(String(w.remind_at));if(!m)return;
  var now=new Date(),at=new Date(now.getFullYear(),now.getMonth(),now.getDate(),+m[1],+m[2],0,0);
  if(at.getTime()<=now.getTime()+60000)at.setDate(at.getDate()+1);
  window.__rmNativeCall('notesSchedule',{items:[{id:9001,title:T('ورد اليوم','Daily wird'),body:T('فاضلك ورد النهاردة — ','Today’s portion is waiting — ')+n(w.target||0)+T(' صفحات.',' pages.'),at:at.getTime()}]});
 }catch(e){}
}
/* آخر نسخة من المجموعات والرسائل محفوظة على الجهاز: تظهر فورًا ثم تتحدّث من الخادم */
var CKEY='rm_co_cache',cache={g:{}},cacheT=0;
function cacheDrop(){clearTimeout(cacheT);cache={g:{}};try{localStorage.removeItem(CKEY);}catch(e){}}
function cacheLoad(){cache={g:{}};try{var c=JSON.parse(localStorage.getItem(CKEY)||'null');if(c&&c.u===userId&&c.g)cache=c;else localStorage.removeItem(CKEY);}catch(e){}
 if(cache.me){my=cache.me;meLoaded=true;d.groups=cache.groups;d.invites=cache.invites;}}
function cacheSave(){clearTimeout(cacheT);var ep=epoch;cacheT=setTimeout(function(){if(ep!==epoch||!userId)return;
 cache.u=userId;cache.me=my;if(d.groups)cache.groups=d.groups;if(d.invites)cache.invites=d.invites;
 var g=d.group;if(g&&g.id===groupId){var h=d.history,e=cache.g[g.id]||{};delete cache.g[g.id];e.group=g;
  if(h&&h.messages){var cut=h.messages.length>40;e.history=Object.assign({},h,{messages:h.messages.slice(-40)});if(cut)e.history.before=e.history.messages[0].seq;}
  cache.g[g.id]=e;}
 var ids=Object.keys(cache.g),text=JSON.stringify(cache);
 while(ids.length&&(ids.length>6||text.length>1200000)){delete cache.g[ids.shift()];text=JSON.stringify(cache);}
 try{localStorage.setItem(CKEY,text);}catch(x){try{localStorage.removeItem(CKEY);}catch(y){}}},600);}
function cacheOpen(g){var e=cache.g[g];if(!e)return;d.group=e.group||null;d.history=e.history?JSON.parse(JSON.stringify(e.history)):null;}
function dayLabel(at){var x=new Date(at),now=new Date(),y=new Date(now.getFullYear(),now.getMonth(),now.getDate()-1),f=x.toLocaleDateString(T(false,true)?'en':'ar-EG',{day:'numeric',month:'long',year:'numeric'});
 return x.toDateString()===now.toDateString()?T('اليوم','Today'):x.toDateString()===y.toDateString()?T('أمس','Yesterday')+' · '+f:f;}
/* التثبيت يظهر فورًا، وبعدين يتأكد من السيرفر */
var pinWait={};
function withPins(h){if(!h)return h;var pins=(h.pins||[]).slice(),touched=false;
 Object.keys(pinWait).forEach(function(id){var op=pinWait[id];if(op.gid!==groupId)return;touched=true;
  pins=pins.filter(function(p){return p.id!==id&&!(op.on&&p.name===op.pin.name);});
  if(op.on&&pins.length<3)pins.unshift(op.pin);});
 return touched?Object.assign({},h,{pins:pins}):h;}
function togglePin(id){var h=d.history,m=msgOf(id);if(!h||!m||pinWait[id])return;
 var gid=groupId,before=h.pins||[],on=!before.find(function(p){return p.id===id;});
 var op=pinWait[id]={gid:gid,on:on,pin:{id:id,text:m.text,kind:m.kind||'text',name:(my&&my.name)||''}};
 d.history=withPins(h);closeFloat();draw();
 req('pin',{group:gid,message:id,pin:on}).then(function(){delete pinWait[id];if(gid===groupId&&tab()==='coChat')load('coChat');},
  function(e){delete pinWait[id];if(gid!==groupId)return;if(d.history)d.history.pins=before;draw();A.toast(error(e));});}
function apply(r){if(r.profile!==undefined&&tab()==='coProfile')queueMicrotask(function(){draw();});if(r.history)r.history=withPins(keepOlder(d.history,r.history));if(r.group!==undefined||r.history!==undefined||r.groups!==undefined||r.me!==undefined)cacheSave();if(r.history&&r.history.group&&d.group&&d.group.id===r.history.group.id)Object.assign(d.group,r.history.group);if(r.me!==undefined){my=r.me;meLoaded=true;if(my&&my.level&&window.__rmLevelFloor)window.__rmLevelFloor(my.level);publishLevel();}if(r.wird!==undefined)wirdRemind(r.wird);['groups','invites','admin','group','profile','progress','history','moderation','achievements','tadabbur','wird','tasbih','settings','log','stories'].forEach(function(k){if(r[k]!==undefined)d[k]=r[k];});}
function load(key){if(key==='coGroup'||key==='coHub')loadStories();if(!groupId&&['coChat','coGroup','coInfo','coKhatma'].indexOf(key)>=0){if(tab()===key){if(!userId&&!window.__rmAuthSignedIn()){draw();}else show('coHub');}return Promise.resolve();}if(key==='coProfile')loadProfileStories(personId||(my&&my.id));var op={coHub:'home',coProfile:'profile',coGroup:'group',coInfo:'group',coKhatma:'progress',coChat:'history',coAdmin:'moderation',coAch:'achievements',coTad:'tadabbur',coWird:'wird',coTasbih:'tasbih',coUser:'settings'}[key];
 if(!op)return Promise.resolve();
 if(key==='coKhatma'&&!groupId){if(!userId&&!window.__rmAuthSignedIn()){draw();return Promise.resolve();}show('coHub');return Promise.resolve();}if(!userId&&!window.__rmAuthSignedIn()){draw();return Promise.resolve();}var ep=epoch, gid=groupId,pid=personId;
 var ltag=ep+'|'+key+'|'+gid+'|'+pid,lnow=Date.now();load.tags=load.tags||{};if(load.tags[ltag]&&lnow-load.tags[ltag]<400)return Promise.resolve();load.tags[ltag]=lnow;
 /* لوجو التحميل: يظهر بس لو الطلب اتأخر أكتر من 150ms (عشان ما يرفّش في الصفحات السريعة) */
 var _lt=0;/* قسم الختمة كله (قائمة/جروب/شات/إعدادات) بدون هلال تحميل — طلب شادي */
 var _ldone=function(){clearTimeout(_lt);try{if(window.__rmLoad)window.__rmLoad(false);}catch(e){}};
 return req(op,{group:gid,person:pid}).then(function(r){_ldone();if(ep!==epoch||key!==tab()||gid!==groupId||pid!==personId)return;var was=key==='coChat'&&!failure&&d.history&&node('co-chatlog')?JSON.stringify([d.history,d.group]):null;failure='';apply(r);if(was===null||was!==JSON.stringify([d.history,d.group]))draw();if(key==='coChat')connect();if(key==='coKhatma'&&r.progress===null)draw();},function(e){_ldone();if(ep!==epoch)return;if(e==='not_member'&&cache.g[gid]){delete cache.g[gid];cache.groups=(cache.groups||[]).filter(function(x){return x.id!==gid;});d.groups=cache.groups;if(gid===groupId){d.group=null;d.history=null;}cacheSave();}if(key===tab()){failure=e;draw();}});
}
function stopSocket(){clearTimeout(retry);retry=null;wsDelay=1600;if(ws){var old=ws;ws=null;old.onclose=null;old.close();}}
function connect(){if(ws||retry||document.hidden||tab()!=='coChat'||!groupId||requested===groupId)return; var g=groupId,ep=epoch;requested=g;
 req('ticket',{group:g}).then(function(r){if(requested===g)requested=false;if(ep!==epoch||tab()!=='coChat'||g!==groupId||document.hidden)return;
  if(!r.url||!/^wss:\/\/[a-z0-9.-]+\/v1\/live$/.test(r.url)||!/^[0-9a-f-]{36}$/i.test(r.ticket))return;
  var s=new WebSocket(r.url,['rafiq-v1',r.ticket]);ws=s;s.onopen=function(){wsDelay=1600;updateChat();};s.onmessage=function(e){if(ws!==s)return;if(e.data==='changed'){d.typers=[];paintTyping();pollNew().then(function(ch){if(!ch)updateChat();});return;}try{var j=JSON.parse(e.data);if(j&&j.t==='call'){callSignal(j);return;}if(j&&j.t==='typing'){d.typers=(j.u||[]).filter(function(x){return x!==my.id;});paintTyping();}}catch(x){}};s.onclose=function(){if(ws===s){ws=null;later();}};
 },function(){if(requested===g)requested=false;if(ep===epoch&&g===groupId)later();});}
function later(){if(retry||tab()!=='coChat'||document.hidden)return;retry=setTimeout(function(){retry=null;load('coChat');},wsDelay);wsDelay=Math.min(45000,wsDelay*2);}
/* ===== تحديث المحادثة: خطة خفيفة بديلة للسوكيت =====
   بتسأل السيرفر عن الرسايل الأحدث من آخر رسالة عندنا بس (٨٥ بايت لما مفيش جديد)،
   بتقف خالص لما الشات يتقفل أو التطبيق يروح الخلفية، وتبطّئ لما مفيش جديد. */
var pollTimer=null,pollGap=2500,pollBusy=false;
function lastSeqOf(){var h=d.history&&d.history.messages;if(!h||!h.length)return 0;var m=h[h.length-1];return Number(m&&m.seq)||0;}
function pollNew(){
 if(tab()!=='coChat'||document.hidden||!groupId||working||pollBusy)return Promise.resolve(false);
 var lst=lastSeqOf();if(!lst)return Promise.resolve(false);
 var g=groupId,ep=epoch;pollBusy=true;
 return req('history',{group:g,after:lst}).then(function(r){
  pollBusy=false;
  if(ep!==epoch||g!==groupId||tab()!=='coChat')return false;
  var h=r&&r.history;if(!h)return false;
  if(h.authors&&d.history)d.history.authors=Object.assign({},d.history.authors||{},h.authors);
  var add=(h&&h.messages)||[];if(!add.length)return false;
  var have={};(d.history.messages||[]).forEach(function(m){have[m.id]=1;});
  var fresh=add.filter(function(m){return !have[m.id];});
  if(!fresh.length)return false;
  d.history.messages=(d.history.messages||[]).concat(fresh);
  draw();return true;
 },function(){pollBusy=false;return false;});
}
function pollTick(){
 if(pollTimer)clearTimeout(pollTimer);
 pollTimer=setTimeout(function(){
  pollTimer=null;
  if(tab()!=='coChat'||document.hidden||!groupId)return;
  pollNew().then(function(ch){pollGap=ch?2500:Math.min(15000,Math.round((pollGap||2500)*1.7));pollTick();},function(){pollGap=Math.min(15000,Math.round((pollGap||2500)*1.7));pollTick();});
 },pollGap||2500);
}
function pollStart(){if(pollTimer)return;pollGap=2500;pollTick();}
function pollStop(){if(pollTimer)clearTimeout(pollTimer);pollTimer=null;}
var liveTimer=null;function updateChat(){if(liveTimer)return;liveTimer=setTimeout(function(){liveTimer=null;if(tab()==='coChat'&&!working)load('coChat');else if(tab()==='coChat')updateChat();},350);}
function visited(key){queueMicrotask(function(){if(tab()!==key||!node('co-root'))return;if(key==='coStory'){storyFetch();return;}if(key==='coStoryArchive'){loadProfileStories(personId||(my&&my.id),true);return;}if(key==='coStoryPost'){loadStories();return;}if(key==='coUser'){req('blockList',{}).then(function(r){if(r.blocked){d.blockedList=r.blocked;draw();}},function(){});req('hideList',{}).then(function(r){if(r.hidden)d.hidden=r.hidden;},function(){});req('photos',{}).then(function(r){if(r&&r.photos)d.photos=r.photos;draw();},function(){}).then(function(){load('coUser');});return;}load(key);});}
queueMicrotask(function(){kit.icon('coChat','<path d="M12 3.8c-5 0-8.8 3.4-8.8 7.8 0 2 .8 3.800 2.2 5.200L4.500 20.500l4.200-1.700c1 .400 2.100.600 3.300.600 5 0 8.800-3.400 8.800-7.800S17 3.800 12 3.800Z"/><path d="M8.200 11.600h.01M12 11.600h.01M15.800 11.600h.01" stroke-width="2.600"/>');kit.icon('coBook','<path d="M12 7C10 5.200 7 4.800 3.500 5.600v12.800c3.500-.8 6.500-.4 8.500 1.400 2-1.800 5-2.200 8.500-1.400V5.600C17 4.800 14 5.200 12 7Zm0 0v12.800"/>');kit.icon('coList','<rect x="3.5" y="3.5" width="7" height="7" rx="2.2"/><rect x="13.5" y="3.5" width="7" height="7" rx="2.2"/><rect x="3.5" y="13.5" width="7" height="7" rx="2.2"/><path d="M14 17l2.2 2.2 4.3-4.4"/>');kit.icon('coPerson','<circle cx="9" cy="8.2" r="3.7"/><path d="M2.8 19.8c.5-3.6 3-5.6 6.2-5.6s5.7 2 6.2 5.6M15.5 4.8a3.6 3.6 0 0 1 0 6.8M17.8 14.600c2 .8 3.100 2.600 3.400 5.200"/>');kit.icon('coStar','<path d="M12 3.3l2.6 5.4 5.9.8-4.3 4.1 1.1 5.9-5.3-2.9-5.3 2.9 1.1-5.9-4.3-4.1 5.9-.8Z"/>');kit.icon('coSend','<path d="M20.5 3.5 3.8 9.9c-.8.3-.8 1.4 0 1.7l6.4 2.2 2.2 6.4c.3.8 1.4.8 1.7 0ZM10.2 13.8l4.3-4.3"/>');});
pages.forEach(function(k){kit.route(k,function(){visited(k);return '<section class="rm-co" id="co-root">'+templates[k]()+'</section>';});});
kit.icon('coChat','<path d="M20.5 11.5c0 4-3.8 7-8.5 7H8.1L4 21l1.2-4.5A6.4 6.4 0 0 1 3.5 12c0-4 3.8-7.5 8.5-7.5s8.5 3 8.5 7Z"/><path d="M8 11.8h8m-8 3h5m4-10 .8-2m3 3 1.7-1"/>');
kit.icon('coBook','<path d="M12 7c-3-2.3-6.6-2.7-10-1.3V18c3.7-1.4 7-.9 10 1.3 3-2.2 6.3-2.7 10-1.3V5.7c-3.4-1.4-7-1-10 1.3Zm0 0v12.3m-7-9.5c1.3-.3 2.7-.2 4 .4m6 0c1.3-.6 2.7-.7 4-.4"/>');
kit.icon('coStar','<path d="M12 3l2.6 5.6 6.1.8-4.5 4.2 1.1 6-5.3-3-5.3 3 1.1-6L3.3 9.4l6.1-.8z"/>');
kit.icon('coLock','<rect x="5" y="10.5" width="14" height="10" rx="2.5"/><path d="M8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5"/>');
kit.icon('coSend','<path d="M22 2 9 15M22 2l-8 20-5-7-7-5 20-8Z"/>');
kit.icon('coPerson','<circle cx="12" cy="8" r="3.4"/><path d="M5 20v-1a7 5 0 0 1 14 0v1z"/>');
kit.shortcuts();

/* ===== القصص: قصة واحدة في اليوم، خصوصية «الكل» أو «معارفي»، واستبعاد ===== */
var story={idx:0,ownId:'',directId:'',cur:null,err:'',timer:null,back:'coGroup',views:false,spost:'',sp:{privacy:'all',include:{},exclude:{},noForward:true}};
function loadProfileStories(who,redraw){if(!userId)return;var ep=epoch;req('profileStories',{person:who||undefined}).then(function(r){if(ep!==epoch)return;if(r.profileStories){d.pstories=r.profileStories;if(redraw||tab()==='coProfile'||tab()==='coStoryArchive')draw();}},function(){});}
function storyOpenId(sid){story.directId=sid;story.idx=0;story.ownId='';story.cur=storySeed(sid);story.err='';story.views=false;story.back=tab();story.pushed=tab()!=='coStory';A.go('coStory');}
function storyTiles(){
 var ps=d.pstories,items=(ps&&ps.items)||[],mine=!!(ps&&ps.mine);
 var shown=items.filter(function(x){return !x.archived;}).slice(0,12);
 if(!shown.length&&!mine)return '';
 var tiles=shown.map(function(x){
  var p=photo(x.photo||'');
  return '<div class="co-pstile"><button type="button" class="co-pst" data-co="storybyid:'+x.id+'" aria-label="'+E(T('قصة','Story'))+'">'+(p?'<img alt="" loading="lazy" decoding="async" src="'+p+'">':'<span>'+T('قصة','Story')+'</span>')+(x.pinned?'<i class="co-pin" aria-label="'+E(T('مثبتة','Pinned'))+'"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 3.5h6l-.8 5.2 3.3 3.1-3.3.7v5l-2.2 3-2.2-3v-5l-3.3-.7 3.3-3.1z"/></svg></i>':'')+'</button>'+(mine?'<button type="button" class="co-pstmore" data-co="storymenu:'+x.id+'" aria-label="'+E(T('خيارات القصة','Story options'))+'">'+DV+'</button>':'')+'</div>';
 }).join('');
 var add=mine?'<div class="co-pstile"><button type="button" class="co-pst add" data-co="storyadd" aria-label="'+E(T('أضف قصة','Add a story'))+'">'+PLI+'</button></div>':'';
 return '<h3 class="co-section">'+T('القصص','Stories')+'</h3><div class="co-pstories">'+add+tiles+'</div>';
}
function sv(p){return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'+p+'</svg>';}
var MI={stk:'<path d="M4 4h16v10l-6 6H4zM14 20v-6h6"/>',gear:'<circle cx="12" cy="12" r="3"/><path d="M10.3 3h3.4l.5 2.4 1.7 1 2.3-.8 1.7 3-1.8 1.6v2l1.8 1.6-1.7 3-2.3-.8-1.7 1-.5 2.4h-3.4l-.5-2.4-1.7-1-2.3.8-1.7-3 1.8-1.6v-2L4.1 8.600l1.7-3 2.3.8 1.7-1z"/>',reply:'<path d="M9 7 4 12l5 5M4 12h10a6 6 0 0 1 6 6"/>',copy:'<rect x="9" y="9" width="11" height="11" rx="2.5"/><path d="M5 15V6a2 2 0 0 1 2-2h9"/>',pin:'<path d="M9 3.5h6l-.8 5.2 3.3 3.1H6.5l3.3-3.1ZM12 12v8"/>',edit:'<path d="M4 20h4L19 9l-4-4L4 16ZM14 6l4 4"/>',del:'<path d="M5 7h14M10 4h4M7 7l1 13h8l1-13M10 11v5M14 11v5"/>',report:'<path d="M6 21V4h11l-2 4 2 4H6"/>',search:'<circle cx="11" cy="11" r="6.5"/><path d="m20 20-4.3-4.3"/>',info:'<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 8h.01"/>',photo:'<rect x="3" y="4" width="18" height="16" rx="4"/><circle cx="9" cy="9.5" r="1.6"/><path d="M4 18l5-5 3 3 3-3 6 5"/>',wall:'<rect x="5" y="3" width="14" height="18" rx="3"/><path d="m5 16 4-4 4 4 3-3 3 3"/>',cam:'<path d="M4 8h3l2-3h6l2 3h3v11H4z"/><circle cx="12" cy="13" r="3.5"/>',khatma:'<path d="M12 7C10 5.2 7 4.8 3.5 5.6v12.8c3.5-.8 6.5-.4 8.5 1.4 2-1.8 5-2.2 8.5-1.4V5.6C17 4.8 14 5.2 12 7Zm0 0v12.8"/>',add:'<circle cx="9" cy="8" r="3.5"/><path d="M3 20c.5-3.8 3-5.5 6-5.5s5.5 1.700 6 5.500M18 7v6M15 10h6"/>',leave:'<path d="M14 4h5v16h-5M10 8l-4 4 4 4M6 12h9"/>'};
function item(act,ic,label,cls){return '<button type="button" role="menuitem" class="co-mi'+(cls?' '+cls:'')+'" data-co="'+E(act)+'">'+sv(MI[ic])+'<span>'+label+'</span></button>';}
function pop(act,icon,label){return '<button type="button" role="menuitem" class="co-mi" data-co="'+act+'">'+icon+'<span>'+label+'</span></button>';}
function plusMenu(){return '<div class="co-float co-plusmenu" role="menu">'+pop('camera','<img class="co-camlogo" src="images/cam_logo.png" alt="" aria-hidden="true">',T('الكاميرا','Camera'))+pop('media','<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="4" width="18" height="16" rx="4"/><circle cx="9" cy="9.5" r="1.6"/><path d="M4 18l5-5 3 3 3-3 6 5"/></svg>',T('صورة أو فيديو','Photo or video'))+pop('sticker','<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linejoin="round" aria-hidden="true"><path d="M4 4h16v10l-6 6H4zM14 20v-6h6"/></svg>',T('إنشاء ملصق','Create sticker'))+pop('stickers','<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linejoin="round" aria-hidden="true"><path d="M4 4h16v10l-6 6H4zM14 20v-6h6M8 9h4M10 7v4"/></svg>',T('ملصقاتي','My stickers'))+pop('pick','<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 6.5C10 5 7 4.6 4 5.4v12.8c3-.8 6-.4 8 1.2 2-1.6 5-2 8-1.2V5.4c-3-.8-6-.4-8 1.1Zm0 0v12.9"/></svg>',T('من التطبيق','From the app'))+pop('emojis','<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M8.2 14.2a4.6 4.6 0 0 0 7.6 0M9 9.5v.6M15 9.5v.6"/></svg>',T('إيموجي','Emoji'))+'</div>';}
function chatMenuSheet(){
 var g=d.group||{},own=g.role==='owner';
 return '<div class="co-float co-chatdrop" role="menu">'
  +item('ginfo','info',T('معلومات المجموعة','Group info'))
  +item('chatbg','wall',T('خلفية المحادثة','Chat wallpaper'))
  +item('search','search',T('بحث','Search'))
  +pop('callmenu',PHONE_IC,T('مكالمة صوتية','Voice call'))
  +(own?item('chatphoto','photo',T('صورة المجموعة','Group photo'))+item('chatwall','wall',T('خلفية من صورة','Wallpaper photo'))+(g.wall?item('chatwallclear','del',T('امسح الخلفية','Remove wallpaper'),'co-danger'):''):'')
  +'</div>';
}
function msgOf(id){var l=(d.history&&d.history.messages)||[];for(var i=0;i<l.length;i++)if(l[i].id===id)return l[i];return null;}
function msgMenu(){
 var m=msgOf(msel),g=d.group;if(!m||!g||m.text==null)return '';
 var aid=(m.author&&m.author.id)||m.author_id,own=!!(my&&aid===my.id),mod=g.role==='owner'||g.role==='admin'||d.admin;
 var pinned=!!((d.history.pins||[]).find(function(p){return p.id===m.id;}));
 return '<div class="co-float co-msgmenu" role="menu"><div class="co-mrx">'+AI_RX.concat(EMOJIS.slice(0,24).filter(function(e,i){return AI_RX.indexOf(e)<0&&EMOJIS.indexOf(e)===i;})).map(function(r){var on=(m.reactions||[]).some(function(x){return x.emoji===r&&x.mine;});return '<button type="button" class="'+(on?'on':'')+'" data-co="'+E('react:'+m.id+':'+r)+'" aria-label="'+E(r)+'">'+rxImg(r)+'</button>';}).join('')+'</div><div class="co-mlist">'
  +((m.media&&m.media.kind==='sticker')?item('savesticker:'+m.id,'stk',T('حفظ الملصق','Save sticker')):'')
  +((own&&m.seen)?item('readers:'+m.id,'info',T('قرأها','Read by')):'')
  +item('reply:'+m.id,'reply',T('رد','Reply'))
  +(m.text?item('copymsg:'+m.id,'copy',T('نسخ','Copy')):'')
  +(own||mod?item('pin:'+m.id,'pin',pinned?T('إلغاء التثبيت','Unpin'):T('تثبيت','Pin')):'')
  +(own?item('edit:'+m.id,'edit',T('تعديل','Edit')):'')
  +(!own?item('report:'+m.id,'report',T('إبلاغ','Report'),'co-danger'):'')
  +(own||mod?item('delete:'+m.id,'del',T('حذف','Delete'),'co-danger'):'')
  +(m.text?item('fwd:'+m.id,'reply',T('تحويل','Forward')):'')
  +'</div></div>';
}
/* قايمة صغيرة جنب الزر اللي فتحها */
function mountFloat(root){
 var key=msel?'msg':chatmenu?'chat':(plus&&!rec)?'plus':'';if(!key)return;
 var html=key==='msg'?(rreaders?readersMenu():msgMenu()):key==='chat'?chatMenuSheet():plusMenu();
 if(!html){msel='';return;}
 root.insertAdjacentHTML('beforeend','<div class="co-shade'+(key==='msg'?' dim':'')+'" data-co="floatclose"></div>'+html);
 var menu=root.lastElementChild,anchor=null,msg=null;
 if(key==='msg'){msg=root.querySelector('.co-msg[data-id="'+msel+'"]');anchor=msg&&msg.querySelector('.co-card');if(msg)msg.classList.add('co-sel');}
 else anchor=root.querySelector(key==='chat'?'.co-chathead [data-co=chatmenu]':'#co-compose [data-co=plus]');
 if(!anchor)return;anchor.setAttribute('aria-expanded','true');
 menu.style.left='0px';menu.style.top='0px';menu.style.maxHeight=(innerHeight-16)+'px';
 var o=menu.getBoundingClientRect(),a=anchor.getBoundingClientRect(),w=menu.offsetWidth,h=menu.offsetHeight,x,y;
 x=(a.left+a.width/2>innerWidth/2)?a.right-w:a.left;
 if(key==='chat')y=a.bottom+6;else if(key==='plus')y=a.top-h-8;
 else y=(a.bottom+6+h<innerHeight-8)?a.bottom+6:(a.top-6-h>8?a.top-6-h:(innerHeight-h)/2);
 x=Math.max(8,Math.min(x,innerWidth-w-8));y=Math.max(8,Math.min(y,innerHeight-h-8));
 menu.style.left=(x-o.left)+'px';menu.style.top=(y-o.top)+'px';
}
function closeFloat(){
 plus=false;chatmenu=false;msel='';rreaders=null;rdBusy=false;
 var root=node('co-root');if(!root)return;
 [].forEach.call(root.querySelectorAll(':scope>.co-float,:scope>.co-shade'),function(e){e.remove();});
 [].forEach.call(root.querySelectorAll('.co-sel'),function(e){e.classList.remove('co-sel');});
 [].forEach.call(root.querySelectorAll('[aria-expanded=true]'),function(e){e.setAttribute('aria-expanded','false');});
}
function openFloat(kind,id){
 var was=kind==='plus'?plus:kind==='chat'?chatmenu:msel===id;closeFloat();if(was)return;
 if(kind==='plus'){plus=true;if(emojiOpen||picker){emojiOpen=false;picker='';draw();return;}}
 else if(kind==='chat')chatmenu=true;else msel=id;
 var root=node('co-root');if(root)mountFloat(root);
}
function copyText(t){
 var ok=function(){A.toast(T('تم النسخ','Copied'));},old=function(){var x=document.createElement('textarea');x.value=t;x.style.cssText='position:fixed;opacity:0';document.body.appendChild(x);x.select();try{if(document.execCommand('copy'))ok();}catch(e){}x.remove();};
 try{navigator.clipboard.writeText(t).then(ok,old);}catch(e){old();}
}
/* لما تيجي تحديثات والمحادثة مفتوحة: خانة الكتابة تفضل زي ما هي عشان الكيبورد ما يهنجش */
/* يُبقي العناصر التي لم تتغير في مكانها (صور وفيديو وصوت) فلا يختفي الكلام ويظهر مع كل تحديث */
function morph(old,neu,keep,nf){
 var have=[].slice.call(old.childNodes),key=function(n){return n===keep||n===nf?'#compose':n.nodeType===1?(n._k||n.outerHTML):'t'+n.textContent;};
 var same=function(n){return n.id==='co-chatlog'?'#log':n.id==='co-typing'?'#typing':n.classList&&n.classList.contains('co-history')?'#hist':n.classList&&n.classList.contains('co-chathead')?null:n.getAttribute&&n.getAttribute('data-mid');};
 var list=[].slice.call(neu.childNodes);list.forEach(function(n,i){
  var want=n===nf?keep:null;
  if(!want){var k=key(n),j=have.findIndex(function(o){return o&&o!==keep&&key(o)===k;});if(j>=0){want=have[j];have[j]=null;}}
  if(!want&&n.nodeType===1){var s=same(n);if(s==='#log'||s==='#hist'||s==='#typing'){var m=have.findIndex(function(o){return o&&o.nodeType===1&&same(o)===s;});
    if(m>=0){want=have[m];have[m]=null;if(s!=='#typing'){[].slice.call(want.attributes).forEach(function(a){if(!n.hasAttribute(a.name))want.removeAttribute(a.name);});
     [].slice.call(n.attributes).forEach(function(a){if(want.getAttribute(a.name)!==a.value)want.setAttribute(a.name,a.value);});morph(want,n);}}}}
  want=want||n;
  if(old.childNodes[i]!==want)old.insertBefore(want,old.childNodes[i]||null);
 });
 while(old.childNodes.length>list.length&&old.lastChild!==keep)old.removeChild(old.lastChild);
}
function paintPage(root,key,html){
 var keep=key==='coChat'&&root.querySelector(':scope>#co-compose');
 if(!keep){root.innerHTML=html;return;}
 var box=document.createElement('div');box.innerHTML=html;var nf=box.querySelector(':scope>#co-compose');
 if(!nf){root.innerHTML=html;return;}
 morph(root,box,keep,nf);
  if(keep.className!==nf.className)keep.className=nf.className;
 var ta=keep.querySelector('#co-draft');if(ta.value!==draft)ta.value=draft;
 ['.co-plus','.co-mic','.co-send'].forEach(function(q){var a=keep.querySelector(q),b=nf.querySelector(q);if(a&&b&&a.outerHTML!==b.outerHTML)keep.replaceChild(b,a);});
}
/* صفحة معلومات المجموعة */
var renaming=false;
function groupInfo(){var g=d.group;
 var top='<header class="co-ihead">'+btn(A.ic('back'),'infoBack','co-icon','aria-label="'+T('رجوع','Back')+'"')+''+'<b>'+T('معلومات المجموعة','Group info')+'</b></header>';
 if(!g)return top+'<p class="co-notice">'+T('جاري التحميل…','Loading…')+'</p>';
 var own=g.role==='owner',boss=own||g.role==='admin',pic=photo(g.photo),ms=g.members||[],need=Math.max(0,(g.max_members||5)-g.member_count);
 var role=function(r){return r==='owner'?T('المالك','Owner'):r==='admin'?T('مشرف','Admin'):T('عضو','Member');};
 var canMod=function(m){return m.id!==(my&&my.id)&&m.role!=='owner'&&!m.app&&(own||(g.role==='admin'&&m.role==='member'));};
 var list=ms.map(function(m){var a='<span class="co-pill">'+role(m.role)+'</span>';if(canMod(m))a+=btn(DH,'mod:'+m.id,'','aria-label="'+T('إدارة العضو','Manage member')+'"');return person(m,a);}).join('');
 return top+'<div class="co-ibody"><div class="co-itop"><div class="co-iav"><'+(own?'button type="button" data-co="pickGroup" aria-label="'+T('غيّر صورة المجموعة','Change group photo')+'"':'span')+' class="co-ipic">'+(pic?'<img alt="" loading="lazy" decoding="async" src="'+pic+'">':'<span>'+E((g.name||'?').trim().slice(0,1))+'</span>')+(own?'<i>'+sv(MI.cam)+'</i>':'')+'</'+(own?'button':'span')+'></div>'
  +(renaming&&own?'<div class="co-iren"><input class="co-in" id="co-rename" maxlength="48" value="'+E(g.name)+'" aria-label="'+T('اسم المجموعة','Group name')+'">'+btn(T('حفظ','Save'),'saveGroupName','co-primary')+btn(T('إلغاء','Cancel'),'renameoff')+'</div>'
   :'<div class="co-iname"><h2>'+E(g.name)+'</h2>'+(own?'<button type="button" data-co="renameon" aria-label="'+T('غيّر اسم المجموعة','Rename group')+'">'+sv(MI.edit)+'</button>':'')+'</div>')
  +'<span class="co-meta">'+E(headSub(g))+'</span></div>'
  +'<div class="card co-irows">'
   +(own?item('pickGroup','photo',T('تغيير صورة المجموعة','Change group photo'))+item('pickWall','wall',T('تغيير خلفية المحادثة','Change wallpaper'))+(g.wall?item('clearWall','del',T('امسح الخلفية','Remove wallpaper'),'co-danger'):''):'')
   +item('search','search',T('بحث في المحادثة','Search the chat'))
   +item('khatma','khatma',T('الختمة','Khatma'))
   +item('gmanage','gear',boss?T('إعدادات الختمة والإدارة','Khatma settings & moderation'):T('صفحة المجموعة','Group page'))
   +(boss&&need?item('invopen','add',T('دعوة أعضاء','Invite members')):'')
  +'</div>'
  +dlRows()
  +'<h2 class="co-section">'+T('الأعضاء','Members')+' ('+c(g.member_count||ms.length)+')</h2><div class="card">'+list+'</div>'
  +'<div class="card co-irows">'+item('leave','leave',T('مغادرة المجموعة','Leave group'),'co-danger')+'</div></div>';
}
function storyMenuSheet(){
 var ps=d.pstories,it=story.menuId?((ps&&ps.items)||[]).filter(function(x){return x.id===story.menuId;})[0]:null;
 if(!it)return '';
 return '<div class="co-sheet" data-co="closesheet"><div class="co-sheetin" role="menu">'
  +'<button type="button" class="co-b" data-co="storypin:'+it.id+':'+(it.pinned?'0':'1')+'">'+(it.pinned?T('ألغِ التثبيت','Unpin'):T('ثبّتها في البروفايل','Pin to profile'))+'</button>'
  +'<button type="button" class="co-b" data-co="storyarch:'+it.id+':'+(it.archived?'0':'1')+'">'+(it.archived?T('أرجِعها للبروفايل','Move back to profile'):T('انقلها للأرشيف','Move to archive'))+'</button>'
  +'<button type="button" class="co-b co-danger" data-co="storydelid:'+it.id+'">'+T('احذف القصة','Delete story')+'</button>'
  +'<button type="button" class="co-b" data-co="storymenuclose">'+T('إغلاق','Close')+'</button></div></div>';
}
function storyArchivePage(){
 var ps=d.pstories,items=((ps&&ps.items)||[]).filter(function(x){return x.archived;});
 return head(T('أرشيف القصص','Story archive'),T('قصصك المحفوظة','Your saved stories'),'coStar')
  +(items.length?'<div class="card">'+items.map(function(x){
    var p=photo(x.photo||'');
    return '<div class="co-item co-arch"><div class="co-row"><button type="button" class="co-archimg" data-co="storybyid:'+x.id+'" aria-label="'+E(T('افتح القصة','Open the story'))+'">'+(p?'<img alt="" loading="lazy" decoding="async" src="'+p+'">':'<span>'+T('قصة','Story')+'</span>')+'</button><div class="co-flex"><b class="co-trunc">'+T('قصة ','Story ')+when(x.at)+'</b>'+(x.pinned?'<span class="co-pill">'+T('مثبتة','Pinned')+'</span>':'')+'</div></div>'
     +'<div class="co-actions">'+btn(T('افتح','Open'),'storybyid:'+x.id)+btn(T('أرجِعها للبروفايل','Move back to profile'),'storyarch:'+x.id+':0','co-primary')+btn(T('حذف','Delete'),'storydelid:'+x.id,'co-danger')+'</div></div>';
   }).join('')+'</div>':empty(T('الأرشيف فاضي.','The archive is empty.')));
}
function buildRing(){var m={},v={},s=d.stories;if(s){(s.feed||[]).forEach(function(x){var aid=x.author&&x.author.id;if(!aid)return;if(x.viewed)v[aid]=1;else m[aid]=1;});if(s.mine&&my&&my.id)m[my.id]=1;}d.ring=m;d.ringSeen=v;}
function loadStories(){if(!userId)return;var ep=epoch;req('stories',{}).then(function(r){if(ep!==epoch)return;if(r.stories){d.stories=r.stories;d.stories.feed=groupFeed(d.stories.feed||[]);buildRing();try{(d.stories.feed||[]).slice(0,5).forEach(function(x){if(x.photo){var pv=new Image();pv.decoding='async';pv.src=x.photo;}});}catch(e){}if(tab()==='coGroup'||tab()==='coHub'||tab()==='coStoryPost')draw();}},function(){});}
function groupFeed(f){var by={},order=[];f.forEach(function(x){var k=x.author.id;if(!by[k]){by[k]=[];order.push(k);}by[k].push(x);});
 var fresh=function(k){return by[k].some(function(x){return !x.viewed;})?1:0;},last=function(k){return Math.max.apply(null,by[k].map(function(x){return x.at;}));};
 order.sort(function(a,b){return fresh(b)-fresh(a)||last(b)-last(a);});
 return order.reduce(function(out,k){return out.concat(by[k].sort(function(a,b){return a.at-b.at;}));},[]);}
function mineList(){var s=d.stories;if(!s||!s.mine)return [];return s.mineIds&&s.mineIds.length?s.mineIds:[s.mine.id];}
function storyMine(){return d.stories&&d.stories.mine;}
function storyOpen(i){story.directId='';story.idx=i;story.ownId='';story.err='';story.views=false;story.back=tab();story.pushed=tab()!=='coStory';var it=(d.stories&&d.stories.feed||[])[i];story.cur=(it&&it.photo)?{id:it.id,photo:it.photo,author:it.author,at:it.at,preview:true,no_forward:!!it.no_forward}:null;A.go('coStory');}
function storyOpenMine(){var m=storyMine();if(!m){storyPostOpen();return;}story.directId='';story.ownPos=0;story.ownId=mineList()[0];story.idx=-1;story.cur=null;story.err='';story.views=false;story.back=tab();story.pushed=tab()!=='coStory';A.go('coStory');}
function storySeed(id){var ps=d.pstories,items=(ps&&ps.items)||[],it=null;for(var i=0;i<items.length;i++)if(items[i].id===id)it=items[i];if(!it||!it.photo)return null;
 return {id:it.id,photo:it.photo,caption:'',at:it.at,privacy:'all',no_forward:true,views:0,mine:!!(ps&&ps.mine),viewers:[],likes:0,liked:false,author:(d.profile||my||{})};}
function profileStory(){var ps=d.pstories,items=((ps&&ps.items)||[]).filter(function(i){return !i.archived;});
 if(!items.length){if(ps&&ps.mine)storyPostOpen();return;}
 d.stories=d.stories||{};d.stories.mineIds=items.map(function(i){return i.id;});d.stories.mine=d.stories.mine||{id:items[0].id};
 story.directId='';story.ownPos=0;story.ownId=items[0].id;story.idx=-1;story.cur=storySeed(items[0].id);story.err='';story.views=false;story.back=tab();story.pushed=tab()!=='coStory';A.go('coStory');}
function storyTarget(){if(story.directId)return story.directId;if(story.ownId)return story.ownId;var f=(d.stories&&d.stories.feed)||[],it=f[story.idx];return it?it.id:'';}
function storyFetch(){
 var sid=storyTarget();if(!sid){draw();return;}
 var ep=epoch;
 req('story',{story:sid}).then(function(r){
  if(ep!==epoch||tab()!=='coStory')return;
  story.cur=r.story||null;story.err='';
  try{var nf=((d.stories&&d.stories.feed)||[]);var pos=nf.findIndex(function(x){return x.id===sid;});for(var k=pos+1;k<nf.length&&k<=pos+2;k++){if(nf[k]&&nf[k].photo){var pi=new Image();pi.decoding='async';pi.src=nf[k].photo;}}}catch(e){}
  ((d.stories&&d.stories.feed)||[]).forEach(function(x){if(x.id===sid)x.viewed=true;});
  buildRing();
  if(story.cur&&story.cur.no_forward)secure(true);
  draw();storyTimer();
 },function(e){if(ep!==epoch||tab()!=='coStory')return;story.err=e;draw();});
}
function storyTimer(){clearTimeout(story.timer);if(!story.cur||story.views||tab()!=='coStory')return;story.left=6000;story.from=Date.now();story.timer=setTimeout(storyNext,6000);}
var press=null,skipTap=false;
function stPause(on){var w=document.querySelector('.co-stwrap');if(!w||!story.cur||story.views)return;w.classList.toggle('hold',on);clearTimeout(story.timer);if(on)story.left-=Date.now()-story.from;else{story.from=Date.now();story.timer=setTimeout(storyNext,Math.max(300,story.left));}}
document.addEventListener('pointerdown',function(e){skipTap=false;if(!e.target.closest||!e.target.closest('.co-stbody'))return;press={x:e.clientX,y:e.clientY,t:Date.now()};stPause(true);});
document.addEventListener('pointerup',function(e){if(!press)return;var dx=e.clientX-press.x,dy=e.clientY-press.y,held=Date.now()-press.t>250;press=null;stPause(false);if(dy>90&&dy>Math.abs(dx)){skipTap=true;storyClose();}else if(dy<-70&&story.cur&&story.cur.mine){skipTap=true;handle('storyviews');}else if(held||Math.abs(dx)>40)skipTap=true;});
document.addEventListener('pointercancel',function(){if(press){press=null;stPause(false);}});
document.addEventListener('click',function(e){if(skipTap&&e.target.closest&&e.target.closest('.co-stbody')){e.stopImmediatePropagation();e.preventDefault();}skipTap=false;},true);
function storyNext(){clearTimeout(story.timer);var f=(d.stories&&d.stories.feed)||[];if(story.directId){story.directId='';storyClose();return;}if(story.ownId){var l=mineList();if(story.ownPos<l.length-1){story.ownId=l[++story.ownPos];story.cur=null;story.views=false;draw();storyFetch();return;}story.ownId='';story.idx=0;story.cur=null;draw();storyFetch();return;}story.views=false;if(story.idx<f.length-1){story.idx++;story.cur=null;draw();storyFetch();}else storyClose();}
function storyPrev(){clearTimeout(story.timer);if(story.ownId){if(story.ownPos>0){story.ownId=mineList()[--story.ownPos];story.cur=null;story.views=false;draw();storyFetch();}else{draw();storyTimer();}return;}if(story.idx>0){story.idx--;story.cur=null;draw();storyFetch();}else{draw();storyTimer();}}
function storyClose(){clearTimeout(story.timer);secure(false);var to=story.back&&pages.indexOf(story.back)>=0?story.back:'coGroup';story.cur=null;story.views=false;story.ownId='';if(story.pushed&&backStep()){story.pushed=false;return;}A.go(to);}
function storyPage(){
 var f=(d.stories&&d.stories.feed)||[], it=story.ownId?null:f[story.idx], cur=story.cur;
 var bar=function(i,at){return '<i class="'+(i<at?'on':i===at?'run':'')+'"></i>';},bars;
 if(story.directId)bars=bar(0,0);
 else if(story.ownId)bars=mineList().map(function(x,i){return bar(i,story.ownPos);}).join('');
 else{var group=f.filter(function(x){return it&&x.author.id===it.author.id;});bars=group.map(function(x,i){return bar(i,group.indexOf(it));}).join('');}
 var who=cur&&cur.author?cur.author:(it?it.author:null);
 var head='<div class="co-sthead"><span class="co-stbars">'+bars+'</span><div class="co-row co-between"><div class="co-row">'+(who?av(who,'co-mini'):'')+'<b class="co-stname">'+E(who?who.name:'')+'</b><span class="co-sttime">'+(cur?when(cur.at):'')+'</span></div><button type="button" class="co-b co-icon co-stclose" data-co="storyclose" aria-label="'+E(T('إغلاق','Close'))+'">'+XI+'</button></div></div>';
 if(story.err)return '<div class="co-stwrap">'+head+'<div class="co-stbody co-stfail"><p>'+E(error(story.err))+'</p>'+btn(T('رجوع','Back'),'storyclose')+'</div></div>';
 if(!cur)return '<div class="co-stwrap">'+head+'<div class="co-stbody co-stfail"><p>'+(window.__rmSpin?window.__rmSpin('sm'):T('جارٍ التحميل…','Loading…'))+'</p></div></div>';
 var foot='',heart=rxImg('❤️');
 if(cur.mine){
  foot='<div class="co-stfoot">'+btn(T('المشاهدات ','Views ')+n(cur.views)+(cur.likes?' <span class="co-likes">'+heart+n(cur.likes)+'</span>':''),'storyviews')+btn(T('قصة جديدة','New story'),'storyadd')+btn(T('حذف','Delete'),'storydel','co-danger')+'</div>'
   +(story.views?'<div class="co-stviews"><b>'+T('شاهد القصة','Seen by')+' ('+n(cur.views)+')</b>'+((cur.viewers||[]).length?(cur.viewers||[]).map(function(v){return person(v,v.liked?'<span class="co-liked" aria-label="'+E(T('أعجبته','Liked'))+'">'+heart+'</span>':'');}).join(''):small(T('لم يشاهدها أحد بعد.','Nobody has seen it yet.')))+'</div>':'');
 }else{
  foot=cur.no_forward?'<div class="co-stfoot"><span class="co-meta">'+T('لقط الشاشة ممنوع','Screenshots off')+'</span></div>':'';
 }
 return '<div class="co-stwrap" data-st="'+(cur.id)+'">'+head
  +'<div class="co-stbody"><img alt="" class="co-stblur" src="'+photo(cur.photo)+'"><img alt="" class="co-stimg" src="'+photo(cur.photo)+'">'
  +saudViewChip(cur.audio)
  +'<div class="co-stcaprow">'+(cur.caption?'<p class="co-stcap">'+E(cur.caption)+'</p>':'')+((cur.mine)?'':'<button type="button" class="co-b co-heart'+(cur.liked?' on':'')+'" data-co="storylike" aria-pressed="'+!!cur.liked+'" aria-label="'+E(T('تفاعل بالقلب الأخضر','React with a green heart'))+'">'+heart+'</button>')+'</div>'
  +'<button type="button" class="co-stzone co-stnext" data-co="storynext" aria-label="'+E(T('التالي','Next'))+'"></button>'
  +'<button type="button" class="co-stzone co-stprev" data-co="storyprev" aria-label="'+E(T('السابق','Previous'))+'"></button>'
  +'</div>'+foot+'</div>';
}
var SNOTE='<svg viewBox="0 -960 960 960" fill="currentColor" aria-hidden="true"><path d="M280-240v-480h80v480h-80ZM440-80v-800h80v800h-80ZM120-400v-160h80v160h-80Zm480 160v-480h80v480h-80Zm160-160v-160h80v160h-80Z"/></svg>';
/* ===== صوت الاستوري: بحث في مكتبة المقاطع، معاينة، وشيب بيتحرك على القصة ===== */
var SAUD={open:0,q:'',res:[],busy:0,el:null};
function saudSec(ms){var s=Math.max(0,Math.round((Number(ms)||0)/1000));return s+' '+T('ث','s');}
var SAUDT=null;
function saudInput(v){
 SAUD.q=String(v||'');
 if(SAUDT)clearTimeout(SAUDT);
 SAUDT=setTimeout(function(){SAUDT=null;saudSearch(SAUD.q,1);},350);
}
function saudRowsHTML(){
 if(SAUD.busy)return '<p class="co-meta">'+(window.__rmSpin?window.__rmSpin('sm'):T('جارٍ البحث…','Searching…'))+'</p>';
 if(!SAUD.res.length)return '<p class="co-meta">'+T('مفيش نتايج. جرّب كلمة تانية.','No matches. Try another word.')+'</p>';
 return SAUD.res.map(function(it){
  return '<div class="co-saudrow"><div class="co-saudt"><b>'+E(it.title)+'</b><i>'+E(it.sub||'')+' · '+saudSec(it.dur)+'</i></div>'
   +'<button type="button" class="co-sauduse" data-co="sauduse:'+E(it.id)+'">'+T('استخدم','Use')+'</button></div>';}).join('');
}
function saudPaint(){var box=node('co-saudlist');if(box)box.innerHTML=saudRowsHTML();}
function saudSearch(q,keepOpen){
 SAUD.q=String(q||'');SAUD.busy=1;saudPaint();
 req('audioSearch',{q:SAUD.q,limit:24}).then(function(r){SAUD.busy=0;SAUD.res=(r&&r.items)||[];if(keepOpen&&SAUD.open&&node('co-saudlist'))saudPaint();else draw();},function(){SAUD.busy=0;SAUD.res=[];if(keepOpen&&SAUD.open&&node('co-saudlist'))saudPaint();else draw();});
}
function saudPick(it){story.audio={id:it.id,title:it.title,sub:it.sub||'',dur:Number(it.dur)||0,url:it.url,x:50,y:78,start:0,scale:1};SAUD.open=1;saudPlay(it.url,0,true);draw();}
function saudAbs(u){u=String(u||'');if(!u)return '';if(/^(https?:|data:|blob:)/i.test(u))return u;if(u.charAt(0)==='/')return 'https://rafiq-community.rfyqalmslm60.workers.dev'+u;return u;}
var saudWhy='';
function saudPlay(url,from,quiet){try{if(SAUD.el){SAUD.el.pause();SAUD.el=null;}var src=saudAbs(url);if(!src){try{A.toast(T('الرابط مش موجود','No audio link'));}catch(e){}return;}var a=new Audio(src);a.preload='auto';SAUD.el=a;a.currentTime=Math.max(0,(Number(from)||0)/1000);a.play().catch(function(err){if(SAUD.el!==a||(err&&err.name==='AbortError'))return;saudWhy=(err&&err.name)||'';fetch(src).then(function(r){if(!r.ok){saudWhy='HTTP '+r.status;throw 0;}return r.blob();}).then(function(b){if(SAUD.el!==a)return;a.src=URL.createObjectURL(new Blob([b],{type:'audio/mpeg'}));return a.play();}).catch(function(){try{console.warn('saud play failed',src,err&&err.name);if(!quiet)A.toast(T('مش قادر يشغّل الصوت','Could not play audio')+(saudWhy?' ('+saudWhy+')':''));}catch(e){}});});}catch(e){}}
function saudStop(){try{if(SAUD.el){SAUD.el.pause();SAUD.el=null;}}catch(e){}}
function saudChip(){var a=story.audio;if(!a)return '';
 return '<div class="co-audiochip as'+((Number(a.style)||0)%4)+'" id="co-audiochip" style="left:'+(Number(a.x)||50)+'%;top:'+(Number(a.y)||78)+'%;transform:translate(-50%,-50%) scale('+(Math.max(0.7,Math.min(2,Number(a.scale)||1)))+')" role="button" tabindex="0" aria-label="'+E(a.title)+'">'
  +'<span class="co-acnote">'+SNOTE+'</span><span class="co-actx"><b>'+E(a.title)+'</b><i>'+E(a.sub||T('مقطع صوتي','Audio'))+'</i></span><span class="co-eq"><u></u><u></u><u></u><u></u><u></u></span></div>';}
function saudSheet(){var a=story.audio;
 var rows=SAUD.busy?'<p class="co-meta">'+(window.__rmSpin?window.__rmSpin('sm'):T('جارٍ البحث…','Searching…'))+'</p>':(SAUD.res.length?SAUD.res.map(function(it){
  return '<div class="co-saudrow"><div class="co-saudt"><b>'+E(it.title)+'</b><i>'+E(it.sub||'')+' · '+saudSec(it.dur)+'</i></div>'
   +'<button type="button" class="co-sauduse" data-co="sauduse:'+E(it.id)+'">'+T('استخدم','Use')+'</button></div>';}).join('')
  :'<p class="co-meta">'+T('مفيش نتايج. جرّب كلمة تانية.','No matches. Try another word.')+'</p>');
 return '<div class="co-edshade" data-co="saudio"></div><div class="co-edsheet co-saudsheet"><h3>'+T('صوت على القصة','Sound on your story')+'</h3>'
  +'<input id="co-saudq" class="co-saudq" type="search" placeholder="'+E(T('ابحث: أذان، دعاء، تلاوة…','Search: adhan, dua, recitation…'))+'" value="'+E(SAUD.q)+'" oninput="saudInput(this.value)" onkeydown="if(event.key==&quot;Enter&quot;||event.keyCode===13){event.preventDefault();saudSearch(this.value);return false;}">'
  +(a?'<div class="co-saudcur"><span>'+SNOTE+' '+E(a.title)+'</span><button type="button" class="co-sauduse" data-co="saudclear">'+T('شيله','Remove')+'</button></div>':'')
  +'<div class="co-saudlist" id="co-saudlist">'+rows+'</div>'
  +(a?'<button type="button" class="co-edgo co-wide" data-co="saudio">'+T('تم','Done')+'</button>'
     :'<button type="button" class="co-edgo co-wide" data-co="saudgo">'+T('بحث','Search')+'</button>')+'</div>';}

function saudViewChip(a){if(!a||!a.url)return '';
 return '<div class="co-audiochip co-audiochip-v as'+((Number(a.style)||0)%4)+'" data-co="saudv:'+E(a.url)+'" style="left:'+(Number(a.x)||50)+'%;top:'+(Number(a.y)||78)+'%"><span class="co-acnote">'+SNOTE+'</span><span class="co-actx"><b>'+E(a.title||'')+'</b><i>'+E(a.sub||'')+'</i></span><span class="co-eq"><u></u><u></u><u></u><u></u><u></u></span></div>';}
function saudBind(){var el=node('co-audiochip');if(!el||!story.audio||el.__b)return;el.__b=1;el.style.touchAction='none';
 var pts=new Map(),base=0,baseS=1,raf=0,moved=0,multi=false,rc=null;
 var dist=function(){var p=Array.from(pts.values());return p.length<2?0:Math.hypot(p[0].x-p[1].x,p[0].y-p[1].y);};
 /* الرسم مرة واحدة في كل فريم: الحركة تمشي مع الصباع من غير تقطيع */
 var paint=function(){raf=0;var a=story.audio;if(!a)return;el.style.left=a.x+'%';el.style.top=a.y+'%';el.style.transform='translate(-50%,-50%) scale('+(Number(a.scale)||1)+')';};
 var ask=function(){if(!raf)raf=requestAnimationFrame(paint);};
 el.addEventListener('pointerdown',function(e){e.preventDefault();try{el.setPointerCapture(e.pointerId);}catch(x){}if(!pts.size){moved=0;multi=false;rc=el.parentElement.getBoundingClientRect();el.classList.add('drag');}pts.set(e.pointerId,{x:e.clientX,y:e.clientY});if(pts.size===2){multi=true;base=dist();baseS=Number(story.audio.scale)||1;}});
 el.addEventListener('pointermove',function(e){var o=pts.get(e.pointerId);if(!o||!story.audio)return;var dx=e.clientX-o.x,dy=e.clientY-o.y;pts.set(e.pointerId,{x:e.clientX,y:e.clientY});moved+=Math.abs(dx)+Math.abs(dy);
  if(pts.size>1){if(base>10){story.audio.scale=Math.max(0.7,Math.min(2,baseS*dist()/base));ask();}return;}
  if(!rc||!rc.width||!rc.height)return;
  story.audio.x=Math.max(5,Math.min(95,Number(story.audio.x)+dx/rc.width*100));story.audio.y=Math.max(5,Math.min(95,Number(story.audio.y)+dy/rc.height*100));ask();});
 var end=function(e){if(!pts.delete(e.pointerId)||pts.size)return;el.classList.remove('drag');
  if(e.type==='pointerup'&&!multi&&moved<8&&story.audio){story.audio.style=((Number(story.audio.style)||0)+1)%4;el.className=el.className.replace(/\bas\d\b/,'as'+story.audio.style);}};
 el.addEventListener('pointerup',end);el.addEventListener('pointercancel',end);}
function coverFix(){var c=document.body.classList.contains('co-prof-page')&&document.querySelector('.co-prof .co-cover'),v=node('view');if(!c||!v||c.__f)return;c.__f=1;
 var st=parseFloat(getComputedStyle(document.documentElement).paddingTop)||0,bar=node('tbar'),br=bar&&bar.getBoundingClientRect(),want=br&&br.height?br.bottom+6:st+54;
 var shift=want-(c.getBoundingClientRect().top+v.scrollTop);if(Math.abs(shift)>.5){c.style.setProperty('margin-top',shift+'px','important');}}
new MutationObserver(function(){saudBind();requestAnimationFrame(coverFix);}).observe(document.body,{childList:true,subtree:true});
document.addEventListener('click',function(e){var t=e.target;if(!t.closest||t.closest('button,a,input'))return;
 for(var n=t;n&&n!==document.body&&!n.classList.contains('card');n=n.parentElement){var b=n.querySelectorAll('[data-co^="mod:"]');if(b.length===1){b[0].click();return;}if(b.length>1)return;}});
/* شريط المحادثة يفضل ثابت: الحاوية نفسها ما تتمررش، الرسائل بس */
function pinChat(){var r=document.body.classList.contains('co-chat-page')&&document.querySelector('.co-root');if(r&&r.scrollTop)r.scrollTop=0;}
document.addEventListener('scroll',pinChat,true);setInterval(pinChat,400);
function saudBindOld(){var el=node('co-audiochip');if(!el||!story.audio||el.__b)return;el.__b=1;
 var stage=el.parentElement;
 el.addEventListener('pointerdown',function(ev){
  ev.preventDefault();try{el.setPointerCapture(ev.pointerId);}catch(e){}
  var mv=function(e){if(pts&&Object.keys(pts).length>=2)return;/* إصبعين = تكبير، مش سحب: الشيب ميتنطش بين الصوابع */var r=stage.getBoundingClientRect();if(!r.width||!r.height)return;
   var x=((e.clientX-r.left)/r.width)*100,y=((e.clientY-r.top)/r.height)*100;
   // حركة حرة: الشيب يفضل كامل جوه الصورة، من غير أي التقاط لمكان ثابت
   var hw=(el.offsetWidth/2)/r.width*100,hh=(el.offsetHeight/2)/r.height*100;
   story.audio.x=Math.max(hw,Math.min(100-hw,x));story.audio.y=Math.max(hh,Math.min(100-hh,y));
   el.style.left=story.audio.x+'%';el.style.top=story.audio.y+'%';};
  var up=function(){el.removeEventListener('pointermove',mv);el.removeEventListener('pointerup',up);el.removeEventListener('pointercancel',up);};
  el.addEventListener('pointermove',mv);el.addEventListener('pointerup',up);el.addEventListener('pointercancel',up);
  /* تكبير/تصغير بإصبعين: المسافة بين الإصبعين نسبة لحجم الشيب، بحد أدنى 0.7 وأقصى 2 */
  var pts={},base=0,baseS=1;
  var dist=function(){var k=Object.keys(pts);if(k.length<2)return 0;var a=pts[k[0]],b=pts[k[1]];return Math.hypot(a.x-b.x,a.y-b.y);};
  var setScale=function(v){var sc=Math.max(0.7,Math.min(2,v));story.audio.scale=sc;el.style.transform='translate(-50%,-50%) scale('+sc+')';};
  el.addEventListener('pointerdown',function(e){try{el.setPointerCapture(e.pointerId);}catch(x){}pts[e.pointerId]={x:e.clientX,y:e.clientY};if(Object.keys(pts).length===2){base=dist();baseS=Math.max(0.7,Math.min(2,Number(story.audio.scale)||1));}});
  el.addEventListener('pointermove',function(e){if(!pts[e.pointerId])return;pts[e.pointerId]={x:e.clientX,y:e.clientY};if(Object.keys(pts).length>=2&&base>10){e.preventDefault();setScale(baseS*(dist()/base));}});
  var clr=function(e){delete pts[e.pointerId];if(Object.keys(pts).length<2)base=0;};
  el.addEventListener('pointerup',clr);el.addEventListener('pointercancel',clr);
 });
}
function storyPostPage(){
 var s=d.stories||{},peers=s.peers||[],sp=story.sp,mine=s.mine,circ=sp.privacy==='circle';
 var list=function(mode){if(!peers.length)return small(T('لا يوجد أحد في مجموعاتك بعد.','Nobody in your groups yet.'));return '<div class="co-chklist">'+peers.map(function(x){return '<label class="co-chk"><input type="checkbox" data-copick="'+mode+':'+x.id+'"'+(sp[mode][x.id]?' checked':'')+'><span class="co-ck-av">'+av(x,'co-mini')+'</span><span class="co-ck-n">'+E(x.name)+vf(x)+'</span></label>';}).join('')+'</div>';};
 var opt=function(label,on,act){return '<button type="button" class="co-opt" data-co="'+act+'" aria-pressed="'+on+'"><span>'+label+'</span><i class="co-radio'+(on?' on':'')+'"></i></button>';};
 var sw=function(label,on,act){return '<div class="co-opt"><span>'+label+'</span>'+tgSwitch(on,act,label)+'</div>';};
 var sheet=!sset?'':'<div class="co-edshade" data-co="sset"></div><div class="co-edsheet"><h3>'+T('من يرى القصة؟','Who can see it?')+'</h3>'+opt(T('الكل','Everyone'),!circ,'sprivacy:all')+opt(T('أشخاص محددون','Selected people'),circ,'sprivacy:circle')+(circ?list('include'):'')
  +'<button type="button" class="co-opt" data-co="sec:exc"><span>'+T('إخفاء عن أشخاص','Hide from people')+'</span><span>'+(Object.keys(sp.exclude).length?n(Object.keys(sp.exclude).length):'＋')+'</span></button>'+(d.sec==='exc'?list('exclude'):'')
  +(s.hours?'<h3>'+T('تختفي بعد','Disappears after')+'</h3><div class="co-seg co-hours">'+[6,12,24,48].map(function(h){return '<button type="button" class="'+((sp.hours||24)===h?'on':'')+'" data-co="shours:'+h+'">'+n(h)+' '+T('ساعة','h')+'</button>';}).join('')+'</div>':'')
  +sw(T('السماح بلقطة الشاشة','Allow screenshots'),!sp.noForward,'sopt:shot')+sw(T('إبقاؤها في بروفايلي','Keep on my profile'),!!sp.pin,'sopt:pin')
  +'<button type="button" class="co-edgo co-wide" data-co="sset">'+T('تم','Done')+'</button></div>';
 var tx=!!story.text,img=!tx&&!!story.spost,fx=FX[story.fx||0][2],bg=BG[story.bg||0];
 var cap=function(ph){return '<textarea id="co-spcap" maxlength="200" rows="'+(tx?5:1)+'" placeholder="'+E(ph)+'">'+E(sp.caption||'')+'</textarea>';};
 return '<div class="co-ed co-sed co-sp2">'+pPick('co-spfile')
  +'<div class="co-sptop"><button type="button" class="co-spround" data-co="sclose" aria-label="'+T('إغلاق','Close')+'">'+XI+'</button><div class="co-spmode"><button type="button" class="'+(tx?'':'on')+'" data-co="smode:0">'+T('صورة','Photo')+'</button><button type="button" class="'+(tx?'on':'')+'" data-co="smode:1">'+T('نص','Text')+'</button></div>'+(img?'<button type="button" class="co-spround" data-co="spick" aria-label="'+T('تغيير الصورة','Change photo')+'">'+PLI+'</button>':'<span class="co-spround"></span>')+'</div>'
  +'<div class="co-spstage"'+(tx?' style="background:linear-gradient(160deg,'+bg[0]+','+bg[1]+')"':'')+'>'+(tx?cap(T('اكتب آية أو ذكرًا أو خاطرة…','Type something…')):img?'<img alt="" src="'+story.spost+'" style="filter:'+fx+'">':'<button type="button" class="co-edpick" data-co="spick">'+PLI+'<span>'+T('اختر صورة','Choose a photo')+'</span></button>')+saudChip()+'</div>'
  +(tx?'<div class="co-sprow">'+BG.map(function(c,i){return '<button type="button" class="co-spdot'+((story.bg||0)===i?' on':'')+'" style="background:'+c[0]+'" data-co="sbg:'+i+'" aria-label="'+T('خلفية ','Background ')+(i+1)+'"></button>';}).join('')+'</div>':'')
  +(img?'<div class="co-sprow">'+FX.map(function(f,i){return '<button type="button" class="co-spfx'+((story.fx||0)===i?' on':'')+'" data-co="sfx:'+i+'"><img alt="" src="'+story.spost+'" style="filter:'+f[2]+'"><span>'+T(f[0],f[1])+'</span></button>';}).join('')+'</div><div class="co-spcapbar">'+cap(T('أضف تعليقًا…','Add a caption…'))+'</div>':'')
  +'<div class="co-spfoot"><button type="button" class="co-edchip co-saudbtn" data-co="saudio">'+SNOTE+' '+T('صوت','Sound')+'</button><button type="button" class="co-edchip" data-co="sset">'+(circ?T('أشخاص محددون','Selected'):T('الكل','Everyone'))+'، '+n(sp.hours||24)+' '+T('ساعة','h')+'</button><button type="button" class="co-edgo" data-co="sppost">'+T('انشر قصتك','Share story')+'</button></div>'+sheet+(SAUD.open?saudSheet():'')+'</div>';
}

function storiesRow(){
 var s=d.stories||{};
 var mine=s.mine,groups=[],seenIds={};
 (s.feed||[]).forEach(function(x,i){var g=seenIds[x.author.id];if(!g){g=seenIds[x.author.id]={author:x.author,first:i,open:-1};groups.push(g);}if(!x.viewed&&g.open<0)g.open=i;});
 var one=function(g){
  return '<button type="button" class="co-st'+(g.open<0?' seen':'')+'" data-co="storyopen:'+(g.open<0?g.first:g.open)+'"><span class="co-stav">'+av(g.author,'')+'</span><span class="co-stn">'+E(String(g.author.name||'').split(' ')[0])+'</span></button>';
 };
 var own='<div class="co-stown"><button type="button" class="co-st'+(mine?'':' add')+'" data-co="storymine"><span class="co-stav">'+av(my||{},'')+'</span><span class="co-stn">'+T('قصتك','Your story')+'</span></button><button type="button" class="co-stadd" data-co="storyadd" aria-label="'+E(T('أضف قصة','Add a story'))+'">'+PLI+'</button></div>';
 return '<div class="co-stories" role="list" aria-label="'+E(T('القصص','Stories'))+'">'+own+groups.map(one).join('')+'</div>';
}
function storyPostOpen(){story.spost='';story.spostPath='';story.audio=null;SAUD.open=0;SAUD.q='';SAUD.res=[];saudStop();story.text=false;story.fx=0;story.bg=0;var s=d.stories||{};story.sp={privacy:(s.mine&&s.mine.privacy)||'all',include:{},exclude:{},noForward:s.mine?!!s.mine.no_forward:true,caption:''};((s.include)||[]).forEach(function(id){story.sp.include[id]=1;});((s.exclude)||[]).forEach(function(id){story.sp.exclude[id]=1;});story.back=tab();sset=false;A.go('coStoryPost');setTimeout(function(){if(story.spost)return;var f=node('co-spfile');if(f)f.click();else pickFile('co-spfile');},120);}
var BG=[['#0f5b46','#083527'],['#1f3b73','#0c1838'],['#6b2d5c','#2c1030'],['#8a4b12','#3a1d05'],['#23282d','#0a0c0e']];
var FX=[['أصلي','Original','none',0],['دافئ','Warm','sepia(.3) saturate(1.3)',0],['بارد','Cool','hue-rotate(12deg) saturate(1.1)',0],['زاهي','Vivid','saturate(1.6) contrast(1.1)',0],['أبيض وأسود','B&W','grayscale(1)',0],['صباح','Morning','brightness(1.09) saturate(1.18) sepia(.1)',1],['ليل','Night','brightness(.9) contrast(1.14) saturate(1.05) hue-rotate(-8deg)',2],['حنين','Faded','sepia(.42) contrast(.94) brightness(1.06)',1],['سينما','Cinema','contrast(1.2) saturate(1.12) brightness(.97) hue-rotate(-5deg)',2],['حبيبات','Grain','contrast(1.06) saturate(.96)',3],['ضوء دافئ','Sunbeam','brightness(1.06) sepia(.22) saturate(1.3) contrast(1.03)',1],['أخضر رفيق','Rafiq','hue-rotate(-16deg) saturate(1.22) brightness(1.02)',0]];
function textShot(t){var c=document.createElement('canvas');c.width=540;c.height=960;var x=c.getContext('2d'),b=BG[story.bg||0],g=x.createLinearGradient(0,0,540,960);g.addColorStop(0,b[0]);g.addColorStop(1,b[1]);x.fillStyle=g;x.fillRect(0,0,540,960);
 x.fillStyle='#fff';x.textAlign='center';x.direction='rtl';x.font='700 40px sans-serif';var lines=[];t.split('\n').forEach(function(p){var l='';p.split(/\s+/).forEach(function(w){var n=l?l+' '+w:w;if(l&&x.measureText(n).width>460){lines.push(l);l=w;}else l=n;});lines.push(l);});
 lines.forEach(function(l,i){x.fillText(l,270,480+(i-(lines.length-1)/2)*60,480);});return c.toDataURL('image/jpeg',.82);}
var __grain=null;function grainTile(){if(__grain)return __grain;var c=document.createElement('canvas');c.width=c.height=96;var x=c.getContext('2d'),d=x.createImageData(96,96);for(var i=0;i<d.data.length;i+=4){var v=128+(Math.random()*90-45);d.data[i]=d.data[i+1]=d.data[i+2]=v;d.data[i+3]=255;}x.putImageData(d,0,0);__grain=c;return c;}
function fxShot(src,fx,ok){var i=new Image();i.onload=function(){var c=document.createElement('canvas');c.width=i.width;c.height=i.height;var x=c.getContext('2d');var css=Array.isArray(fx)?fx[2]:fx,mode=Array.isArray(fx)?(fx[3]||0):0;x.filter=css;x.drawImage(i,0,0);x.filter='none';if(mode===1){var g=x.createRadialGradient(c.width/2,c.height*.42,c.width*.18,c.width/2,c.height/2,c.width*.92);g.addColorStop(0,'rgba(255,236,200,0)');g.addColorStop(1,'rgba(28,16,0,.30)');x.fillStyle=g;x.fillRect(0,0,c.width,c.height);}else if(mode===2){var g2=x.createRadialGradient(c.width/2,c.height*.45,c.width*.16,c.width/2,c.height/2,c.width*.95);g2.addColorStop(0,'rgba(0,0,0,0)');g2.addColorStop(1,'rgba(0,0,0,.42)');x.fillStyle=g2;x.fillRect(0,0,c.width,c.height);}else if(mode===3){var t=grainTile(),p=x.createPattern(t,'repeat');x.globalAlpha=.13;x.fillStyle=p;x.fillRect(0,0,c.width,c.height);x.globalAlpha=1;}var q=.88,o=c.toDataURL('image/jpeg',q);while(o.length>380000&&q>.4){q-=.08;o=c.toDataURL('image/jpeg',q);}ok(o);};i.onerror=function(){ok(src);};i.src=src;}
function storyPostSend(){
 var cap=node('co-spcap');if(cap)story.sp.caption=cap.value;
 if(story.text){var t=String(story.sp.caption||'').trim();if(!t){A.toast(T('اكتب نص القصة أولًا.','Write something first.'));return;}story.spost=textShot(t);}
 else if(story.spost&&story.fx){var f=FX[story.fx];story.fx=0;fxShot(story.spost,f,function(o){story.spost=o;storyPostSend();});return;}
 if(!story.spost){failure='bad_image';draw();return;}
 var sp=story.sp,inc=Object.keys(sp.include),exc=Object.keys(sp.exclude);
 if(sp.privacy==='circle'&&!inc.length){A.toast(T('اختر من يراها من «معارفي».','Pick who sees it in “My circle”.'));return;}
 run('storyPost',{photo:story.spostPath||story.spost,audio:story.audio?{id:story.audio.id,start:story.audio.start||0,x:story.audio.x,y:story.audio.y,...(story.audio.style?{style:story.audio.style}:{})}:undefined,caption:story.text?'':sp.caption||'',privacy:sp.privacy,include:inc,exclude:exc,noForward:!!sp.noForward,...(sp.hours&&sp.hours!==24?{hours:sp.hours}:{})},function(r){
  story.spost='';story.spostPath='';A.toast(T('تم نشر القصة','Story posted'));
  if(sp.pin&&r&&r.story)req('storyPin',{story:r.story.id,pin:true}).then(function(){},function(){A.toast(T('نُشرت القصة، وتعذّر تثبيتها في البروفايل.','Posted, but could not pin it to your profile.'));});
  if(r&&r.story&&d.stories)d.stories.mineIds=mineList().concat(r.story.id);
  if(r&&r.story&&d.stories)d.stories.mine={id:r.story.id,photo:story.spost,privacy:sp.privacy,no_forward:!!sp.noForward,at:r.story.at,views:0};
  loadStories();storyClose();
 });
}

var prevAfter=A.after;A.after=function(k){if(prevAfter)prevAfter.apply(this,arguments);if(k!=='coChat'){vdClose();delClose();}document.body.classList.toggle('co-chat-page',k==='coChat');document.body.classList.toggle('co-page',String(k).indexOf('co')===0);document.body.classList.toggle('co-story-page',k==='coStory');document.body.classList.toggle('co-prof-page',k==='coProfile');if(k!=='coChat'){stopSocket();vp.pause();}if(k==='home'||k==='set')queueMicrotask(maybeOffer);};
function maybeOffer(){
 if(setupOffered||!meLoaded||my||!userId||['home','set'].indexOf(tab())<0||document.hidden)return;
 if(document.getElementById('modal')||document.querySelector('.pgo.on'))return;
 try{if(sessionStorage.getItem('co_seen_'+userId))return;sessionStorage.setItem('co_seen_'+userId,'1');}catch(e){}
 setupOffered=true;
}
var pendingChat=null;
function chatScrollTo(mid){if(!mid)return;var n=0;var t=function(){var el=document.querySelector('[data-id="'+mid+'"]');if(el&&el.scrollIntoView){el.scrollIntoView({block:'center'});return;}if(++n<40)setTimeout(t,250);};setTimeout(t,500);}
var oldAuth=window.__rmCommunityAuth;
window.__rmCommunityAuth=function(id){if(oldAuth)oldAuth(id);id=String(id||'');if(id===userId)return;ch=null;chEd=null;chShot=chText='';setTimeout(checkInvites,3000);epoch++;userId=id;groupId=personId=draft=editPhoto=failure=menu=rx='';stopSocket();d={};my=null;meLoaded=false;setupOffered=false;sendAttempt=null;
  if(id)cacheLoad();else cacheDrop();
 if(!id){pendingChat=null;if(pages.indexOf(tab())>=0)show('coHub');return;}
 var e=epoch;req('me',{}).then(function(r){if(e!==epoch)return;apply(r);maybeOffer();
  if(pendingChat&&pendingChat.g&&userId&&tab()==='coChat'){var pc=pendingChat;pendingChat=null;try{openGroup(pc.g,'coChat');}catch(x){}load('coChat');chatScrollTo(pc.mid);return;}
  pendingChat=null;
  if(pages.indexOf(tab())>=0)draw();else if(tab()==='set')paintSettings();},function(){});
};
function paintSettings(){var slot=node('co-account');if(!slot||!my)return;slot.innerHTML='<div class="co-tggroup"><div class="co-tgrow"><button type="button" class="co-tgbtn" data-co="profile:'+my.id+'" aria-label="'+E(T('ملفي الشخصي','My profile'))+'">'+av(my,'co-mini')+'<div class="co-tgtxt"><div class="co-tglab co-trunc">'+E(my.name)+vf(my)+'</div><div class="co-tgsub">'+tag(my.username)+'</div></div>'+TG_CHEV+'</button></div></div>';}
var settings=A.V.set;A.V.set=function(){var h=settings.apply(this,arguments);queueMicrotask(paintSettings);return h;};
function val(id){var x=node(id);return x?x.value.trim():'';}
function bioPaint(v){var n=Array.from(String(v==null?'':v)).length,c=node('co-biocount');if(c){c.innerHTML='<bdi dir="ltr">'+n+' / 150</bdi>';c.classList.toggle('full',n>=150);}}
function bioBlock(){var v=(d.formBio!=null?d.formBio:((my&&my.bio)||''));return '<div class="pf-group pf-bio"><div class="pf-row"><label for="co-bio">'+T('نبذة','Bio')+'</label><div class="pf-in"><textarea id="co-bio" class="pf-ta" rows="2" maxlength="150" placeholder="'+E(T('اكتب نبذة قصيرة عنك','Write a short bio about yourself'))+'">'+E(v)+'</textarea></div><span class="pf-count" id="co-biocount"><bdi dir="ltr">0 / 150</bdi></span>'+btn(d.saved?T('تم الحفظ','Saved'):T('حفظ','Save'),'saveProfile','co-primary co-rowsave')+'</div></div>';}
function saveForm(){d.formName=val('co-name');d.formUser=val('co-un');var bb=node('co-bio');if(bb)d.formBio=bb.value;}
function run(op,args,next){if(working){/* بدل ما نبلع الطلب في صمت: لو الحفظ اتداس والحقل شغّال، نستنى ونعيد */if(op==='saveProfile'&&!run._q){run._q=1;setTimeout(function(){run._q=0;try{run(op,args,next);}catch(e){}},450);}return;}working=true;failure='';var ep=epoch;var _ae=document.activeElement;/* ممنوع سحب التركيز من حقل بيكتب فيه المستخدم: ده كان بيخلي الكيبورد يرفّ */if(op!=='send'&&_ae&&!/^(INPUT|TEXTAREA)$/.test(_ae.tagName)&&!_ae.isContentEditable)_ae.blur();req(op,args).then(function(r){working=false;if(ep!==epoch)return;apply(r);if(next)next(r);else load(tab());},function(e){working=false;if(ep!==epoch)return;failure=e;draw();});}
function markDelivered(){var lg='ar';try{if(window.RMI&&window.RMI.lang()==='en')lg='en';}catch(e){}req('deliver',{lang:lg}).then(function(){},function(){});}
function chatPicker(){
 var old=document.getElementById('co-pickchat');if(old)old.remove();
 var w=document.createElement('div');w.id='co-pickchat';w.className='co-pickchat';
 w.innerHTML='<div class="co-pickbox" role="dialog"><h3>'+T('المحادثات','Chats')+'</h3><div class="co-picklist"><p class="co-meta">'+T('جارٍ التحميل…','Loading…')+'</p></div></div>';
 document.body.appendChild(w);var list=w.querySelector('.co-picklist'),tries=0;
 w.addEventListener('click',function(e){var b=e.target.closest('[data-g]');if(b){w.remove();openGroup(b.getAttribute('data-g'),'coChat');load('coChat');}else if(e.target===w)w.remove();});
 (function go(){if(!w.isConnected)return;
  if(!userId){if(++tries<15)return setTimeout(go,300);w.remove();show('coHub');return;}
  req('home',{}).then(function(r){var gs=(r.groups||[]).slice().sort(function(a,b){return new Date(b.last_at||0)-new Date(a.last_at||0);});
   list.innerHTML=gs.map(function(g){return '<button type="button" class="co-chatrow" data-g="'+E(g.id)+'">'+av(g)+'<span class="co-flex"><b class="co-trunc co-title">'+E(g.name)+'</b><span class="co-meta co-trunc">'+(g.kind==='dm'?T('خاص','Private'):T('جروب','Group'))+(g.last_text?' · '+preview(g):'')+'</span></span>'+(g.unread?'<b class="co-unread">'+n(g.unread)+'</b>':'')+'</button>';}).join('')||'<p class="co-meta">'+T('لا توجد محادثات بعد','No chats yet')+'</p>';
  },function(e){list.innerHTML='<p class="co-meta">'+error(e)+'</p>';});
 })();}
document.addEventListener('click',function(e){var b=e.target.closest&&e.target.closest('[data-go="aihist"]');if(!b||!b.querySelector('.ti-msg'))return;e.preventDefault();e.stopImmediatePropagation();try{if(window.nwSeen)window.nwSeen('aihist');}catch(x){}chatPicker();},true);
window.__rmOpenChat=function(){markDelivered();var n=0;(function t(){
 if(!userId){if(++n<20)setTimeout(t,400);else show('coHub');return;}
 req('home',{}).then(function(r){var gs=(r.groups||[]).slice().sort(function(a,b){return new Date(b.last_at||0)-new Date(a.last_at||0);});
  if(groupId&&gs.some(function(g){return g.id===groupId;}))show('coChat');else if(gs.length)openGroup(gs[0].id,'coChat');else show('coHub');},function(){show('coHub');});
})();};
function openGroup(g,screen){if(g!==groupId){stopSocket();callCursor=0;groupId=g;d.link=null;d.linkDay=0;d.linkFetch=0;d.gp=false;d.inv=false;d.group=null;d.progress=null;d.history=null;d.query='';d.searched=false;cacheOpen(g);searchResult=null;try{draft=localStorage.getItem('co_draft_'+g)||'';}catch(x){draft='';}rx='';sendAttempt=null;replyTo=null;picker='';pickItems=[];scrollerPos=null;gtab='home';}menu='';failure='';show(screen);}
var lastAct='',okAct=false;
function appAsk(msg,yes,no){delClose();stPause(true);var w=document.createElement('div');w.className='co-delwrap';w.innerHTML='<div class="co-delbox" role="alertdialog"><p></p><button type="button" class="red">'+T('موافق','OK')+'</button><button type="button">'+T('إلغاء','Cancel')+'</button></div>';w.querySelector('p').textContent=msg;
 var b=w.querySelectorAll('button'),end=function(ok){w.remove();if(ok){if(yes)yes();}else{stPause(false);if(no)no();}};b[0].onclick=function(){end(true);};b[1].onclick=function(){end(false);};w.onclick=function(e){if(e.target===w)end(false);};document.body.appendChild(w);}
window.__rmAsk=appAsk;
function ask(msg){if(okAct){okAct=false;return true;}var act=lastAct;appAsk(msg,function(){okAct=true;handle(act);okAct=false;});return false;}
function handle(a){lastAct=a;if(/^ch(open|close|edit|img|send|del|mod|menu|menuclose|cancel|bell|pic|pin|jump|info|iback|ibell|ishare|icopy|story|storynext|storyclose|istpost)(:|$)/.test(a)){var cp=a.split(':');chAct(cp[0],cp[1]);return;}var parts=a.split(':'), key=parts[0], v=parts[1], z=parts[2];failure='';
 switch(key){case 'login':window.__rmAuthOpenUi();break;case 'refresh':load(tab());break;case 'setup':d.saved=false;d.formName=d.formUser=null;d.formBio=null;editPhoto='';show('coUser');break;case 'vpop':vpopOpen(v);break;case 'vpopch':vpopOpen((ch&&ch.oid)||null);break;case 'vpopclose':vpopClose();break;case 'vpopowner':vpopOwner();break;case 'dm':run('dm',{person:personId||v},function(r){if(r&&r.id)openGroup(r.id,'coChat');});break;case 'profile':pmenu=false;personId=v;d.profile=my&&v===my.id?my:null;if(tab()==='coProfile')load('coProfile');else show('coProfile');break;
 case 'create':d.create=!d.create;draw();if(node('co-gn'))node('co-gn').focus();break;case 'link':run('link',{group:groupId},function(r){d.link=r.link;d.linkDay=Math.floor(Date.now()/86400000);draw();A.toast(T('تم إنشاء رابط الدعوة','Invite link created'));});break;case 'copylink':try{navigator.clipboard.writeText(d.link);A.toast(T('تم النسخ','Copied'));}catch(e){}break;case 'saveDedication':run('editGroup',{group:groupId,dedication:val('co-ded'),dua:val('co-dua')});break;case 'board':show('coBoard');break;case 'tad':show('coTad');break;case 'tpost':run('tPost',{group:groupId,text:val('co-ttext'),ref:val('co-tref')},function(){load('coTad');});break;case 'make':Math.min(30,Math.max(2,parseInt(val('co-gm'),10)||5));run('create',{name:val('co-gn'),members:d.size,kind:d.kind||'friends',dedication:(d.kind==='dedication'?val('co-dedn'):undefined),dua:(d.kind==='dedication'?val('co-duan'):undefined)},function(r){d.create=false;openGroup(r.id,'coKhatma');});break;case 'kind':d.kind=v;draw();break;
 case 'copyuser':pmenu=false;try{navigator.clipboard.writeText(v);A.toast(T('تم نسخ اسم المستخدم','Username copied'));}catch(e){}umenu=null;draw();break;case 'closesheet':d.gp=false;d.inv=false;d.plusOpen=false;avOpen=false;umenu=null;mmenu=null;draw();break;
 case 'setFindable':case 'setNotify':{var st=d.settings;if(!st)return;var onOff=v==='1';run('saveSettings',{findable:key==='setFindable'?onOff:!!st.findable,notify:key==='setNotify'?onOff:!!st.notify},function(r){if(d.settings)d.settings={findable:key==='setFindable'?onOff:!!st.findable,notify:key==='setNotify'?onOff:!!st.notify,groups:st.groups};draw();});break;}
 case 'setGNotify':{var onOff2=z==='1';run('notifyGroup',{group:v,on:onOff2},function(){if(d.settings)d.settings.groups=(d.settings.groups||[]).map(function(x){return x.id===v?{id:x.id,name:x.name,on:onOff2}:x;});draw();});break;}case 'mod':openMod(v);break;case 'togghide':{pmenu=false;var cur=d.profile&&d.profile.photo_hidden;umenu=null;run(cur?'unhidePhoto':'hidePhoto',{person:v},function(){if(d.profile)d.profile.photo_hidden=!cur;draw();});break;}
 case 'addHide':{var hu=val('co-hide');if(!hu)return;run('hidePhoto',{person:hu},function(){A.toast(T('تمت الإضافة','Added'));});break;}case 'delHide':run('unhidePhoto',{person:v},function(){A.toast(T('تمت الإزالة','Removed'));});break;
 case 'pick':plus=false;picker=v||'ayah';draw();break;case 'closepick':picker='';emojiOpen=false;draw();break;case 'emojis':plus=false;emojiOpen=!emojiOpen;picker='';draw();break;case 'emoji':{var box=node('co-draft');var ch=EMOJIS[+v]||'';if(box){box.value=(box.value||'')+ch;draft=box.value;box.focus();try{box.setSelectionRange(box.value.length,box.value.length);}catch(e){}}break;}case 'psend':{var pi=pickItems[+v];if(!pi)return;run('send',{group:groupId,text:pi.t,nonce:crypto.randomUUID(),kind:pi.kind,src:pi.s},function(){picker='';load('coChat');});break;}case 'pin':togglePin(v);break;
  case 'rec':needPerm('mic',window.__rmNativeCall?recNative:recStart);break;
 case 'recStop':recStop(true);break;
 case 'recCancel':recStop(false);break;
 case 'sticker':{plus=false;picker='';draw();stickerPick=true;pickFile('co-mfile','image/*');break;}
 case 'camera':plus=false;draw();needPerm('camera',camOpen);break;
case 'media':{stickerPick=false;pickFile('co-mfile','image/*,video/*');break;}
 case 'hd':hdNext=!hdNext;draw();break;
 case 'pollAdd':{pollOpts=Math.min(12,pollOpts+1);draw();break;}
 case 'pollDel':{pollOpts=Math.max(2,pollOpts-1);draw();break;}
 case 'pollAnon':pollAnon=!pollAnon;draw();break;
 case 'pollMulti':pollMulti=!pollMulti;draw();break;
 case 'pollQuiz':pollQuiz=!pollQuiz;draw();break;
 case 'pollSend':{var pq=val('co-pq');var po=[];for(var pi=0;pi<pollOpts;pi++){var vv=val('co-po'+pi);if(vv)po.push(vv);}
  if(!pq||po.length<2){failure='bad_input';draw();return;}
  run('send',{group:groupId,text:pq,nonce:crypto.randomUUID(),kind:'poll',poll:{options:po,anonymous:pollAnon,multi:pollMulti,quiz:pollQuiz}},function(){picker='';pollOpts=2;pollAnon=pollMulti=pollQuiz=false;load('coChat');});break;}
 case 'pv':{run('pollVote',{group:groupId,poll:v,idx:+z},function(){load('coChat');});break;}
 case 'search':chatmenu=false;{sq.q='';sq.kind='';sq.days=0;sq.person='';d.search=null;show('coSearch');break;}case 'skind':sq.kind=v||'';draw();break;case 'sdays':sq.days=+v||0;draw();break;case 'sgo':{var q1=node('co-sq'),p1=node('co-sp');sq.q=q1?q1.value.trim():'';sq.person=p1?p1.value.trim().replace(/^@/,''):'';searchLoad();break;}case 'edit':{var hm=((d.history&&d.history.messages)||[]).find(function(x){return x.id===v;});editing=v;draft=hm&&hm.text?hm.text:'';replyTo=null;draw();var tb=node('co-draft');if(tb){tb.focus();try{tb.setSelectionRange(tb.value.length,tb.value.length);}catch(e){}}break;}case 'cancelEdit':editing=null;draft='';draw();break;case 'reply':startReply(v);break;case 'remoji':emoOpen=!emoOpen;draw();break;case 'emoins':{var tx=node('co-draft');if(tx&&tx.value.length<998){tx.value+=v;tx.dispatchEvent(new Event('input',{bubbles:true}));}break;}case 'cancelReply':emoOpen=false;replyTo=null;draw();break;case 'jump':{var jt=document.querySelector('.co-msg[data-id="'+v+'"]');if(jt){jt.scrollIntoView({block:'center',behavior:'smooth'});jt.classList.add('co-flash');setTimeout(function(){jt.classList.remove('co-flash');},1400);}break;}
 case 'wird':show('coWird');break;case 'tasbih':show('coTasbih');break;case 'wlog':run('wirdLog',{group:groupId,pages:(+v||1)},function(){draw();});try{if(window.RMLB)RMLB.act('quran_page',(+v||1));}catch(e){}break;case 'wsave':run('wirdSet',{group:groupId,target:(parseInt(val('co-wtarget'),10)||4),remind:val('co-wremind'),offset:-new Date().getTimezoneOffset()},function(r){wirdRemind(r&&r.wird);A.toast(T('تم الحفظ','Saved'));});break;case 'tadd':if(working)return;working=true;var tep=epoch;req('tasbihAdd',{group:groupId,count:1}).then(function(r){working=false;if(tep!==epoch)return;if(r.tasbih){var cur=d.tasbih||{members:[]};d.tasbih={day:r.tasbih.day,total:r.tasbih.total,mine:r.tasbih.mine,members:(cur.members||[]).map(function(x){return x.id===(my&&my.id)?{id:x.id,name:x.name,photo:x.photo,count:r.tasbih.mine}:x;})};}draw();},function(e){working=false;if(tep===epoch){failure=e;draw();}});break;case 'chatBack':if(backStep()){if(pages.indexOf(tab())>=0)load(tab());}else if(groupId){show(tab()==='coChat'?'coKhatma':'coGroup');if(tab()==='coKhatma')load('coKhatma');}else show('coHub');break;case 'group':openGroup(v,'coGroup');break;case 'openchat':openGroup(v,'coChat');break;case 'khatma':show('coKhatma');break;case 'ktab':gtab=v;draw();break;case 'chat':show('coChat');break;
 case 'join':run('join',{group:v},function(){openGroup(v,'coGroup');});break;case 'decline':run('decline',{group:v});break;
   case 'saveProfile':{saveForm();var bad=!/^[A-Za-z0-9_.]{5,24}$/.test(d.formUser)?'bad_username':unState.taken?'username_taken':'';if(bad){A.toast(error(bad));break;}
   var nm=d.formName||window.__rmAuthUserName(),bnr=editBanner,pic=editPhoto;
   var curPh=editPhoto||(my&&my.photo)||'',pargs={name:nm,username:d.formUser,level:typeof window.__rmCommunityLevel==='function'?window.__rmCommunityLevel():''};
   pargs.bio=d.formBio==null?((my&&my.bio)||''):d.formBio;if(/^data:image\//.test(curPh))pargs.photo=curPh;else if(!curPh)pargs.photo=letterAvatar(nm);
   var done=function(r){editPhoto=editBanner='';d.formName=d.formUser=null;d.saved=true;draw();
     if(pic)req('addPhoto',{photo:pic}).then(loadPhotos,function(){});
     if(bnr)run('saveBanner',{banner:bnr},function(r2){if(r2&&r2.me)my=r2.me;draw();});
     /* تأكيد الحفظ: نقرأ الملف الشخصي من السيرفر تاني، ونعرض اللي محفوظ فعلًا مش اللي كتبناه بس */
     req('me',{}).then(function(rr){if(rr&&rr.me){my=rr.me;d.profile=my;meLoaded=true;}A.toast(T('تم الحفظ','Saved'));if(tab()==='coProfile')draw();},function(){A.toast(T('تم الحفظ','Saved'));draw();});};
   var send=function(extra){if(extra)pargs.photoFull=extra;run('saveProfile',pargs,done);};
   if(AVSRC&&pic){var f=AVSRC;AVSRC=null;var fr=new FileReader();
    fr.onload=function(){req('photoPut',{mime:f.type||'image/jpeg',data:bare(fr.result)}).then(function(r){send(r&&r.path);},function(){send();});};
    fr.onerror=function(){send();};fr.readAsDataURL(f);}
   else send();
   break;}
  case 'plusprofile':saveForm();d.plusOpen=true;draw();break;
  case 'plusphoto':d.plusOpen=false;d.saved=false;saveForm();avOpen=true;draw();break;
  case 'pickAvatar':d.saved=false;saveForm();avOpen=true;draw();break;
  case 'fromGallery':case 'fromCamera':{avOpen=false;draw();pickFile('co-avatar','image/*',key==='fromCamera'?'user':'');break;}
  case 'mainphoto':avOpen=false;draw();toTop(+v);break;
case 'pickBanner':{pickFile('co-bfile');break;}
 case 'delBanner':if(ask(T('تحذف البانر؟','Remove the banner?')))run('saveBanner',{banner:''},function(r){if(r&&r.me)my=r.me;draw();});break;
 case 'cropdone':cropExport();break;case 'cropcancel':cropClose();break;
 case 'viewmsg':{var mv=((d.history&&d.history.messages)||[]).find(function(x){return x.id===v;});if(mv&&mv.media&&mv.media.url)openPhoto(mv.media.url);break;}
 case 'viewch':{var cp2=((ch&&ch.posts)||[]).find(function(x){return String(x.id)===String(v);});if(cp2&&cp2.photo)openPhoto(cp2.photo);break;}
 case 'view':{avOpen=false;var pit=((d.photos&&d.photos.items)||[]).find(function(x){return x.id===v;});if(pit){vphoto=pit.photo;vkind='photo';vpid=pit.id;secure(true);draw();}break;}
 case 'viewbanner':if(my&&my.banner){vphoto=my.banner;vkind='banner';vpid='';secure(true);draw();}break;
 case 'viewdel':if(vkind==='banner'){if(ask(T('هل تحذف البانر؟','Delete the banner?')))run('saveBanner',{banner:''},function(r){if(r&&r.me)my=r.me;vphoto=null;secure(false);draw();});}else{var did=vpid;if(ask(T('هل تحذف هذه الصورة؟','Delete this photo?'))){vphoto=null;secure(false);run('delPhoto',{id:did},function(){loadPhotos();draw();});}}break;
 case 'closeview':vphoto=null;vpid='';secure(false);draw();break;
 case 'chatmenu':openFloat('chat');break;
 case 'msgmenu':openFloat('msg',v);break;
 case 'stickers':plus=false;closeFloat();stkOpen();break;
 case 'stkclose':stkClose();break;
 case 'stkpack':stk.pack=v;stk.ask='';draw();break;
 case 'stksend':if(stk.supp){stk.supp=false;break;}stkSend(v);break;
 case 'savesticker':closeFloat();msel='';stkSaveMsg(v);break;
 case 'stkadd':stkPick=true;pickFile('co-mfile','image/*');break;
 case 'stknew':stk.ask='newpack';draw();break;
 case 'stknewok':stkNewPack();break;
 case 'stkdelpack':stkDelPack();break;
 case 'stkshare':stkShare();break;
 case 'stkimport':stk.ask='import';draw();break;
 case 'stkimpok':{var el=node('co-stkimp');stkImport(el?el.value:'');break;}
 case 'stkcopy':{var u2=node('co-stkurl');if(u2){try{navigator.clipboard.writeText(u2.value);A.toast(T('تم نسخ الرابط','Link copied'));}catch(e){}}break;}

 case 'floatclose':closeFloat();break;
 case 'copymsg':{var cm=msgOf(v);if(cm&&cm.text)copyText(cm.text);break;}
 case 'ginfo':renaming=false;show('coInfo');break;
 case 'infoBack':if(history.length>1)history.back();else show('coChat');break;
 case 'gmanage':show('coGroup');break;
 case 'invopen':chatmenu=false;d.inv=true;d.query='';d.searched=false;searchResult=null;draw();break;
 case 'renameon':renaming=true;draw();{var rn=node('co-rename');if(rn){rn.focus();rn.select();}}break;
 case 'renameoff':renaming=false;draw();break;
 case 'chatmenuclose':closeFloat();break;
 case 'chatphoto':pickFile('co-gphoto');break;
 case 'chatbg':chatmenu=false;cbgSheet=true;draw();break;
 case 'cbgclose':cbgSheet=false;draw();break;
 case 'cbgauto':case 'cbgdark':case 'cbglight':case 'cbgmidnight':case 'cbgcharcoal':setChatBg(act.slice(3));break;
 case 'chatwall':pickFile('co-wall');break;
 case 'chatwallclear':chatmenu=false;run('editGroup',{group:groupId,wall:''},function(){draw();});break;
 case 'storymine':storyOpenMine();break;
 case 'storybyid':storyOpenId(v);break;
 case 'pstory':profileStory();break;
 case 'storyarchive':personId=personId||(my&&my.id);show('coStoryArchive');break;
 case 'storyback':show('coProfile');break;
 case 'storymenu':story.menuId=v;draw();break;
 case 'storymenuclose':story.menuId='';draw();break;
 case 'storypin':run('storyPin',{story:v,pin:z==='1'},function(){loadProfileStories(personId||(my&&my.id),true);story.menuId='';});break;
 case 'storyarch':run('storyArchive',{story:v,archived:z==='1'},function(){loadProfileStories(personId||(my&&my.id),true);story.menuId='';});break;
 case 'storydelid':if(ask(T('هل تحذف هذه القصة؟','Delete this story?')))run('storyDelete',{story:v},function(){loadProfileStories(personId||(my&&my.id),true);story.menuId='';});break;
 case 'storyopen':storyOpen(+v||0);break;
 case 'storyclose':storyClose();break;
 case 'storynext':storyNext();break;
 case 'storyprev':storyPrev();break;
 case 'storyviews':story.views=!story.views;draw();storyTimer();break;
 case 'storydel':if(ask(T('هل تحذف هذه القصة؟','Delete this story?'))){var mid=story.cur?story.cur.id:'';clearTimeout(story.timer);run('storyDelete',{story:mid},function(){if(d.stories){var left=mineList().filter(function(x){return x!==mid;});d.stories.mineIds=left;if(!left.length)d.stories.mine=null;}buildRing();loadStories();storyClose();});}break;
 case 'storyadd':d.plusOpen=false;clearTimeout(story.timer);secure(false);if(tab()==='coStory'){var bk=story.back;storyPostOpen();story.back=bk;}else storyPostOpen();break;
 case 'storylike':{var cu=story.cur;if(!cu||cu.mine)break;var want=!cu.liked;cu.liked=want;if(want)heartBurst(document.querySelector('.co-stcaprow .co-heart'));draw();storyTimer();req('storyLike',{story:cu.id,like:want}).then(function(){},function(e){cu.liked=!want;A.toast(error(e));draw();});break;}
 case 'sprivacy':story.sp.privacy=v==='circle'?'circle':'all';draw();break;
 case 'sopt':if(v==='shot')story.sp.noForward=!story.sp.noForward;else story.sp.pin=!story.sp.pin;draw();break;
 case 'myarch':personId=my&&my.id;show('coStoryArchive');break;
 case 'setSeen':{var q=d.settings;if(!q)return;run('saveSettings',{findable:!!q.findable,notify:!!q.notify,lastSeen:v==='1'},function(){q.lastSeen=v==='1';draw();});break;}
 case 'unblock':run('block',{person:v,blocked:false},function(){d.blockedList=(d.blockedList||[]).filter(function(x){return x.id!==v;});draw();});break;
 case 'shours':story.sp.hours=+v;draw();break;
 case 'plus':openFloat('plus');break;
 case 'mclose':mediaClose();draw();break;
 case 'mhd':mprev.hd=!mprev.hd;draw();break;
 case 'mcrop':{if(!mprev||mprev.video)break;var im0=new Image();im0.onload=function(){if(!mprev)return;var r0=im0.naturalWidth/im0.naturalHeight;crop={src:mprev.url,target:'chat',ratio:r0,orig:r0,x:0.5,y:0.5,z:1};draw();};im0.src=mprev.url;break;}
 case 'cratio':{if(crop){var rr=v.split('/');crop.ratio=v==='o'?crop.orig:rr[0]/rr[1];crop.x=crop.y=0.5;draw();}break;}
 case 'msend':{var mm=mprev;if(!mm||working)break;draft=mm.cap;mediaClose();draw();if(mm.video)sendVideo(mm.file);else sendPhoto(mm.file,mm.hd);break;}
 case 'sset':sset=!sset;draw();break;
 case 'saa':{var ta=node('co-spcap');if(ta)ta.focus();break;}
 case 'sclose':sset=false;story.spost='';show('coHub');break;
 case 'sec':d.sec=d.sec===v?'':v;draw();break;
 case 'spick':{pickFile('co-spfile');break;}
 case 'sppost':storyPostSend();break;
 case 'upretry':case 'upcancel':{var u=ups.filter(function(x){return x.id===v;})[0];if(u){if(key==='upretry')upRun(u);else upDrop(u);draw();}break;}
 case 'dl':{try{localStorage.setItem('co_got',JSON.stringify(lsList('co_got').concat(v).slice(-500)));}catch(e){}draw();break;}
 case 'nodl':{var off=lsList('co_nodl_'+groupId),at=off.indexOf(v);if(at<0)off.push(v);else off.splice(at,1);try{localStorage.setItem('co_nodl_'+groupId,JSON.stringify(off));}catch(e){}draw();break;}
 case 'smode':case 'sfx':case 'sbg':{var el=node('co-spcap');if(el)story.sp.caption=el.value;if(key==='smode')story.text=v==='1';else if(key==='sfx')story.fx=+v;else story.bg=+v;draw();break;}
 case 'spdel':{var dm=storyMine();if(!dm)break;if(ask(T('هل تحذف قصتك اليوم؟','Delete today’s story?')))run('storyDelete',{story:dm.id},function(){if(d.stories)d.stories.mine=null;buildRing();storyClose();});break;}
 case 'pmenu':pmenu=!pmenu;draw();break;
 case 'delphoto':if(ask(T('هل تحذف هذه الصورة؟','Delete this photo?')))run('delPhoto',{id:v},function(){loadPhotos();});break;
 case 'mvphoto':run('movePhoto',{id:v,dir:+z},function(){loadPhotos();});break;case 'pickGroup':pickFile('co-gphoto');break;case 'gpsheet':d.gp=true;draw();break;case 'gpgal':case 'gpcam':d.gp=false;draw();pickFile('co-gphoto','image/*',key==='gpcam'?'environment':'');break;case 'pickWall':pickFile('co-wall');break;
 case 'groupEdit':case 'member':menu=menu===a?'':a;draw();break;case 'saveGroupName':{var nm=val('co-rename').trim();if(!nm)break;run('editGroup',{group:groupId,name:nm},function(){renaming=false;A.toast(T('تم حفظ الاسم','Name saved'));load(tab());});}break;case 'clearWall':run('editGroup',{group:groupId,wall:''});break;
 case 'usersearch':d.query=val('co-search');run('search',{username:d.query},function(r){searchResult=r.person;d.searched=true;draw();});break;
 case 'sug':searchResult=sugs[+v]||null;if(searchResult){d.query=searchResult.username;d.searched=true;}draw();break;case 'invitenh':case 'invite':run('invite',{group:groupId,person:v,history:key!=='invitenh'},function(){searchResult=null;d.query='';d.searched=false;A.toast(T('تم إرسال الدعوة','Invitation sent'));draw();});break;
 case 'role':run('role',{group:groupId,person:v,role:z});break;case 'mute':mmenu=null;run('mute',{group:groupId,person:v,minutes:+z},function(){mmenu=null;load(tab());});break;case 'unmute':mmenu=null;run('unmute',{group:groupId,person:v},function(){mmenu=null;load(tab());});break;case 'ban':if(ask(T('هل تحظر هذا العضو من المجموعة؟','Ban this member from the group?')))run('ban',{group:groupId,person:v});break;
 case 'block':pmenu=false;if(d.profile.blocked||ask(T('هل تحظر هذا الحساب؟ لن تظهر لك رسائله.','Block this account? You will not see their messages.')))run('block',{person:v,blocked:!d.profile.blocked});break;
 case 'part':{if(z==='help'&&!ask(T('هل تطلب من أحد المشاركين قراءة هذا الجزء؟','Ask another member to read this part?')))break;run('part',{group:groupId,part:+v,state:z},function(){A.toast(z==='done'?T('تقبّل الله، تم تسجيل الجزء','Part completed'):z==='help'?T('تم طلب المساعدة','Help requested'):T('تم الحفظ','Saved'));load(tab());});break;}
 case 'leave':if(ask(T('هل تريد مغادرة المجموعة؟','Leave this group?')))run('leave',{group:groupId},function(){stopSocket();groupId='';d.group=d.progress=d.history=null;A.toast(T('غادرت المجموعة','You left the group'));show('coHub');});break;
 case 'readjuz':A.openJuz(+v);break;
 case 'rx':rx=rx===v?'':v;draw();if(rx&&node('co-chatlog')){var p=node('co-chatlog').querySelector('.ai-pk');if(p)p.scrollIntoView({block:'nearest'});}break;case 'react':var m=d.history&&d.history.messages.find(function(x){return x.id===v;}),already=m&&m.reactions&&m.reactions.some(function(r){return r.emoji===z&&r.mine;});rx='';run('react',{group:groupId,message:v,emoji:z,set:!already});break;
 case 'older':if(d.history&&d.history.before)run('history',{group:groupId,before:d.history.before},function(r){var old=d.preOlder||{};d.history.messages=r.history.messages.concat(old.messages||[]);d.history.authors=Object.assign({},old.authors||{},r.history.authors||{});d.preOlder=null;draw();});break;
 case 'report':if(ask(T('هل تبلّغ الإدارة عن هذه الرسالة؟','Report this message to the safety team?')))run('report',{group:groupId,message:v},function(){A.toast(T('تم تسجيل البلاغ','Report submitted'));load('coChat');});break;
 case 'vfy':{var pid=v,on=z==='1';run('verify',{person:pid,on:on},function(){var mm=personOf(pid);if(mm)mm.verified=on?1:0;load('coChat');});break;}
 case 'readers':{var rid=v;var rg=groupId,rep0=epoch;rreaders=[];rdBusy=true;msel=rid;draw();req('readers',{group:rg,message:rid}).then(function(r){if(rep0!==epoch)return;rdBusy=false;rreaders=r.readers||[];msel=rid;draw();},function(e){if(rep0!==epoch)return;rdBusy=false;rreaders=null;msel='';draw();A.toast(error(e));});break;}
 case 'readersclose':closeFloat();draw();break;
 case 'delete':delSheet(v);break;
 case 'saudgo':{var qe=node('co-saudq');SAUD.open=1;saudSearch(qe?qe.value:'',true);break;}
 case 'saudio':{SAUD.open=SAUD.open?0:1;draw();if(SAUD.open){saudSearch(SAUD.q||'');var q=node('co-saudq');if(q)setTimeout(function(){try{q.focus();}catch(e){}},80);}break;}
 case 'sauduse':{var si=(SAUD.res||[]).filter(function(x){return x.id===v;})[0];if(si)saudPick(si);break;}
 case 'saudplay':{saudPlay(v,0);break;}
 case 'saudv':{saudPlay(v,0);break;}
 case 'saudclear':{story.audio=null;saudStop();draw();break;}
 case 'pfbig':{PFV=(d.profile&&d.profile.photoFull)||'';draw();break;}
 case 'pfvclose':{PFV='';draw();break;}
 case 'pcolor':{pcolOpen=true;draw();break;}case 'fxview':giftView(v);break;case 'fxopen':{fxOpen=!fxOpen;fxPick={p:(fxParts(my)||'none'),g:fxGifts(my).slice()};draw();queueMicrotask(fxBoot);break;}case 'fxp':{fxPick.p=v||'none';draw();queueMicrotask(fxBoot);break;}case 'fxadd':{if(!v||!GIFTS[v])break;var sl=(fxPick.g||[]).slice();if(sl.indexOf(v)<0&&sl.length<5){sl.push(v);}fxPick.g=sl;draw();break;}case 'fxdel':{var i1=+v;var s1=(fxPick.g||[]).slice();s1.splice(i1,1);fxPick.g=s1;draw();break;}case 'fxup':{var i2=+v,s2=(fxPick.g||[]).slice();if(i2>0){var t2=s2[i2-1];s2[i2-1]=s2[i2];s2[i2]=t2;fxPick.g=s2;draw();}break;}case 'fxdwn':{var i3=+v,s3=(fxPick.g||[]).slice();if(i3<s3.length-1){var t3=s3[i3+1];s3[i3+1]=s3[i3];s3[i3]=t3;fxPick.g=s3;draw();}break;}case 'fxsave':fxSave();break;case 'fxclear':{run('setProfileFx',{fx:null},function(){if(my)my.fx=null;d.profile=my;A.toast(T('تم المسح','Removed'));draw();});break;}case 'setcol':{var _c=v||'';pcolOpen=false;draw();run('setProfileColor',{color:_c},function(r){if(d.profile)d.profile.color=(r&&r.color)||null;if(my)my.color=(r&&r.color)||null;draw();});break;}case 'callmenu':{calling=true;chatmenu=false;msel='';draw();break;}case 'callto':{calling=false;var _cp=personOf(v);draw();if(_cp)callStart(_cp);break;}case 'callaccept':callAccept();break;case 'callend':callEnd(true);break;case 'callmute':callMute();break;case 'callspeaker':callSpeaker();break;case 'fwd':{fwdMsg=msgOf(v)||null;msel='';draw();if(!((d.groups&&d.groups.length)||(cache.groups&&cache.groups.length))){req('home',{}).then(function(r){if(r&&r.groups){d.groups=r.groups;cache.groups=r.groups;cacheSave();}draw();},function(){});}break;}case 'fwdsend':{var _fm=fwdMsg,_tg=v;fwdMsg=null;if(_fm&&_fm.text){run('send',{group:_tg,text:_fm.text,nonce:crypto.randomUUID()},function(){A.toast(T('تم التحويل','Forwarded'));draw();});}else draw();break;}
 case 'delx':delClose();break;case 'delme':delClose();delMe(v);break;case 'delall':delClose();delAll(v);break;case 'vd':{var vm=msgOf(v);if(vm&&vm.media)vdOpen(vm.media.url);break;}case 'vdx':vdClose();break;
 case 'erase':if(ask(T('هل تحذف ملف المحادثة ورسائلك والمجموعات التي تملكها؟ لن يُحذف حسابك الأساسي ولا بياناتك الأخرى.','Delete your chat profile, messages, and groups you own? This does not delete your main account or other app data.')))run('eraseProfile',{},function(){cacheDrop();d={};my=null;show('coHub');});break;
 case 'admin':ADM.users=null;ADM.err=0;show('coAdmin');admLoad('');break;case 'adminretry':admLoad(ADM.q);break;case 'ach':show('coAch');break;case 'khatmaFrom':openGroup(v,'coKhatma');break;case 'addWord':run('word',{word:val('co-word'),remove:false});break;case 'removeWord':run('word',{word:a.slice(11),remove:true});break;case 'resolve':run('resolve',{report:v,remove:false});break;case 'storyRemove':if(ask(T('هل تشيل هذه القصة؟','Remove this story?')))run('storyRemove',{story:v},function(){A.toast(T('تمت إزالة القصة','Story removed'));load('coAdmin');});break;case 'modDelete':if(ask(T('هل تحذف الرسالة للجميع؟','Delete this message for everyone?')))run('resolve',{report:v,remove:true});break;
 }}
document.addEventListener('click',function(e){var b=e.target.closest&&e.target.closest('[data-co]');if(!b)return;if(b.dataset.co==='closesheet'&&e.target!==b)return;e.preventDefault();var a=b.dataset.co;if(b.closest('.co-float'))closeFloat();if(a==='older')d.preOlder=d.history;handle(a);});
var chatStick=true;
function chatAnchor(box){var top=box.getBoundingClientRect().top,list=box.querySelectorAll('[data-mid]');for(var i=0;i<list.length;i++){var r=list[i].getBoundingClientRect();if(r.bottom>top)return {id:list[i].getAttribute('data-mid'),off:r.top-top};}return null;}
function keepOlder(old,neu){var a=old&&old.messages,b=neu&&neu.messages;if(!a||!b||!b.length||(old.group&&neu.group&&old.group.id!==neu.group.id))return neu;var older=a.filter(function(m){return m.seq&&m.seq<b[0].seq;});if(!older.length)return neu;return Object.assign({},neu,{messages:older.concat(b),authors:Object.assign({},old.authors||{},neu.authors||{}),before:old.before});}
function chatBottom(){var c=node('co-chatlog');if(c&&chatStick)c.scrollTop=c.scrollHeight;}
document.addEventListener('scroll',function(e){var c=e.target;if(c&&c.id==='co-chatlog')chatStick=c.scrollHeight-c.scrollTop-c.clientHeight<=55;},true);
/* الصور تكبّر المحادثة بعد تحميلها: نبقى في الأسفل */
document.addEventListener('load',function(e){if(e.target.closest&&e.target.closest('#co-chatlog'))chatBottom();},true);
window.addEventListener('resize',chatBottom);
var sugs=[],sugT=0;
function suggest(v){clearTimeout(sugT);var q=v.trim().replace(/^@/,''),box=node('co-sug');if(box)box.innerHTML='';if(q.length<2)return;
 sugT=setTimeout(function(){req('suggest',{username:q}).then(function(r){var el=node('co-search'),box=node('co-sug');if(!box||!el||el.value!==v)return;sugs=r.people||[];
  box.innerHTML=sugs.map(function(p,i){return '<div data-co="sug:'+i+'" role="button" style="cursor:pointer">'+person(p)+'</div>';}).join('');},function(){});},350);}
document.addEventListener('input',function(e){if(e.target.id==='co-search'){d.query=e.target.value;suggest(e.target.value);return;}});
document.addEventListener('input',function(e){if(e.target.id==='co-stcap'){var n=Array.from(e.target.value||'').length,c=document.getElementById('co-stcount');if(c){c.innerHTML='<bdi dir="ltr">'+n+' / 140</bdi>';c.classList.toggle('full',n>=140);}if(chStoryDraft)chStoryDraft.caption=e.target.value;return;}if(e.target.id==='co-bio'){d.formBio=e.target.value;d.focusId='co-bio';bioPaint(e.target.value);return;}if(e.target.id==='co-un'){unInput(e.target.value);return;}if(e.target.id!=='co-draft')return;draft=e.target.value;try{if(groupId){if(draft)localStorage.setItem('co_draft_'+groupId,draft);else localStorage.removeItem('co_draft_'+groupId);}}catch(x){}var cf=node('co-compose');if(cf)cf.classList.toggle('typing',!!draft.trim());sendTyping();});
document.addEventListener('input',function(e){if(e.target.id==='co-mcap'&&mprev)mprev.cap=e.target.value;if(e.target.id==='co-spcap'&&story.sp)story.sp.caption=e.target.value;});
 document.addEventListener('submit',function(e){if(e.target.id!=='co-compose')return;e.preventDefault();var text=draft.trim();if(!text||(editing&&working))return;var cl=node('co-chatlog');if(cl&&!editing){chatStick=true;cl.scrollTop=cl.scrollHeight;}if(editing){var eid=editing;run('edit',{group:groupId,message:eid,text:text},function(){editing=null;draft='';load('coChat');});return;}var box=node('co-draft'),rp=replyTo;if(box)box.value='';draft='';try{if(groupId)localStorage.removeItem('co_draft_'+groupId);}catch(x){}replyTo=null;node('co-compose').classList.remove('typing');textStart(text,rp);});
function jpeg(f,max){return new Promise(function(ok,no){if(!f||f.size>12*1024*1024||!/^image\//.test(f.type)){no();return;}
 var i=new Image(),url=URL.createObjectURL(f);i.onload=function(){URL.revokeObjectURL(url);if(!i.naturalWidth||!i.naturalHeight||i.naturalWidth*i.naturalHeight>50000000){no();return;}
 var cv=document.createElement('canvas'),limit=max,cap=max>=1440?380000:max===720?160000:30000;try{for(var j=0;j<5;j++){var ratio=Math.min(1,limit/Math.max(i.naturalWidth,i.naturalHeight));cv.width=Math.max(1,Math.round(ratio*i.naturalWidth));cv.height=Math.max(1,Math.round(ratio*i.naturalHeight));var c=cv.getContext('2d');c.fillStyle='#f3f3ef';c.fillRect(0,0,cv.width,cv.height);c.drawImage(i,0,0,cv.width,cv.height);for(var q=.9;q>=.55;q-=.05){var out=cv.toDataURL('image/jpeg',q);if(out.length<=cap){ok(out);return;}}limit=Math.floor(limit*.8);}no();}catch(e){no();}};i.onerror=function(){URL.revokeObjectURL(url);no();};i.src=url;
 });}
document.addEventListener('change',function(e){picked(e.target);});
var AVSRC=null,PFV=''; /* الصورة الكاملة للبروفايل */ /* original avatar file: it goes to storage whole while the small crop stays in the database */
function picked(target){var e={target:target};
 if(e.target.id==='rm-ext'){var xf=e.target.files&&e.target.files[0];if(!xf)return;e.target.value='';var xr=new FileReader();xr.onload=function(){cropExt(String(xr.result));};xr.readAsDataURL(xf);return;}
  if(e.target.id==='co-chfile'){chPicked(e.target.files&&e.target.files[0]);return;}
 if(e.target.id==='co-mfile'){var cmf=e.target.files&&e.target.files[0];if(!cmf)return;var chd=hdNext;e.target.value='';if(stkPick){stkPick=false;stkUpload(cmf);return;}if(stickerPick){stickerPick=false;sendSticker(cmf);return;}mediaClose();mprev={file:cmf,url:URL.createObjectURL(cmf),video:/^video\//.test(cmf.type),hd:false,cap:draft};plus=false;draw();return;}
 if(e.target.id==='co-spfile'){var sf=e.target.files&&e.target.files[0];if(!sf)return;e.target.value='';
  var stillStory=function(){return tab()==='coStoryPost';};
  if(sf.__hd){ /* HD: the original goes to storage as it is, the story keeps its address */
   var hr=new FileReader();
   hr.onload=function(){req('photoPut',{mime:sf.type||'image/jpeg',data:bare(hr.result)}).then(function(r){if(!stillStory())return;story.spost=r.url||'';story.spostPath=r.path||'';draw();},function(){if(stillStory()){failure='bad_image';A.toast(error('bad_image'));draw();}});};
   hr.onerror=function(){if(stillStory()){failure='bad_image';A.toast(error('bad_image'));draw();}};
   hr.readAsDataURL(sf);return;}
  jpeg(sf,1440).then(function(p){if(!stillStory())return;story.spost=p;story.spostPath='';failure='';draw();},function(){if(stillStory()){failure='bad_image';A.toast(error('bad_image'));draw();}});return;}
 if(e.target.getAttribute&&e.target.getAttribute('data-copick')){var parts=e.target.getAttribute('data-copick').split(':'),bag=parts[0]==='include'?story.sp.include:story.sp.exclude;if(e.target.checked)bag[parts[1]]=1;else delete bag[parts[1]];return;}
 if(e.target.id==='co-bfile'){var f=e.target.files&&e.target.files[0];if(!f)return;if(f.size>25*1024*1024||!/^image\//.test(f.type)){A.toast(error('bad_image'));return;}var fr=new FileReader();fr.onload=function(){cropOpen(String(fr.result),'banner');};fr.readAsDataURL(f);e.target.value='';return;}
 var id=e.target.id;if(id==='co-avatar'){var af=e.target.files&&e.target.files[0];if(!af)return;AVSRC=af;e.target.value='';if(af.size>25*1024*1024){A.toast(error('bad_image'));return;}saveForm();var ar=new FileReader();ar.onload=function(){cropOpen(String(ar.result),'avatar');};ar.readAsDataURL(af);return;}
 if(id==='co-gphoto'||id==='co-wall'){var gf=e.target.files&&e.target.files[0];if(!gf)return;e.target.value='';if(gf.size>25*1024*1024||!/^image\//.test(gf.type)){A.toast(error('bad_image'));return;}var gr=new FileReader();gr.onload=function(){cropOpen(String(gr.result),id==='co-wall'?'wall':'group');};gr.readAsDataURL(gf);}
}
var gQueue=0,gTimer=null;
function flushTasbih(){
 if(!gQueue||working)return;
 var n=gQueue;gQueue=0;
 try{if(window.RMLB)RMLB.act('tasbih',1);}catch(e){}
 req('tasbihAdd',{group:groupId,count:n}).then(function(r){
  if(r&&r.tasbih){var a=node('co-gtotal'),b=node('co-gmine');if(a)a.textContent=c(r.tasbih.total);if(b)b.textContent=c(r.tasbih.mine);if(d.tasbih){d.tasbih.total=r.tasbih.total;d.tasbih.mine=r.tasbih.mine;}}
 },function(){gQueue+=n;});
}
window.__rmGroupTasbih=function(){
 if(tab()!=='coTasbih'||!groupId)return;
 gQueue++;if(d.tasbih)d.tasbih.mine=(d.tasbih.mine||0)+1;
 var b=node('co-gmine');if(b)b.textContent=c(d.tasbih?d.tasbih.mine:1);
 if(gTimer)clearTimeout(gTimer);gTimer=setTimeout(function(){gTimer=null;flushTasbih();},700);
};
var TAFSIR_C={};
function loadTafsir(q){
 var box=node('co-fadl-tafsir');if(!box||!A.communityKit.tafsir)return;
 var key=q[0]+':'+q[1];
 if(TAFSIR_C[key]){box.innerHTML='<p dir="auto" class="co-fadl">'+E(TAFSIR_C[key])+'</p><p class="co-meta">'+T('التفسير الميسر','Al-Muyassar tafsir')+'</p>';return;}
 var done=false,timer=setTimeout(function(){if(done)return;done=true;var el=node('co-fadl-tafsir');if(el)el.innerHTML='<p class="co-meta">'+T('تعذّر جلب التفسير الآن؛ هذه الآية وسبب النزول.','Could not load the tafsir now; here is the verse and its occasion.')+'</p>';},6000);
 A.communityKit.tafsir(q[0],q[1],function(txt){
  if(done)return;done=true;clearTimeout(timer);
  var el=node('co-fadl-tafsir');if(!el)return;
  if(txt){TAFSIR_C[key]=txt;el.innerHTML='<p dir="auto" class="co-fadl">'+E(txt)+'</p><p class="co-meta">'+T('التفسير الميسر','Al-Muyassar tafsir')+'</p>';}
  else el.innerHTML='<p class="co-meta">'+T('تعذّر جلب التفسير الآن؛ هذه الآية وسبب النزول.','Could not load the tafsir now; here is the verse and its occasion.')+'</p>';
 });
}
var TAFSIR_Q=[[2,255],[94,5],[65,3],[3,139],[39,53],[13,28],[2,286],[29,69],[8,46],[40,60],[7,199],[17,23],[31,17],[2,152],[3,159],[24,35],[55,13],[67,2],[76,9],[90,4],[93,5],[103,3],[112,1],[1,5],[18,10],[20,114],[28,24],[41,34],[49,13],[57,4]];
function photoData(f,hd){
 return new Promise(function(ok,no){
  if(!f||!/^image\//.test(f.type)||f.size>20*1024*1024){no();return;}
  if(f.__hd){var hr=new FileReader();hr.onload=function(){ok({data:bare(hr.result),w:0,h:0,hd:1,mime:f.type||'image/jpeg'});};hr.onerror=no;hr.readAsDataURL(f);return;}
  var i=new Image(),url=URL.createObjectURL(f);
  i.onload=function(){URL.revokeObjectURL(url);
   try{
    var max=hd?2400:1600,ratio=Math.min(1,max/Math.max(i.naturalWidth,i.naturalHeight));
    var cv=document.createElement('canvas');cv.width=Math.max(1,Math.round(ratio*i.naturalWidth));cv.height=Math.max(1,Math.round(ratio*i.naturalHeight));
    var c=cv.getContext('2d');c.fillStyle='#fff';c.fillRect(0,0,cv.width,cv.height);c.drawImage(i,0,0,cv.width,cv.height);
    ok({data:cv.toDataURL('image/jpeg',hd?.9:.72),w:cv.width,h:cv.height,hd:hd?1:0});
   }catch(e){no();}
  };
  i.onerror=function(){URL.revokeObjectURL(url);no();};
  i.src=url;
 });
}
function dur(ms){var s=Math.max(0,Math.round((Number(ms)||0)/1000));var m=Math.floor(s/60);s=s%60;return m+':'+(s<10?'0':'')+s;}
function videoData(f){
 return new Promise(function(ok,no){
  if(!f||!/^video\//.test(f.type)){no();return;}if(f.size>12*1024*1024){no('too_large');return;}
  var v=document.createElement('video');v.preload='metadata';var url=URL.createObjectURL(f);
  v.onloadedmetadata=function(){
   var ms=isFinite(v.duration)?Math.round(v.duration*1000):(f.ms||0),w=v.videoWidth,h=v.videoHeight;
   var fr=new FileReader();
   fr.onload=function(){URL.revokeObjectURL(url);ok({data:String(fr.result),ms:ms,w:w,h:h,bytes:f.size});};
   fr.onerror=function(){URL.revokeObjectURL(url);no();};
   fr.readAsDataURL(f);
  };
  v.onerror=function(){var fr=new FileReader();fr.onload=function(){URL.revokeObjectURL(url);ok({data:String(fr.result),ms:0,w:0,h:0,bytes:f.size});};fr.onerror=function(){URL.revokeObjectURL(url);no();};fr.readAsDataURL(f);};
  v.src=url;
 });
}
/* بلا مقدمة data: لأن الفواصل داخل اسم الترميز تفسد قراءة الخادم */
function bare(u){return String(u).replace(/^data:.*?;base64,/,'');}
function sendVoice(blob,ms,gid){var mime=blob.type||'audio/webm';
 upStart('voice',blob,'',function(){return new Promise(function(ok,no){var fr=new FileReader();fr.onload=function(){ok({mime:mime,data:bare(fr.result),meta:{ms:ms}});};fr.onerror=no;fr.readAsDataURL(blob);});},gid);
}
function recNative(){var g=groupId;
 vp.pause();var cs=getComputedStyle(node('co-root')||document.body),col=function(n){return cs.getPropertyValue(n).trim();};
 window.__rmNativeCall('voiceRec',{en:T('ar','en')==='en',sf:col('--sf'),tx:col('--tx'),gr:col('--gr')}).then(function(r){
  if(r.voiceErr){A.toast(r.voiceErr==='short'?T('التسجيل قصير جدًا.','The recording is too short.'):error('no_mic'));return;}
  if(!r.voiceFile)return;
  return fetch('/pick/'+r.voiceFile).then(function(x){if(!x.ok)throw 0;return x.arrayBuffer();}).then(function(buf){sendVoice(new Blob([buf],{type:'audio/mp4'}),r.voiceMs,g);});
 }).catch(function(){A.toast(T('تعذّر إرسال التسجيل.','Could not send the recording.'));});
}
function recStop(send){
 if(!rec)return;
 var ms=Date.now()-recT0,mr=rec;rec=null;
 if(recTimer){clearInterval(recTimer);recTimer=null;}
 try{mr.onstop=function(){try{mr.stream.getTracks().forEach(function(t){t.stop();});}catch(e){}
  if(!send)return;
  var blob=new Blob(mr._chunks||[],{type:(mr.mimeType||'audio/webm').split(';')[0]});
  if(ms>700&&blob.size)sendVoice(blob,ms);else A.toast(T('التسجيل قصير جدًا.','The recording is too short.'));
 };mr.stop();}catch(e){}
 draw();
}
function recStart(){
 if(rec)return;
 if(!navigator.mediaDevices||!navigator.mediaDevices.getUserMedia){failure='no_mic';draw();return;}
 navigator.mediaDevices.getUserMedia({audio:true}).then(function(stream){
  var mr=new MediaRecorder(stream);mr._chunks=[];
  mr.ondataavailable=function(e){if(e.data&&e.data.size)mr._chunks.push(e.data);};
  mr.start();rec=mr;recT0=Date.now();
  recTimer=setInterval(function(){var e=node('co-rect');if(e)e.textContent=dur(Date.now()-recT0);},250);
  draw();
 },function(){failure='no_mic';draw();});
}
function stickerData(f){
 return new Promise(function(ok,no){
  if(!f||!/^image\//.test(f.type)){no();return;}
  var i=new Image(),url=URL.createObjectURL(f);
  i.onload=function(){URL.revokeObjectURL(url);
   try{
    var side=Math.min(i.naturalWidth,i.naturalHeight);
    var cv=document.createElement('canvas');cv.width=cv.height=512;
    var c=cv.getContext('2d');
    c.drawImage(i,(i.naturalWidth-side)/2,(i.naturalHeight-side)/2,side,side,0,0,512,512);
    ok({data:cv.toDataURL('image/png'),w:512,h:512});
   }catch(e){no();}
  };
  i.onerror=function(){URL.revokeObjectURL(url);no();};
  i.src=url;
 });
}
function sendSticker(file){
 var rp=replyTo;replyTo=null;            // الملصق ياخد الرد الحالي زي أي رسالة، وبعد الإرسال يتفضّى
 try{var cb=node('co-compose');if(cb)cb.classList.remove('typing');}catch(e){}
 upStart('sticker',file,'',function(){return stickerData(file).then(function(p){return {mime:'image/png',data:bare(p.data),meta:{w:512,h:512}};},function(){throw 'bad_image';});});
 if(rp&&ups.length)ups[ups.length-1].reply=rp;
 draw();
}

/* ===== مكتبة الملصقات: حفظ، حزم، مشاركة ===== */
var stk={open:false,pack:'',book:null,ask:'',supp:false},stkPick=false;
function stkToken(v){v=String(v||'').trim();var m=/\/(?:p|sticker)\/([A-Za-z0-9]{8,40})/.exec(v);if(m)return m[1].toLowerCase();if(/^[A-Za-z0-9]{8,40}$/.test(v))return v.toLowerCase();return '';}
function stkFind(id){var b=stk.book;if(!b||!b.packs)return null;for(var i=0;i<b.packs.length;i++){var s=b.packs[i].stickers.filter(function(x){return x.id===id;})[0];if(s){s.pack=b.packs[i].id;return s;}}return null;}
function stkLoad(){return req('stickerBook',{}).then(function(r){stk.book=r||null;if(r&&r.default&&(!stk.pack||!(r.packs||[]).some(function(p){return p.id===stk.pack;})))stk.pack=r.default;draw();},function(e){stk.book=null;A.toast(error(e));draw();});}
function stkOpen(){stk.open=true;stk.ask='';stk.supp=false;draw();if(!stk.book)stkLoad();}
function stkClose(){stk.open=false;stk.ask='';stk.supp=false;draw();}
function stkSend(id){var s=stkFind(id);if(!s||!groupId)return;var gid=groupId;
 var rp=replyTo;replyTo=null;                 /* الملصق من المكتبة ياخد الرد الحالي زي أي رسالة */
 req('send',{group:gid,text:'',nonce:crypto.randomUUID(),kind:'text',reply:rp?rp.id:undefined,media:{path:s.path,kind:'sticker',mime:s.mime||'image/png',bytes:0,w:s.w||512,h:s.h||512}})
  .then(function(){stkClose();load('coChat');},function(e){A.toast(error(e));});}
function stkSaveMsg(id){req('stickerSave',{message:id}).then(function(r){A.toast(r&&r.dup?T('الملصق محفوظ بالفعل','Already saved'):T('تم حفظ الملصق','Sticker saved'));stk.book=null;},function(e){A.toast(error(e));});}
function stkDelete(id){req('stickerDel',{id:id}).then(function(){stk.book=null;stkLoad();},function(e){A.toast(error(e));});}
function stkNewPack(){var el=node('co-stkname'),name=el?el.value.trim():'';if(!name){A.toast(T('اكتب اسم الحزمة','Type a pack name'));return;}
 req('stickerPack',{name:name}).then(function(r){stk.pack=r.id;stk.ask='';stk.book=null;stkLoad();},function(e){A.toast(error(e));});}
function stkDelPack(){var id=stk.pack;if(!id)return;appAsk(T('حذف الحزمة وكل ملصقاتها؟','Delete this pack and all its stickers?'),function(){
 req('stickerPackDel',{id:id}).then(function(){stk.pack='';stk.book=null;stkLoad();},function(e){A.toast(error(e));});});}
function stkShare(){var p=stk.pack||(stk.book&&stk.book.default);if(!p)return;req('stickerShare',{pack:p}).then(function(r){stk.ask='share:'+r.url;draw();},function(e){A.toast(error(e));});}
function stkImport(token){token=stkToken(token);if(!token){A.toast(T('الرابط غير صحيح','That link is not valid'));return;}
 req('stickerImport',{token:token}).then(function(r){stk.ask='';stk.book=null;stkLoad();A.toast(r&&r.added?T('تمت إضافة الحزمة','Pack added'):T('الحزمة موجودة بالفعل','Pack already added'));},function(e){A.toast(error(e));});}
function stkUpload(file){
 var pack=stk.pack||null;
 stickerData(file).then(function(p){
  req('mediaUp',{group:groupId,kind:'sticker',mime:'image/png',data:bare(p.data)}).then(function(r){
   var a={path:r.path,mime:'image/png',w:512,h:512};if(pack)a.pack=pack;
   req('stickerAdd',a).then(function(){stk.book=null;stkLoad();A.toast(T('تمت إضافة الملصق','Sticker added'));},function(e){A.toast(error(e));});
  },function(e){A.toast(error(e));});
 },function(){A.toast(error('bad_image'));});
}
function stickerSheet(){
 var b=stk.book,packs=(b&&b.packs)||[],cur=null;
 for(var i=0;i<packs.length;i++)if(packs[i].id===stk.pack)cur=packs[i];
 if(!cur)cur=packs[0]||null;
 var tabs=packs.map(function(p){return '<button type="button" class="co-stktab'+(cur&&p.id===cur.id?' on':'')+'" data-co="stkpack:'+p.id+'">'+E(p.name||T('ملصقاتي','My stickers'))+'</button>';}).join('');
 var items=(cur&&cur.stickers)||[];
 var grid=items.map(function(s){return '<button type="button" class="co-stk" data-co="stksend:'+s.id+'"><img alt="" src="'+E(s.url)+'" loading="lazy"></button>';}).join('');
 var body=!b?'<p class="co-meta">'+(window.__rmSpin?window.__rmSpin('sm'):T('جارٍ التحميل…','Loading…'))+'</p>'
  :(grid||'<p class="co-meta">'+T('لا توجد ملصقات بعد. أضف ملصقًا من صورة، أو احفظ ملصقًا من المحادثة بالضغط المطول عليه.','No stickers yet. Add one from a photo, or long-press a sticker in the chat to save it.')+'</p>');
 var extra='';
 if(stk.ask.indexOf('share:')===0)extra='<div class="co-fld"><label>'+T('رابط الحزمة','Pack link')+'</label><input class="co-in" id="co-stkurl" dir="ltr" readonly value="'+E(stk.ask.slice(6))+'"></div><button type="button" class="co-b co-primary co-full" data-co="stkcopy">'+T('نسخ الرابط','Copy link')+'</button>';
 else if(stk.ask==='newpack')extra='<div class="co-fld"><label for="co-stkname">'+T('اسم الحزمة','Pack name')+'</label><input class="co-in" id="co-stkname" maxlength="40"></div><button type="button" class="co-b co-primary co-full" data-co="stknewok">'+T('إنشاء','Create')+'</button>';
 else if(stk.ask==='import')extra='<div class="co-fld"><label for="co-stkimp">'+T('رابط الحزمة','Pack link')+'</label><input class="co-in" id="co-stkimp" dir="ltr" placeholder="https://rafiq-community.rfyqalmslm60.workers.dev/p/…"></div><button type="button" class="co-b co-primary co-full" data-co="stkimpok">'+T('أضف الحزمة','Add pack')+'</button>';
 return '<div class="co-sheetwrap" data-co="stkclose"><div class="co-sheet co-stksheet">'
  +'<div class="co-row co-between"><b class="co-title">'+T('ملصقاتي','My stickers')+'</b><button type="button" class="co-b co-icon" data-co="stkclose" aria-label="'+E(T('إغلاق','Close'))+'">'+XI+'</button></div>'
  +'<div class="co-stktabs">'+tabs+'<button type="button" class="co-stktab co-stknew" data-co="stknew">+ '+T('حزمة','Pack')+'</button></div>'
  +'<div class="co-stkgrid">'+body+'</div>'
  +extra
  +'<div class="co-actions">'+btn(T('ملصق من صورة','Sticker from a photo'),'stkadd','co-primary')+btn(T('مشاركة الحزمة','Share pack'),'stkshare')+btn(T('إضافة حزمة','Add pack'),'stkimport')+((cur&&!cur.def)?btn(T('حذف الحزمة','Delete pack'),'stkdelpack','co-danger'):'')+'</div>'
  +'<p class="co-meta">'+T('اضغط على الملصق لتبعته، واضغط عليه مطولًا لحذفه.','Tap a sticker to send it; long-press to delete it.')+'</p>'
  +'</div></div>';
}
function stkWire(root){
 var g=root.querySelector('.co-stkgrid');if(!g)return;
 var timer=null,cur='';
 var stop=function(){if(timer){clearTimeout(timer);timer=null;}};
 g.addEventListener('pointerdown',function(e){var b=e.target&&e.target.closest?e.target.closest('[data-co^="stksend:"]'):null;if(!b)return;cur=b.getAttribute('data-co').slice(8);stop();
  timer=setTimeout(function(){timer=null;stk.supp=true;appAsk(T('حذف هذا الملصق؟','Delete this sticker?'),function(){stkDelete(cur);});},550);});
 g.addEventListener('pointerup',stop);g.addEventListener('pointercancel',stop);g.addEventListener('pointerleave',stop);
}
window.__rmJoinInvite=function(token){token=String(token||"").toLowerCase();if(!/^[0-9a-f]{48}$/.test(token))return;run("joinLink",{token:token},function(r){if(r&&r.id){try{A.toast(T("تم الانضمام للختمة","Joined the khatma"))}catch(e){}if(window.__rmOpenChatAt)window.__rmOpenChatAt(r.id,"");}});};
window.__rmStickerImport=function(token){token=stkToken(token);if(!token)return;stkOpen();stk.ask='import:'+token;
 var go=function(){if(stk.open&&stk.book){var el=node('co-stkimp');if(el)el.value='https://rafiq-community.rfyqalmslm60.workers.dev/p/'+token;draw();appAsk(T('إضافة هذه الحزمة إلى ملصقاتك؟','Add this pack to your stickers?'),function(){stkImport(token);});}else setTimeout(go,300);};
 setTimeout(go,400);};
/* ===== كاميرا رفيق المسلم ===== */

var cam=null;
function camIc(d){return '<svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'+d+'</svg>';}
function camOpen(){
 if(cam)return;
 var el=document.createElement('div');el.id='rm-cam';el.dir='rtl';
 var b='border:1px solid rgba(242,193,78,.6);background:rgba(6,45,32,.7);color:#fff;border-radius:50%;width:52px;height:52px;display:grid;place-items:center;font:inherit;padding:0';
 el.innerHTML='<style>#rm-cam{position:fixed;inset:0;z-index:2147483000;background:#04231a;color:#fff;display:flex;flex-direction:column;padding:env(safe-area-inset-top,0px) 0 env(safe-area-inset-bottom,0px)}#rm-cam button{'+b+'}#rm-cam button:disabled{opacity:.35}#rm-cam .h{display:flex;align-items:center;justify-content:space-between;padding:14px}#rm-cam .h b{font-size:16px;color:#f2c14e}#rm-cam .v{contain:strict;flex:1;min-height:0;position:relative;margin:0 10px;border:2px solid #f2c14e;border-radius:24px;overflow:hidden;background:#000}#rm-cam video{width:100%;height:100%;object-fit:cover}#rm-cam .m{display:flex;justify-content:center;gap:10px;padding:12px}#rm-cam .m button{width:auto;height:36px;padding:0 22px;border-radius:99px}#rm-cam .m button.on,#rm-cam [data-c=flash].on{background:#f2c14e;color:#063323}#rm-cam .f{display:flex;align-items:center;justify-content:space-around;padding:4px 0 22px}#rm-cam [data-c=shot]{width:78px;height:78px;background:#fff;border:6px solid #1f7a56;box-shadow:0 0 0 2px #f2c14e}#rm-cam [data-c=shot].rec{background:#e5484d;border-radius:24px}#rm-cam .msg{position:absolute;inset:auto 12px 12px;text-align:center;font-size:14px;text-shadow:0 1px 4px #000}#rm-cam .w{position:fixed;inset:0;background:#fff;display:none;z-index:2}</style>'
 +'<div class="h"><button type="button" data-c="close" aria-label="'+T('إغلاق','Close')+'">'+camIc('<path d="M6 6l12 12M18 6 6 18"/>')+'</button><b>'+T('كاميرا رفيق المسلم','Rafiq camera')+'</b><button type="button" data-c="flash" aria-pressed="false" aria-label="'+T('الفلاش','Flash')+'">'+camIc('<path d="M13 2 4 14h7l-1 8 9-12h-7z"/>')+'</button></div>'
 +'<div class="v"><video autoplay playsinline muted></video><div class="msg" role="status"></div></div>'
 +'<div class="m"><button type="button" data-c="photo" class="on">'+T('صورة','Photo')+'</button><button type="button" data-c="video">'+T('فيديو','Video')+'</button></div>'
 +'<div class="f"><span style="width:52px"></span><button type="button" data-c="shot" aria-label="'+T('التقاط','Capture')+'"></button><button type="button" data-c="flip" aria-label="'+T('تبديل الكاميرا','Switch camera')+'">'+camIc('<path d="M4 11a8 8 0 0 1 14-5l2 2M20 4v4h-4M20 13a8 8 0 0 1-14 5l-2-2M4 20v-4h4"/>')+'</button></div><div class="w"></div>';
 document.body.appendChild(el);camBg(true);
 cam={el:el,face:'environment',video:false,flash:false,stream:null,rec:null,n:0};
 el.addEventListener('click',function(e){var x=e.target.closest('[data-c]');if(!x||!cam)return;var k=x.getAttribute('data-c');
  if(k==='close')camClose();else if(k==='shot')camShot();
  else if(cam.rec)return;
  else if(k==='flash'){cam.flash=!cam.flash;x.classList.toggle('on',cam.flash);x.setAttribute('aria-pressed',cam.flash);}
  else if(k==='flip'){cam.face=cam.face==='user'?'environment':'user';camStart();}
  else{cam.video=k==='video';el.querySelector('[data-c=photo]').classList.toggle('on',!cam.video);el.querySelector('[data-c=video]').classList.toggle('on',cam.video);camStart();}
 });
 document.addEventListener('visibilitychange',camHide);
 camStart();
}
function camBg(on){var s=document.getElementById('rm-cam-bg');if(!on){if(s)s.remove();return;}if(s)return;s=document.createElement('style');s.id='rm-cam-bg';
 s.textContent='body>*:not(#rm-cam){visibility:hidden!important}body>*:not(#rm-cam),body>*:not(#rm-cam) *{animation-play-state:paused!important;backdrop-filter:none!important;-webkit-backdrop-filter:none!important}';document.head.appendChild(s);}
function camHide(){if(document.hidden)camClose();}
function camStopTracks(){if(cam&&cam.stream){cam.stream.getTracks().forEach(function(t){t.stop();});cam.stream=null;}}
function camMsg(t){if(cam)cam.el.querySelector('.msg').textContent=t||'';}
function camShut(on){if(cam)cam.el.querySelector('[data-c=shot]').disabled=!on;}
function camStart(){
 camStopTracks();camShut(false);camMsg(T('جارٍ تشغيل الكاميرا…','Starting camera…'));
 var me=cam,n=++cam.n;
 var fail=function(){if(cam===me&&me.n===n)camMsg(T('اسمح للتطبيق باستخدام الكاميرا ثم اضغط زر التبديل','Allow camera access, then tap the switch button'));};
 if(!navigator.mediaDevices||!navigator.mediaDevices.getUserMedia){fail();return;}
 navigator.mediaDevices.getUserMedia({video:{facingMode:cam.face,width:{ideal:1280},height:{ideal:720},frameRate:{ideal:30,max:30}},audio:cam.video}).then(function(st){
  if(cam!==me||me.n!==n){st.getTracks().forEach(function(t){t.stop();});return;}
  me.stream=st;var v=me.el.querySelector('video');v.srcObject=st;v.style.transform=me.face==='user'?'scaleX(-1)':'';
  v.onloadedmetadata=function(){camShut(true);camMsg('');};
 },fail);
}
function camTorch(on){
 var t=cam&&cam.stream&&cam.stream.getVideoTracks()[0];
 if(!t||!t.getCapabilities||!t.getCapabilities().torch)return false;
 t.applyConstraints({advanced:[{torch:on}]}).catch(function(){});return true;
}
function camShot(){
 var me=cam;if(!me.stream)return;
 if(me.video){camRecord();return;}
 camShut(false);
 var torch=me.flash&&camTorch(true),white=me.flash&&!torch;
 if(white)me.el.querySelector('.w').style.display='block';
 setTimeout(function(){
  if(cam!==me)return;
  var v=me.el.querySelector('video'),c=document.createElement('canvas');c.width=v.videoWidth;c.height=v.videoHeight;
  var x=c.getContext('2d');if(me.face==='user'){x.translate(c.width,0);x.scale(-1,1);}x.drawImage(v,0,0);
  c.toBlob(function(bl){if(cam!==me)return;if(!bl){camShut(true);return;}camDone(new File([bl],'rafiq.jpg',{type:'image/jpeg'}),false);},'image/jpeg',.92);
 },me.flash?500:0);
}
function camRecord(){
 var me=cam,btn=me.el.querySelector('[data-c=shot]');
 if(me.rec){if(me.rec.state!=='inactive')me.rec.stop();return;}
 if(!window.MediaRecorder){camMsg(T('تسجيل الفيديو غير مدعوم','Video recording is not supported'));return;}
 var type=['video/mp4','video/webm;codecs=vp8,opus','video/webm'].filter(function(m){return MediaRecorder.isTypeSupported(m);})[0];
 var parts=[],t0=Date.now(),r=new MediaRecorder(me.stream,{mimeType:type,videoBitsPerSecond:1400000,audioBitsPerSecond:64000});
 me.rec=r;r.ondataavailable=function(e){if(e.data.size)parts.push(e.data);};
 r.onstop=function(){clearInterval(me.tm);if(cam!==me)return;var m=(type||'video/webm').split(';')[0],f=new File(parts,m==='video/mp4'?'rafiq.mp4':'rafiq.webm',{type:m});f.ms=Date.now()-t0;camDone(f,true);};
 if(me.flash)camTorch(true);
 r.start(500);btn.classList.add('rec');
 me.tm=setInterval(function(){var s=Math.round((Date.now()-t0)/1000);camMsg('● '+s+' / 60');if(s>=60&&r.state!=='inactive')r.stop();},250);
}
function camDone(file,video){camClose();mediaClose();mprev={file:file,url:URL.createObjectURL(file),video:video,hd:false,cap:draft};plus=false;draw();}
function camClose(){
 if(!cam)return;var me=cam;clearInterval(me.tm);camTorch(false);camStopTracks();cam=null;
 if(me.rec&&me.rec.state!=='inactive')me.rec.stop();
 camBg(false);me.el.remove();document.removeEventListener('visibilitychange',camHide);
}
function sendVideo(file){var cap=draft||'';draft='';
 upStart('video',file,cap,function(){return videoData(file).then(function(p){return {mime:(file.type||'video/mp4').split(';')[0],data:bare(p.data),meta:{ms:p.ms,w:p.w,h:p.h}};},function(x){throw x==='too_large'?x:'bad_video';});});
}
function mb(n){var b=Math.max(0,Number(n)||0);return b<102400?Math.max(1,Math.round(b/1024))+' KB':(b/1048576).toFixed(1).replace('.','،')+' MB';}
function sendPhoto(file,hd){var cap=draft||'';draft='';hdNext=false;
 upStart('photo',file,cap,function(){return photoData(file,hd).then(function(p){return {mime:p.mime||'image/jpeg',data:p.data,meta:{w:p.w,h:p.h,hd:p.hd}};},function(){throw 'bad_image';});});
}
function pollCard(p){
 var total=p.options.reduce(function(a,x){return a+x.n;},0);
 var rows=p.options.map(function(o,i){var pct=total?Math.round(o.n*100/total):0,mine=(p.mine||[]).indexOf(i)>=0;
  return '<button type="button" class="co-pollopt'+(mine?' on':'')+'" data-co="'+E('pv:'+p.id+':'+i)+'" aria-pressed="'+mine+'"><span class="co-pollbar" style="width:'+pct+'%"></span><span class="co-polltxt"><b>'+E(o.t)+'</b><i>'+c(pct)+'%</i></span></button>';}).join('');
 return '<div class="co-poll">'+rows+'<p class="co-meta">'+c(total)+' '+T('صوتًا','votes')+(p.anonymous?' · '+T('سري','anonymous'):'')+(p.multi?' · '+T('متعدد الإجابات','multi-answer'):'')+(p.quiz?' · '+T('اختبار','quiz'):'')+'</p></div>';
}
function pollForm(){
 var n=Math.max(2,Math.min(12,pollOpts));
 var rows='';for(var i=0;i<n;i++)rows+='<input class="co-in" id="co-po'+i+'" maxlength="120" placeholder="'+E(T('اختيار ','Option ')+(i+1))+'">';
 return '<div class="co-pick"><div class="co-row co-between"><b>'+T('استفتاء جديد','New poll')+'</b><button type="button" class="co-b co-icon" data-co="closepick" aria-label="'+T('إغلاق','Close')+'">'+XI+'</button></div>'
  +'<div class="co-fld"><label for="co-pq">'+T('السؤال','Question')+'</label><input class="co-in" id="co-pq" maxlength="300" placeholder="'+T('اكتب السؤال…','Ask a question…')+'"></div>'
  +rows
  +'<div class="co-actions">'+(n<12?btn(T('اختيار آخر','Add option'),'pollAdd'):'')+(n>2?btn(T('احذف الأخير','Remove last'),'pollDel'):'')+'</div>'
  +'<div class="co-seg"><button type="button" data-co="pollAnon" aria-pressed="'+(pollAnon?1:0)+'" class="'+(pollAnon?'on':'')+'">'+T('سري','Anonymous')+'</button>'
  +'<button type="button" data-co="pollMulti" aria-pressed="'+(pollMulti?1:0)+'" class="'+(pollMulti?'on':'')+'">'+T('أكثر من إجابة','Multi-answer')+'</button>'
  +'<button type="button" data-co="pollQuiz" aria-pressed="'+(pollQuiz?1:0)+'" class="'+(pollQuiz?'on':'')+'">'+T('اختبار','Quiz')+'</button></div>'
  +btn(T('أرسل الاستفتاء','Send poll'),'pollSend','co-primary co-full')+'</div>';
}
var plus=false,mprev=null,sset=false;
function mediaPreview(){var m=mprev;return '<div class="co-ed co-med"><div class="co-edstage">'+(m.video?'<video controls playsinline preload="auto" src="'+m.url+'#t=0.1"></video>':'<img alt="" src="'+m.url+'">')+'</div><button type="button" class="co-edx" data-co="mclose" aria-label="'+T('إغلاق','Close')+'">'+XI+'</button>'+(m.video?'<span class="co-hdchip">'+T('الجودة الأصلية','Original quality')+'</span>':'<button type="button" class="co-hdchip'+(m.hd?' on':'')+'" data-co="mhd" aria-pressed="'+!!m.hd+'">HD</button><button type="button" class="co-cropchip" data-co="mcrop">'+T('قص','Crop')+'</button>')+'<div class="co-edbar"><input id="co-mcap" maxlength="1000" placeholder="'+T('أضف تعليقًا…','Add a caption…')+'" value="'+E(m.cap)+'"><button type="button" class="co-edgo" data-co="msend">'+T('إرسال','Send')+'</button></div></div>';}
function mediaClose(){if(mprev){URL.revokeObjectURL(mprev.url);mprev=null;}}
function pickPanel(){
 if(picker==='poll')return pollForm();
 var kit=A.communityKit,items=[];
 var label=picker==='ayah'?T('آية من المصحف','Verse from the Quran'):picker==='dhikr'?T('ذكر من الأذكار','Dhikr from the app'):T('دعاء من الأدعية','Dua from the app');
 try{
  if(picker==='ayah'){TAFSIR_Q.slice(0,20).forEach(function(q){items.push({t:kit.ayah?kit.ayah(q[0],q[1]):'',s:T('سورة ','Surah ')+(kit.surahName?kit.surahName(q[0]):'')+' · '+T('الآية ','Ayah ')+c(q[1]),kind:'ayah'});});}
  else if(picker==='dhikr'){var ad=kit.adhkar?kit.adhkar():null;(((ad&&ad.items)||[])).slice(0,24).forEach(function(x){items.push({t:x.text||'',s:x.src||T('من أذكار التطبيق','App adhkar'),kind:'dhikr'});});}
  else{var ds=kit.duas?kit.duas():null;(ds||[]).slice(0,20).forEach(function(x){items.push({t:x.t||'',s:(x.h?x.h+' · ':'')+(x.s||''),kind:'dua'});});}
 }catch(e){}
 items=items.filter(function(x){return x.t;});
 pickItems=items;
 return '<div class="co-pick"><div class="co-row co-between"><b>'+label+'</b><button type="button" class="co-b co-icon" data-co="closepick" aria-label="'+T('إغلاق','Close')+'">'+XI+'</button></div><div class="co-picklist">'+btn(T('استفتاء','Poll'),'pick:poll')+btn(T('ملصق من صورة','Sticker from a photo'),'sticker')+'</div><div class="co-picklist">'+(items.length?items.map(function(x,i){return '<button type="button" class="co-pickrow" data-co="psend:'+i+'"><span class="co-trunc" dir="auto">'+E(x.t)+'</span><i class="co-meta">'+E(x.s)+'</i></button>';}).join(''):empty(T('لا يوجد محتوى.','Nothing to send.')))+'</div></div>';
}
var umenu=null,animIn={},animOut={},emojiOpen=false;
var EMOJIS=['😂','🤡','🥳','👽','💖','😀','😃','😄','😁','😆','😅','🤣','😊','🙂','🙃','😉','😍','🥰','😘','😗','😙','😚','😋','😜','🤪','😝','🤗','🤭','🤫','🤔','😐','😑','😶','😏','😒','🙄','😬','😌','😔','😪','😴','😷','🤒','🤕','🤢','🤮','🥵','🥶','😵','🤯','🤠','🥸','😎','🤓','🧐','😕','😟','🙁','😮','😯','😲','😳','🥺','😦','😧','😨','😰','😥','😢','😭','😱','😖','😣','😞','😓','😩','😫','🥱','😤','😡','😠','🤬','👍','👎','👏','🙌','🤝','🙏','💪','✌️','🤞','🤟','👌','🤌','👋','🤚','✋','🫶','👀','🧠','❤️','🧡','💛','💚','💙','💜','🖤','🤍','🤎','💔','💕','💞','💓','💗','💝','✨','⭐','🌟','🔥','💫','💥','🎉','🎊','🎁','🏆','🥇','🌙','☀️','🌤️','🌈','🌿','🍃','🌸','🌹','🌺','💐','🕊️','🕌','🕋','📖','📿','🤲','☺️','😇'];
function emojiPanel(){
 return '<div class="co-emojis">'+EMOJIS.map(function(e,i){return '<button type="button" class="co-emoji-b" data-co="emoji:'+i+'" aria-label="'+E(e)+'">'+e+'</button>';}).join('')+'</div>';
}
function emojiOnly(t){
 try{return !!t&&t.trim().length>0&&t.trim().length<=16&&!/[\p{L}\p{N}]/u.test(t);}catch(e){return false;}
}
function personOf(pid){
 var pool={};
 ((d.group&&d.group.members)||[]).forEach(function(m){pool[m.id]=m;});
 Object.keys((d.history&&d.history.authors)||{}).forEach(function(k){pool[k]=(d.history.authors)[k];});
 if(d.profile&&d.profile.id===pid)pool[pid]=d.profile;
 return pool[pid]||null;
}
function openUserSheet(pid){var p=personOf(pid);if(!p)return;umenu=p;draw();}
var mmenu=null;
var editing=null;
var sq={q:'',kind:'',days:0,person:'',busy:false};
var hdNext=false;
var rec=null,recT0=0,recTimer=null;
/* مشغّل الرسائل الصوتية: عنصر صوت واحد خارج الصفحة، فالتشغيل ما يقفش مع تحديث المحادثة */
var vp=new Audio(),vpId='',vpMs=0,vpRate=1;
function voiceHTML(m){var seed=0,bars='';String(m.id).split('').forEach(function(ch){seed=(seed*31+ch.charCodeAt(0))%2147483647;});
 for(var i=0;i<32;i++){seed=(seed*48271+i)%2147483647;bars+='<i style="height:'+(18+seed%83)+'%"></i>';}
 return '<div class="co-vp" data-vid="'+E(m.id)+'" data-src="'+E(m.media.url)+'" data-ms="'+(+m.media.ms||0)+'" dir="ltr"><button type="button" class="co-vplay" aria-label="'+T('تشغيل أو إيقاف','Play or pause')+'"><svg class="p" viewBox="0 0 24 24" aria-hidden="true"><path d="M8 5.5v13l11-6.5Z"/></svg><svg class="s" viewBox="0 0 24 24" aria-hidden="true"><path d="M7 5.5h3.6v13H7ZM13.4 5.5H17v13h-3.6Z"/></svg></button><div class="co-vmid"><button type="button" class="co-vwave" aria-label="'+T('تقديم','Seek')+'">'+bars+'</button><span class="co-vtime">'+dur(m.media.ms)+'</span></div><button type="button" class="co-vrate">1×</button></div>';}
function vpPaint(){[].forEach.call(document.querySelectorAll('.co-vp'),function(el){
 var on=el.dataset.vid===vpId,t=on?vp.currentTime*1000:0,len=+el.dataset.ms||vpMs||1,n=Math.round(Math.min(1,t/len)*32);
 el.classList.toggle('playing',on&&!vp.paused);
 [].forEach.call(el.querySelectorAll('i'),function(b,i){b.classList.toggle('on',i<n);});
 el.querySelector('.co-vtime').textContent=dur(t>0?t:len);
 el.querySelector('.co-vrate').textContent=vpRate+'×';});}
['play','pause','timeupdate','ended'].forEach(function(n){vp.addEventListener(n,function(){if(n==='ended'){vp.currentTime=0;}vpPaint();});});
document.addEventListener('click',function(e){
 var b=e.target.closest&&e.target.closest('.co-vp button');if(!b||Date.now()-heldAt<900||Date.now()-swipedAt<400)return;
 var el=b.closest('.co-vp');
 if(b.classList.contains('co-vrate')){vpRate=vpRate===1?1.5:vpRate===1.5?2:1;vp.playbackRate=vpRate;vpPaint();return;}
 var same=el.dataset.vid===vpId;
 if(!same){vpId=el.dataset.vid;vpMs=+el.dataset.ms;vp.src=el.dataset.src;vp.playbackRate=vpRate;}
 if(b.classList.contains('co-vwave')){var r=b.getBoundingClientRect(),f=Math.max(0,Math.min(1,(e.clientX-r.left)/r.width));
  var seek=function(){vp.currentTime=f*vpMs/1000;vpPaint();};if(vp.readyState)seek();else vp.addEventListener('loadedmetadata',seek,{once:true});}
 else if(same&&!vp.paused){vp.pause();return;}
 vp.play().catch(function(){A.toast(T('تعذّر تشغيل التسجيل.','Could not play the recording.'));});
});
var stickerPick=false;
var MIC='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="8.5" y="2.8" width="7" height="12" rx="3.5"/><path d="M5 11.5a7 7 0 0 0 14 0M12 18.5V21.2M8.8 21.2h6.4"/></svg>';
var pollOpts=2,pollAnon=false,pollMulti=false,pollQuiz=false;
function openMod(pid){var p=personOf(pid);if(!p)return;mmenu=p;umenu=null;draw();}
var rreaders=null,rdBusy=false;
function readersMenu(){
 var rows=(rreaders||[]).map(function(x){return '<div class="co-rdrow">'+av(x,'co-mini')+'<div class="co-flex"><b style="color:'+nameColor(x.id)+'">'+E(x.name||'')+'</b><span>'+T('قرأها ','Read at ')+when(x.at)+'</span></div></div>';}).join('');
 var body=rdBusy?'<p class="co-meta co-rdnone">'+(window.__rmSpin?window.__rmSpin('sm'):T('جارٍ التحميل…','Loading…'))+'</p>':(rows||'<p class="co-meta co-rdnone">'+T('لسه محدش قراها.','No one has read it yet.')+'</p>');
 return '<div class="co-float co-msgmenu co-readers" role="dialog"><b class="co-rdhead">'+T('قرأها','Read by')+'</b>'+body+'</div>';
}
function modSheet(){
 if(!mmenu)return '';
 var m=mmenu,g=d.group||{},muted=!!(m.muted_until&&m.muted_until>Date.now());
 var acts='';
 if(g.role==='owner')acts+=btn(m.role==='admin'?T('إزالة صلاحية الإشراف','Remove admin'):T('تعيين مشرف','Make admin'),'role:'+m.id+':'+(m.role==='admin'?'member':'admin'),'co-full');
 acts+=muted?btn(T('إلغاء الكتم','Unmute'),'unmute:'+m.id,'co-full co-primary'):btn(T('كتم 15 دقيقة','Mute 15 minutes'),'mute:'+m.id+':15','co-full')+btn(T('كتم ساعة','Mute 1 hour'),'mute:'+m.id+':60','co-full')+btn(T('كتم يوم','Mute 1 day'),'mute:'+m.id+':1440','co-full')+btn(T('كتم دائم','Mute permanently'),'mute:'+m.id+':0','co-full');
 acts+=btn(T('إزالة وحظر من المجموعة','Remove and ban'),'ban:'+m.id,'co-full co-danger');
 if(my&&String(my.username||'').toLowerCase()==='oliver')acts+=btn(m.verified?T('إزالة علامة التوثيق','Remove the verified badge'):T('إعطاء علامة التوثيق','Give the verified badge'),'vfy:'+m.id+':'+(m.verified?'0':'1'),'co-full');
 return '<div class="co-sheetwrap" data-co="closesheet"><div class="co-sheet"><div class="co-row">'+av(m,'co-mini')+'<div class="co-flex"><b class="co-title co-trunc">'+E(m.name||'')+'</b>'+small(tag(m.username))+'</div></div>'
  +small(muted?T('مكتوم حتى ','Muted until ')+when(m.muted_until):T('هذا العضو يستطيع الكتابة والتفاعل الآن.','This member can post and react right now.'))+acts+'</div></div>';
}
function userSheet(){
 if(!umenu)return '';
 var p=umenu,hidden=(d.hidden||[]).indexOf(p.username)>=0;
 return '<div class="co-sheetwrap" data-co="closesheet"><div class="co-sheet"><div class="co-row">'+av(p,'co-mini')+'<div class="co-flex"><b class="co-title co-trunc">'+E(p.name||'')+'</b>'+small(tag(p.username))+'</div></div>'
  +btn(T('نسخ اسم المستخدم','Copy username'),'copyuser:'+p.username,'co-full')
  +btn(hidden?T('إظهار صورتي له','Show my photo to them'):T('إخفاء صورتي عنه','Hide my photo from them'),'togghide:'+p.username,'co-full')
  +btn(T('عرض الملف الشخصي','View profile'),'profile:'+p.id,'co-full co-primary')+'</div></div>';
}
var crog=null;
document.addEventListener('pointerdown',function(e){
 var im=e.target.closest&&e.target.closest('#co-cropimg');if(!im||!crop)return;
 crog={x:e.clientX,y:e.clientY,cx:crop.x,cy:crop.y,w:Math.max(1,im.clientWidth),h:Math.max(1,im.clientHeight)};
 e.preventDefault();
});
document.addEventListener('pointermove',function(e){
 if(!crog||!crop)return;
 crop.x=Math.max(0,Math.min(1,crog.cx-(e.clientX-crog.x)/crog.w));
 crop.y=Math.max(0,Math.min(1,crog.cy-(e.clientY-crog.y)/crog.h));
 var im=node('co-cropimg');if(im)im.style.cssText=cropStyle();
},{passive:true});
document.addEventListener('pointerup',function(){crog=null;});
document.addEventListener('input',function(e){if(e.target.id==='co-name')d.formName=e.target.value;if(e.target.id==='co-zoom'&&crop){crop.z=+e.target.value;var im=node('co-cropimg');if(im)im.style.cssText=cropStyle();}});
document.addEventListener('pointercancel',function(){crog=null;});
var typingSent=0,typingTimer=null;
if(window.__rmTest)window.__rmTest.typers=function(list){d.typers=list||[];paintTyping();};
function paintTyping(){
 var box=node('co-typing');if(!box)return;
 var ids=(d.typers||[]).filter(function(x){return x&&x!==(my&&my.id);}).slice(0,4);
 if(!ids.length){if(box.firstChild)box.innerHTML='';box.__k='';box.hidden=true;return;}
 if(box.__k===ids.join()&&box.firstChild)return;box.__k=ids.join();
 var h=d.history||{},pool={};
 ((d.group&&d.group.members)||[]).forEach(function(m){pool[m.id]=m;});
 Object.keys(h.authors||{}).forEach(function(k){pool[k]=pool[k]||h.authors[k];});
 var avs=ids.map(function(id){var p=pool[id]||{id:id,name:'?'};return av(p,'co-mini');}).join('');
 box.hidden=false;
 box.innerHTML='<div class="co-typing-row">'+avs+'<span class="co-typing-txt">'+T('يكتب','typing')+'<i class="co-dots"><b></b><b></b><b></b></i></span></div>';
}
function sendTyping(){
 if(!groupId||tab()!=='coChat')return;
 var now=Date.now();if(now-typingSent<2500)return;typingSent=now;
 req('typing',{group:groupId}).catch(function(){});
}
function startReply(mid){
 var h=d.history,list=h?h.messages:[],m=null;
 for(var i=0;i<list.length;i++)if(list[i].id===mid){m=list[i];break;}
 if(!m)return;
 var who=m.author||(h.authors||{})[m.author_id]||{name:T('عضو','Member')};
 replyTo={id:m.id,aid:who.id,name:who.name,text:m.text};emoOpen=false;
 draw();
 var box=node('co-draft');if(box){box.focus();try{box.setSelectionRange(box.value.length,box.value.length);}catch(e){}}
}
var drag=null;
var pressTimer=null;
function endPress(){if(pressTimer){clearTimeout(pressTimer);pressTimer=null;}}
document.addEventListener('pointerdown',function(e){
 var avb=e.target.closest&&e.target.closest('.co-av[data-co^="profile:"]');
 if(avb){var pid=avb.getAttribute('data-co').split(':')[1];endPress();pressTimer=setTimeout(function(){pressTimer=null;openUserSheet(pid);},420);return;}
 var card=e.target.closest&&e.target.closest('.co-msg .co-card');if(!card)return;
 if(!card.querySelector('.co-more')||e.target.closest('audio,video,[data-co]'))return;
 var mid=card.closest('.co-msg').dataset.id;
 endPress();pressTimer=setTimeout(function(){pressTimer=null;heldAt=Date.now();if(msel!==mid)openFloat('msg',mid);try{if(navigator.vibrate)navigator.vibrate(12);}catch(x){}},420);
});
['pointerup','pointercancel','pointermove','scroll'].forEach(function(ev){document.addEventListener(ev,endPress,true);});
/* لمسة على الرسالة تفتح قائمتها (رد، نسخ، تفاعل...) */
var heldAt=0,swipedAt=0;
document.addEventListener('click',function(e){
 var t=e.target;if(tab()!=='coChat'||!t.closest||t.closest('[data-co],a,button,audio,video,input,textarea,label,.co-float,.co-shade'))return;
 var card=t.closest('.co-msg .co-card');if(!card||!card.querySelector('.co-more'))return;
 if(Date.now()-heldAt<900||Date.now()-swipedAt<400)return;
 openFloat('msg',card.closest('.co-msg').dataset.id);
});
document.addEventListener('contextmenu',function(e){if(e.target.closest&&e.target.closest('.co-msg .co-card'))e.preventDefault();if(e.target.closest&&e.target.closest('.co-chview article'))e.preventDefault();});
/* الضغط المطوّل على منشور القناة يفتح قائمته، ومن غير تحديد نص */
var chPress=null;
document.addEventListener('pointerdown',function(e){
 var art=e.target.closest&&e.target.closest('.co-chview article[data-pid]');if(!art)return;
 window.__chPressX=e.clientX;window.__chPressY=e.clientY;
 if(e.target.closest('[data-co]'))return;
 if(chPress){clearTimeout(chPress.t);chPress=null;}
 var pid=art.getAttribute('data-pid');
 chPress={t:setTimeout(function(){chPress=null;var v=document.querySelector('.co-chview');if(v&&v.querySelector('.co-chfloat'))return;
  var own=ch&&ch.owner;
  if(!own){var p=ch&&ch.posts.filter(function(x){return String(x.id)===String(pid);})[0];if(!p)return;
   var vv=document.querySelector('.co-chview');var menu='<div class="co-chshade" data-co="chmenuclose"></div><div class="co-float co-chfloat" role="menu"><div class="co-mlist">'+(p.text?chMi('chcopy:'+pid,'copy',T('نسخ النص','Copy text')):'')+chMi('chshare:'+pid,'reply',T('مشاركة المنشور','Share post'))+'</div></div>';
   vv.insertAdjacentHTML('beforeend',menu);var m=vv.querySelector('.co-chfloat'),a=art.getBoundingClientRect();m.style.left=Math.max(8,Math.min(a.left+8,innerWidth-m.offsetWidth-8))+'px';m.style.top=Math.max(8,Math.min(a.bottom+6,innerHeight-m.offsetHeight-8))+'px';art.classList.add('co-sel');return;}
  chMenu(pid);try{if(navigator.vibrate)navigator.vibrate(12);}catch(x){}},420)};
});
['pointerup','pointercancel','scroll'].forEach(function(ev){document.addEventListener(ev,function(){if(chPress){clearTimeout(chPress.t);chPress=null;}},true);});
document.addEventListener('pointermove',function(e){if(!chPress)return;var dx=Math.abs(e.clientX-(window.__chPressX||0)),dy=Math.abs(e.clientY-(window.__chPressY||0));if(dx>10||dy>10){clearTimeout(chPress.t);chPress=null;}},true);
/* ضغطة واحدة على المنشور (للمالك فقط) تفتح كبسولة الخيارات */
document.addEventListener('click',function(e){
 var art=e.target.closest&&e.target.closest('.co-chview article[data-pid]');if(!art)return;
 if(e.target.closest('[data-co]')||e.target.closest('.chpbtn'))return;
 if(!(ch&&ch.owner))return;
 var v=document.querySelector('.co-chview');if(!v)return;
 if(v.querySelector('.co-chfloat'))return;
 if(window.__chSuppressTap){window.__chSuppressTap=0;return;}
 chMenu(art.getAttribute('data-pid'));
},true);
document.addEventListener('pointerdown',function(e){
 /* السحب للرد من أي مكان في سطر الرسالة، مش من الفقاعة بس */
 var msg=e.target.closest&&e.target.closest('.co-msg');if(!msg||!msg.dataset.id)return;
 var card=msg.querySelector('.co-card');if(!card||!card.querySelector('.co-more'))return;
 drag={card:card,id:msg.dataset.id,x:e.clientX,y:e.clientY,dx:0,moved:false};
});
document.addEventListener('pointermove',function(e){
 if(!drag)return;var dx=e.clientX-drag.x;
 if(!drag.moved&&Math.abs(dx)<10&&Math.abs(e.clientY-drag.y)<10)return;
 if(dx<=0){drag.card.style.transform='';drag.card.classList.remove('co-armed');return;}
 drag.moved=true;endPress();var d=Math.min(96,dx);drag.dx=d;
 drag.card.style.transform='translateX('+d+'px)';
 drag.card.classList.toggle('co-armed',d>48);
},{passive:true});
document.addEventListener('pointerup',function(){
 if(!drag)return;var t=drag;drag=null;
 t.card.style.transform='';t.card.classList.remove('co-armed');
 if(t.dx>10)swipedAt=Date.now();
 if(t.dx>48)startReply(t.id);
});
document.addEventListener('pointercancel',function(){
 if(!drag)return;var t=drag;drag=null;t.card.style.transform='';t.card.classList.remove('co-armed');
});
document.addEventListener('visibilitychange',function(){if(tab()!=='coChat')return;if(document.hidden)stopSocket();else load('coChat');});
if(pages.indexOf(tab())>=0)A.render();
/* أي تعديل بعد الحفظ يعيد الأزرار إلى «حفظ» */
function unsaved(){if(!d.saved)return;d.saved=false;document.querySelectorAll('#co-root [data-co="saveProfile"]').forEach(function(b){b.textContent=b.id==='co-save'?T('حفظ الملف الشخصي','Save profile'):T('حفظ','Save');});}
document.addEventListener('input',function(e){if(e.target.id==='co-bio'){d.formBio=e.target.value;bioPaint(e.target.value);}if(e.target.id==='co-name'){d.formName=e.target.value;}if(e.target.id==='co-un'){d.formUser=e.target.value;}if(e.target.id==='co-name'||e.target.id==='co-un'||e.target.id==='co-bio')unsaved();});
/* ===== منشور الآية كستوري: يستقبل الصورة من منشئ الصور في التطبيق ===== */
/* فتح القناة من كارت الصفحة الرئيسية (تعمل حتى بدون حساب) */
window.__rmOpenChannel=function(){try{chShow();chLoad();chPrefs();chLive();}catch(e){}};
window.__rmOpenChatAt=function(g,mid){if(!g)return;pendingChat={g:String(g),mid:String(mid||'')};var n=0,go=function(){if(!userId&&!(window.__rmAuthSignedIn&&window.__rmAuthSignedIn())){if(++n<40){setTimeout(go,300);return;}}try{openGroup(g,'coChat');}catch(e){}load('coChat');chatScrollTo(mid);};go();};
window.__rmOpenChannelPost=function(pid){try{chShow();chLoad();}catch(e){}if(!pid)return;var n=0;var t=function(){var el=document.querySelector('.co-chview article[data-pid="'+pid+'"]');if(el&&el.scrollIntoView){el.scrollIntoView({block:'center'});return;}if(++n<30)setTimeout(t,250);};setTimeout(t,500);};
try{chLoad();}catch(e){}
window.rmStoryFromImage=function(png,cb){
 cb=cb||function(){};
 var signed=!!userId||!!(window.__rmAuthSignedIn&&window.__rmAuthSignedIn());
 if(!signed||!userId)return cb({needAuth:true});
 var img=new Image();
 img.onload=function(){
  var max=1080,k=Math.min(1,max/Math.max(img.width,img.height)),c=document.createElement('canvas');
  c.width=Math.max(1,Math.round(img.width*k));c.height=Math.max(1,Math.round(img.height*k));
  c.getContext('2d').drawImage(img,0,0,c.width,c.height);
  var q=.9,out=c.toDataURL('image/jpeg',q);
  while(out.length>360000&&q>.4){q-=.1;out=c.toDataURL('image/jpeg',q);}
  if(!/^data:image\/jpeg;base64,\/9j\//.test(out))return cb({error:'bad_image'});
  req('storyPost',{photo:out,caption:'',privacy:'all',noForward:true}).then(function(){
   req('stories',{}).then(function(r){apply(r);draw();cb({ok:true});},function(){cb({ok:true});});
  },function(e){cb({error:e});});
 };
 img.onerror=function(){cb({error:'bad_image'});};
 img.src=png;
};
/* ===== Rafiq voice call (audio only, P2P WebRTC) ===== */
var CALL={st:'idle',peer:'',name:'',pc:null,stream:null,id:'',t0:0,tick:null,muted:false,spk:false,ring:null,remote:null,off:null,ans:false};
var CALL_ICE=[{urls:'stun:stun.l.google.com:19302'},{urls:'stun:stun1.l.google.com:19302'},{urls:'stun:stun2.l.google.com:19302'},{urls:'stun:stun.cloudflare.com:3478'}];
var PHONE_IC='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 4h4l2 5-2.5 1.5a12 12 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2.2 2A16 16 0 0 1 3 6.2 2 2 0 0 1 5 4z"/></svg>';
var CALL_X='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>';
var CALL_SPK='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 10v4h3l4 4V6L7 10H4z"/><path d="M16 9a4 4 0 0 1 0 6M18.5 6.5a8 8 0 0 1 0 11"/></svg>';
var CALL_MIC='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5 11a7 7 0 0 0 14 0M12 18v3"/></svg>';
var CALL_MICOFF='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5 11a7 7 0 0 0 14 0M12 18v3M4 4l16 16"/></svg>';
function callTime(ms){var s=Math.max(0,Math.floor(ms/1000));return Math.floor(s/60)+':'+('0'+(s%60)).slice(-2);}
function callBox(){return document.getElementById('co-callbox');}
function callRemove(){var b=callBox();if(b)b.remove();}
function callPaint(){
 var b=callBox();if(!b){b=document.createElement('div');b.id='co-callbox';b.className='co-callwrap';document.body.appendChild(b);}
 var ph=CALL.photo?photo(CALL.photo):'';
 var sub=CALL.st==='out'?T('جارٍ الرنين…','Ringing…'):CALL.st==='in'?T('مكالمة صوتية واردة','Incoming voice call'):CALL.st==='live'?T('مكالمة صوتية','Voice call'):T('انتهت المكالمة','Call ended');
 var mid=CALL.st==='live'?'<div class="co-calltime" dir="ltr" id="co-calltime">'+callTime(Date.now()-CALL.t0)+'</div>':CALL.st==='in'?'':'<div class="co-calltime co-calldots" id="co-calltime">'+callTime(0)+'</div>';
 var act='';
 var cell=function(act2,cls,ic,label,on){return '<div class="co-callcell"><button type="button" class="co-callbtn '+(cls||'')+(on?' on':'')+'" data-co="'+act2+'" aria-label="'+E(label)+'">'+ic+'</button><span class="co-calllb">'+E(label)+'</span></div>';};
 if(CALL.st==='in')act='<div class="co-callact">'+cell('callend','no',CALL_X,T('رفض','Decline'))+cell('callaccept','ok',PHONE_IC,T('رد','Accept'))+'</div>';
 else if(CALL.st==='live')act='<div class="co-callact">'+cell('callmute','mute'+(CALL.muted?' on':''),CALL.muted?CALL_MICOFF:CALL_MIC,T('كتم','Mute'),CALL.muted)+cell('callspeaker','spk'+(CALL.spk?' on':''),CALL_SPK,T('مكبر الصوت','Speaker'),CALL.spk)+cell('callend','no',CALL_X,T('إنهاء','End'))+'</div>';
 else if(CALL.st==='out')act='<div class="co-callact">'+cell('callend','no',CALL_X,T('إلغاء','Cancel'))+'</div>';
 b.innerHTML='<div class="co-callbg"'+(ph?' style="background-image:url('+E(ph)+')"':'')+'></div><div class="co-callshade"></div>'
  +'<div class="co-callcard"><div class="co-callav'+(CALL.st==='out'?' co-callpulse':'')+'">'+av({name:CALL.name||'؟',photo:CALL.photo})+'</div>'
  +'<b class="co-callname">'+E(CALL.name||T('مكالمة','Call'))+'</b><span class="co-callsub">'+E(sub)+'</span>'+mid+act+'<audio id="co-callaudio" autoplay playsinline></audio></div>';
}
function callSignalSend(kind,extra){
 var a={group:groupId,kind:kind,to:CALL.peer,id:CALL.id};if(extra)for(var k in extra)a[k]=extra[k];
 try{req('call',a).then(function(){},function(){});}catch(e){}
}
function callFlushIce(){if(!CALL.pc||!CALL.pc.remoteDescription)return;var q=CALL.iceQ||[];CALL.iceQ=[];q.forEach(function(c){try{CALL.pc.addIceCandidate(c);}catch(e){}});}
function callNew(){
 var pc=new RTCPeerConnection({iceServers:CALL_ICE});
 pc.onicecandidate=function(e){if(e.candidate)callSignalSend('ice',{cand:{candidate:e.candidate.candidate,sdpMid:e.candidate.sdpMid,sdpMLineIndex:e.candidate.sdpMLineIndex}});};
 pc.ontrack=function(e){CALL.remote=e.streams&&e.streams[0]||null;var au=document.getElementById('co-callaudio');if(au&&CALL.remote)au.srcObject=CALL.remote;};
 pc.onconnectionstatechange=function(){if(pc.connectionState==='connected'&&CALL.st!=='live'){if(CALL.ring){clearTimeout(CALL.ring);CALL.ring=null;}CALL.st='live';CALL.t0=Date.now();if(CALL.tick)clearInterval(CALL.tick);CALL.tick=setInterval(function(){var t=document.getElementById('co-calltime');if(t)t.textContent=callTime(Date.now()-CALL.t0);},1000);callPaint();}
  else if(pc.connectionState==='failed'||pc.connectionState==='disconnected'){if(CALL.st==='live'){A.toast(T('انقطعت المكالمة','Call dropped'));callEnd(false);}else{A.toast(T('مش قادر أوصل للمكالمة على الشبكة دي','Could not connect the call on this network'));callEnd(true);}}};
 return pc;
}
function callMic(){
 if(!navigator.mediaDevices||!navigator.mediaDevices.getUserMedia)return Promise.reject('no_mic');
 return navigator.mediaDevices.getUserMedia({audio:{echoCancellation:true,noiseSuppression:true,autoGainControl:true},video:false});
}
function callStart(person){
 if(!person||!person.id||person.id===(my&&my.id))return;
 if(CALL.st!=='idle'){A.toast(T('فيه مكالمة شغالة','A call is already active'));return;}
 CALL.st='out';CALL.iceQ=[];CALL.peer=person.id;if(CALL.ring)clearTimeout(CALL.ring);CALL.ring=setTimeout(function(){if(CALL.st==='out'){A.toast(T('محدش رد على المكالمة','No answer'));callEnd(true);}},30000);CALL.name=person.name||'';CALL.photo=person.photo||'';CALL.id=crypto.randomUUID();CALL.muted=false;CALL.ans=false;
 callPaint();
 callMic().then(function(st){
  CALL.stream=st;CALL.pc=callNew();
  st.getTracks().forEach(function(t){CALL.pc.addTrack(t,st);});
  return CALL.pc.createOffer().then(function(o){return CALL.pc.setLocalDescription(o);}).then(function(){
   callSignalSend('ring',{sdp:CALL.pc.localDescription.sdp});});
 },function(e){
  CALL.st='idle';callRemove();
  A.toast(e==='no_mic'||String(e).indexOf('NotAllowed')>=0?T('محتاج إذن المايك للمكالمة','Microphone permission is needed'):T('مش قادر أفتح المايك','Could not open the microphone'));
 });
}
function callAccept(){
 if(CALL.st!=='in'||!CALL.off)return;
 CALL.st='out';callPaint();
 callMic().then(function(st){
  CALL.stream=st;CALL.pc=callNew();
  st.getTracks().forEach(function(t){CALL.pc.addTrack(t,st);});
  return CALL.pc.setRemoteDescription({type:'offer',sdp:CALL.off}).then(function(){callFlushIce();return CALL.pc.createAnswer();}).then(function(ans){
   return CALL.pc.setLocalDescription(ans);}).then(function(){
   callSignalSend('answer',{sdp:CALL.pc.localDescription.sdp});CALL.st='live';CALL.t0=Date.now();callPaint();});
 },function(){A.toast(T('محتاج إذن المايك للمكالمة','Microphone permission is needed'));callSignalSend('busy');callEnd(false);});
}
function callEnd(send){
 if(send!==false&&CALL.peer&&CALL.id)callSignalSend('end');
 if(CALL.tick){clearInterval(CALL.tick);CALL.tick=null;}
 if(CALL.ring){clearTimeout(CALL.ring);CALL.ring=null;}
 if(CALL.stream){try{CALL.stream.getTracks().forEach(function(t){t.stop();});}catch(e){}}
 if(CALL.pc){try{CALL.pc.close();}catch(e){}}
 CALL.pc=null;CALL.stream=null;CALL.remote=null;CALL.off=null;CALL.iceQ=[];CALL.st='idle';CALL.peer='';CALL.id='';CALL.muted=false;
 callRemove();
}
function callMute(){
 CALL.muted=!CALL.muted;
 if(CALL.stream)CALL.stream.getAudioTracks().forEach(function(t){t.enabled=!CALL.muted;});
 callPaint();
}
function callIncoming(j){
 if(!j||j.k!=='ring'||!j.from||(j.to&&my&&j.to!==my.id))return;
 if(CALL.st!=='idle'){callSignalSend('busy');return;}
 var p=personOf(j.from)||{};
 CALL.st='in';CALL.peer=j.from;CALL.name=p.name||T('عضو','Member');CALL.photo=p.photo||'';CALL.id=j.id||'';CALL.off=j.sdp||null;
 callPaint();
}
function callSignal(j){
 if(!j||j.t!=='call')return;
 if(j.from&&my&&j.from===my.id)return;
 if(j.to&&my&&j.to!==my.id)return;
 if(j.k==='ring'){callIncoming(j);return;}
 if(j.k==='answer'&&CALL.pc&&CALL.st==='out'){try{CALL.pc.setRemoteDescription({type:'answer',sdp:j.sdp}).then(callFlushIce,function(){});}catch(e){}return;}
 if(j.k==='ice'&&CALL.pc&&j.cand&&j.cand.candidate){try{if(CALL.pc.remoteDescription){CALL.pc.addIceCandidate(j.cand);}else{(CALL.iceQ=CALL.iceQ||[]).push(j.cand);}}catch(e){}return;}
 if(j.k==='end'||j.k==='busy'){if(CALL.st!=='idle'){if(j.k==='busy')A.toast(T('مشغول في مكالمة تانية','They are on another call'));callEnd(false);}return;}
}
function callSheet(){
 var g=d.group||{},ms=(g.members||[]).filter(function(x){return x&&x.id&&my&&x.id!==my.id;});
 return '<div class="co-sheetwrap" data-co="closesheet"><div class="co-sheet inv"><h3>'+T('مكالمة صوتية','Voice call')+'</h3><p class="co-meta">'+T('المكالمة محتاجة شبكة تسمح بالاتصال المباشر (واي فاي أو بيانات مفتوحة).','Calls need a network that allows a direct connection (Wi-Fi or open data).')+'</p>'
 +(ms.length?ms.map(function(x){return '<button type="button" class="co-chatrow" data-co="callto:'+x.id+'">'+av(x)+'<span class="co-flex"><b class="co-trunc co-title">'+E(x.name||T('عضو','Member'))+'</b></span>'+sv(PHONE_IC)+'</button>';}).join(''):'<p class="co-meta">'+T('مفيش أعضاء تانيين في المجموعة','No other members yet')+'</p>')+'</div></div>';
}
var callPoll=null,callCursor=0;
function callPollStart(){if(callPoll)return;callPoll=setInterval(callPollTick,2500);setTimeout(callPollTick,600);}
function callPollStop(){if(callPoll){clearInterval(callPoll);callPoll=null;}}
function callPollTick(){
 if(!groupId||tab()!=='coChat'){callPollStop();return;}
 req('callInbox',{group:groupId,after:callCursor}).then(function(r){
  if(!r||!r.signals)return;
  if(typeof r.last==='number'&&r.last>callCursor)callCursor=r.last;
  r.signals.forEach(function(g2){if(g2.at&&Date.now()-g2.at>90000)return;if(CALL.id&&g2.call&&g2.call!==CALL.id&&CALL.st!=='idle')return;callSignal({t:'call',k:g2.kind,from:g2.from,to:g2.to,id:g2.call,sdp:g2.payload&&g2.payload.sdp,cand:g2.payload&&g2.payload.cand});});
 },function(){});
}
window.__rmCallPoll=function(){callPollTick();};
function coCloseTop(){
 if(callBox()){callEnd(true);return true;}
 if(pcolOpen){pcolOpen=false;draw();return true;}
 if(calling){calling=false;draw();return true;}
 if(fwdMsg){fwdMsg=null;draw();return true;}
 if(vphoto){vphoto=null;draw();return true;}
 if(document.querySelector('.co-delwrap')){delClose();return true;}
 if(document.querySelector('.co-vdfull')){vdClose();return true;}
 if(document.querySelector('.co-lightbox')){var lb=document.querySelector('.co-lightbox');lb.remove();return true;}
 if(stk.open){stk.open=false;draw();return true;}
 if(mmenu||umenu){mmenu=null;umenu=null;draw();return true;}
 if(chatmenu||msel||plus){closeFloat();chatmenu=false;msel='';plus=false;draw();return true;}
 if(d.inv){d.inv=false;draw();return true;}
 if(mprev){mediaClose();return true;}
 if(document.querySelector('.co-stwrap')){storyClose();return true;}
 if(document.querySelector('.co-viewer')){var v=document.querySelector('.co-viewer');v.remove();return true;}
 return false;
}
var overlayPushed=false;
function overlayOpen(){return !!(callBox()||pcolOpen||calling||fwdMsg||vphoto||stk.open||mmenu||umenu||chatmenu||msel||plus||d.inv||mprev||document.querySelector('.co-stwrap')||document.querySelector('.co-delwrap')||document.querySelector('.co-vdfull'));}
function overlaySync(){
 try{
  if(overlayOpen()&&!overlayPushed){history.pushState({t:tab()},'');overlayPushed=true;}
  else if(!overlayOpen()&&overlayPushed){history.replaceState({t:tab()},'');overlayPushed=false;}
 }catch(e){}
}
window.addEventListener('popstate',function(ev){try{if(coCloseTop()){overlayPushed=false;if(ev&&ev.stopImmediatePropagation)ev.stopImmediatePropagation();}}catch(e){}},true);
function callSpeaker(){CALL.spk=!CALL.spk;var au=document.getElementById('co-callaudio');if(au){au.volume=1;if(CALL.spk&&au.setSinkId){try{au.setSinkId('default');}catch(e){}}}try{if(window.AndroidNative&&AndroidNative.setSpeaker)AndroidNative.setSpeaker(CALL.spk);}catch(e){}callPaint();}
window.__rmBack=function(){try{
 if(window.__tlBack&&window.__tlBack())return true;
 var chv=document.querySelector('.co-chview');
 if(chv){try{chInfoClose();chStop();}catch(e){} chv.remove(); return true;}
 var ov=document.querySelector('.co-delwrap,.co-vpopshade,.co-chstory,.co-chinfo,.co-giftview,.co-float,.co-lightbox');
 if(ov){ov.remove();return true;}
 if(vphoto){vphoto=null;vpid='';secure(false);draw();return true;}
 if(avOpen&&tab()==='coUser'){avOpen=false;draw();return true;}
 if(story&&story.cur){storyClose();return true;}
 var prev=coStack.pop();
 if(prev&&prev!==tab()){A.go(prev);return true;}
 var r=document.getElementById('co-root');
 if(r&&r.offsetParent!==null&&A&&typeof A.back==='function'){A.back();return true;}
}catch(e){}return false;};
document.addEventListener('click',function(e){var t=e.target;if(t&&t.classList&&t.classList.contains('co-delwrap')){t.remove();}},true);
window.__rmCall=function(){return CALL;};window.__rmCallStart=function(id){var p=personOf(id);if(p)callStart(p);};
})();

/* ===== منتقي الإشارة: كتابة @ تُظهر أعضاء المجموعة للاختيار ===== */
(function(){
 function esc(x){return String(x==null?'':x).replace(/[&<>"']/g,function(c){return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c];});}
 function close(){var b=document.getElementById('co-msug');if(b){b.hidden=true;b.innerHTML='';b._ms=null;}}
 function open(v){
  var box=document.getElementById('co-msug'),t=document.getElementById('co-draft');
  if(!box||!t)return;
  var m=/(^|\s)@([A-Za-z0-9_.]*)$/.exec(v||'');
  if(!m){close();return;}
  var q=(m[2]||'').toLowerCase();
  var ms=((window.__coMembers&&window.__coMembers())||[]).filter(function(x){
    var u=String(x.username||'').toLowerCase();if(!u)return false;
    return q?(u.indexOf(q)===0||String(x.name||'').indexOf(m[2])>=0):true;
  }).slice(0,6);
  if(!ms.length){close();return;}
  box._ms=ms;
  box.innerHTML=ms.map(function(x,i){var avt='';try{avt=window.__coAv?window.__coAv(x,'co-mini',false):'';}catch(e){avt='';}
   return '<button type="button" class="co-msi" data-co-msug="'+i+'">'+(avt?'<span class="co-msav">'+avt+'</span>':'')+'<b>'+esc(x.name||x.username)+'</b><span>@'+esc(x.username)+'</span></button>';}).join('');
  box.hidden=false;
  try{var cp=document.getElementById('co-compose');var ch=cp?cp.getBoundingClientRect().height:64;box.style.bottom=(Math.round(ch)+12)+'px';}catch(e){}
 }
 document.addEventListener('input',function(e){if(e.target&&e.target.id==='co-draft')open(e.target.value);},true);
 document.addEventListener('click',function(e){
  var b=e.target&&e.target.closest?e.target.closest('[data-co-msug]'):null;if(!b)return;
  e.preventDefault();e.stopPropagation();
  var box=document.getElementById('co-msug'),t=document.getElementById('co-draft');
  var p=box&&box._ms?box._ms[+b.getAttribute('data-co-msug')]:null;if(!p||!t)return;
  t.value=String(t.value||'').replace(/(^|\s)@([A-Za-z0-9_.]*)$/,function(_,sp){return sp+'@'+p.username+' ';});
  close();t.focus();
 },true);
 document.addEventListener('keydown',function(e){if(e.key==='Escape'){try{if(document.querySelector('.co-chview .co-float'))chMenuClose();}catch(x){}}if(e.target&&e.target.id==='co-draft'&&e.key==='Escape')close();},true);
})();

/* النقر على كبسولة الإشارة يفتح ملف العضو، ومن غير ما يشغّل ضغطة الرسالة نفسها */
(function(){
 document.addEventListener('click',function(e){
  var m=e.target&&e.target.closest?e.target.closest('.co-mention'):null;if(!m)return;
  var id=m.getAttribute('data-muser');if(!id)return;
  e.preventDefault();e.stopPropagation();
  var t=document.createElement('button');t.setAttribute('data-co','profile:'+id);t.style.display='none';
  document.body.appendChild(t);t.click();t.remove();
 },true);
})();
