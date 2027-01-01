/* ===== لوحة المتسابقين (رفيق المسلم) =====
 * شاشة مستقلة داخل التطبيق: ترتيب بالنقاط + تحديات يومية وأسبوعية + احتفال + بطاقة مشارك.
 * النقاط كلها من الخادم: هذا الملف لا يجمع نقاطًا ولا يثق بأي رقم محلي.
 * التحديات التقريرية (أذكار، ورد، صلاة على النبي) يقرّها المستخدم بنفسه بزر «خلصت»،
 * والشاشة لا تدّعي أنها متحقَّق منها. جزء الختمة يُحتسب من الخادم فقط.
 */
(function(){
  'use strict';
  var B = window.RafiqCommunity;
  var seq = 0, pending = {};

  if (B && typeof B.addEventListener === 'function') {
    B.addEventListener('message', function(e){
      try { var r = JSON.parse(e.data), fn = pending[r.id]; if (fn) { delete pending[r.id]; fn(r); } } catch (x) {}
    });
  }

  function req(op, args){
    return new Promise(function(ok, no){
      if (!B || typeof B.postMessage !== 'function') { no('unavailable'); return; }
      var id = 'lb_' + (++seq);
      var t = setTimeout(function(){ delete pending[id]; no('offline'); }, 20000);
      pending[id] = function(r){ clearTimeout(t); if (r.ok) ok(r.data || {}); else no(r.error || 'offline'); };
      var ax = args || {};
      try { B.postMessage(JSON.stringify({ id: id, op: op, args: ax })); }
      catch (e) { clearTimeout(t); delete pending[id]; no('offline'); }
    });
  }

  function E(s){
    return String(s == null ? '' : s).replace(/[&<>"']/g, function(c){
      return ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c];
    });
  }
  function num(n){
    n = Math.max(0, Math.round(Number(n) || 0));
    return String(n).replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  }

  var IC = {
    crown:'<path d="M3 8l4 3 5-6 5 6 4-3-2 11H5L3 8z"/>',
    medal:'<path d="M8.5 3l3 5.2M15.5 3l-3 5.2"/><circle cx="12" cy="15.2" r="4.8"/><path d="M12 12.6l.8 1.7 1.9.3-1.4 1.3.4 1.9-1.7-.9-1.7.9.4-1.9-1.4-1.3 1.9-.3z"/>',
    trophy:'<path d="M7 4h10v4a5 5 0 0 1-10 0V4z"/><path d="M7 5H4v2a3 3 0 0 0 3 3M17 5h3v2a3 3 0 0 1-3 3"/><path d="M12 13v4M8 20h8"/>',
    star:'<path d="M12 3.6l2.6 5.3 5.9.8-4.3 4.1 1.1 5.8L12 16.9l-5.3 2.7 1.1-5.8-4.3-4.1 5.9-.8z"/>',
    flame:'<path d="M12 3s5 4.2 5 9a5 5 0 0 1-10 0c0-2 1-3.6 2.4-5C10 9 12 8 12 3z"/>',
    book:'<path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H19v15H6.5A2.5 2.5 0 0 0 4 20.5z"/><path d="M4 5.5v15"/>',
    moon:'<path d="M20 14.5A8 8 0 0 1 9.5 4 8.2 8.2 0 1 0 20 14.5z"/>',
    share:'<path d="M12 3v11"/><path d="M8 7l4-4 4 4"/><path d="M5 14v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5"/>',
    back:'<path d="M9 5l7 7-7 7"/>',
    chev:'<path d="M15 5l-7 7 7 7"/>',
    check:'<path d="M4 12.5l5 5L20 6.5"/>',
    user:'<circle cx="12" cy="8" r="3.6"/><path d="M4.5 20c1.2-3.6 4-5.4 7.5-5.4S18.3 16.4 19.5 20"/>'
  };
  /* شعار المسابقة: نجمة ثُمانية بداخلها منصة الفائزين */
  var LOGO = '<svg class="lblogo" viewBox="0 0 24 24" aria-hidden="true"><path d="M12.00 1.40L15.10 4.51L19.50 4.50L19.49 8.90L22.60 12.00L19.49 15.10L19.50 19.50L15.10 19.49L12.00 22.60L8.90 19.49L4.50 19.50L4.51 15.10L1.40 12.00L4.51 8.90L4.50 4.50L8.90 4.51z" fill="#e3c377" stroke="#e3c377" stroke-width="1" stroke-linejoin="round"/>' +
    '<circle cx="12" cy="12" r="7" fill="#0b3d2f"/><path d="M8.6 15.8v-2.6M12 15.8V8.4M15.4 15.8v-4.4" fill="none" stroke="#f4dc9c" stroke-width="2.2" stroke-linecap="round"/></svg>';
  function svg(p, cls){ return '<svg class="' + (cls || '') + '" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' + p + '</svg>'; }

  var ST = { period: 'week', view: 'board', data: null, loading: false, err: '', busy: {}, shown: 30, more: true, fetching: false, moreErr: false };

  function av(p, cls){
    var initial = (p && p.name ? p.name.trim().charAt(0) : '؟');
    var inner = p && p.photo ? '<img alt="" loading="lazy" src="' + E(p.photo) + '">' : E(initial);
    return '<span class="lbav ' + (cls || '') + '">' + inner + '</span>';
  }

  function toast(msg){
    var d = document.createElement('div');
    d.textContent = msg;
    d.style.cssText = 'position:fixed;left:50%;bottom:calc(84px + env(safe-area-inset-bottom,0px));transform:translateX(-50%);' +
      'background:#0b3b2ee6;color:#fff;padding:10px 16px;border-radius:14px;font-size:13px;z-index:90;max-width:80vw;text-align:center';
    document.body.appendChild(d);
    setTimeout(function(){ d.style.transition = 'opacity .3s'; d.style.opacity = '0'; }, 1600);
    setTimeout(function(){ d.remove(); }, 2000);
  }

  function meId(){ try { return window.__rmCommunityUserId || (window.RMCO && RMCO.me && RMCO.me.id) || null; } catch (e) { return null; } }

  /* ---------- الرسم ---------- */
  function iconBtn(act, icon, label){
    return '<button type="button" class="lbshare" data-lb="' + act + '" aria-label="' + label + '">' + svg(icon) + '</button>';
  }
  function hero(){
    return '<div class="lbhero">' +
      LOGO +
      '<div><h1>لوحة المتسابقين</h1><p>ترتيب مباشر بالنقاط والتحديات</p></div>' +
      '<button type="button" class="lbshare lbinfo" data-lb="rules" aria-label="قوانين المسابقة">i</button>' +
      iconBtn('share', IC.share, 'شارك ترتيبك') + '</div>';
  }
  function subHero(title, sub){
    return '<div class="lbhero sub">' + iconBtn('board', IC.back, 'رجوع للوحة') +
      '<div><h1>' + title + '</h1><p>' + sub + '</p></div></div>';
  }
  function tabs(){
    var t = [['day', 'اليوم'], ['week', 'الأسبوع'], ['all', 'كل الوقت']];
    return '<div class="lbtabs">' + t.map(function(x){
      return '<button type="button" data-lb="tab:' + x[0] + '" aria-pressed="' + (ST.period === x[0]) + '" class="' + (ST.period === x[0] ? 'on' : '') + '">' + x[1] + '</button>';
    }).join('') + '</div>';
  }
  function emptyBox(){
    return '<div class="lbempty"><span class="lbmark">' + svg(IC.trophy) + '</span>' +
      'لسه مفيش نقاط في الفترة دي.<br>ابدأ تحدّي من تحت، وأول ما تخلّص هتلاقي اسمك هنا.</div>';
  }
  /* منصة على شكل محاريب: الأول في المنتصف وأعلى. المركز الخالي يبقى في مكانه. */
  function podium(list){
    if (!list.length) return '';
    return '<div class="lbpodium">' + [1, 0, 2].map(function(i){
      var p = list[i], cls = ['one', 'two', 'three'][i];
      var arch = '<span class="lbarch"><svg viewBox="0 0 100 120" preserveAspectRatio="none" aria-hidden="true">' +
        '<path d="M1 120V46C1 24 30 16 50 1c20 15 49 23 49 45v74"/></svg><b>' + (p ? p.rank : i + 1) + '</b></span>';
      if (!p) return '<div class="lbp empty ' + cls + '"><span class="lbav">؟</span><b class="lbname">المكان متاح</b><div class="lbpts">&nbsp;</div>' + arch + '</div>';
      return '<button type="button" class="lbp ' + cls + (p.isMe ? ' me' : '') + '" data-lb="user:' + E(p.id) + '">' +
        (i === 0 ? '<span class="lbmedal">' + svg(IC.crown) + '</span>' : '') +
        av(p) +
        '<b class="lbname">' + E(p.name || 'بدون اسم') + '</b>' +
        '<div class="lbpts">' + num(p.points) + ' <small>نقطة</small></div>' + arch +
        '</button>';
    }).join('') + '</div>';
  }
  function row(p){
    var mine = p.isMe;
    return '<li class="lbrow ' + (mine ? 'me' : '') + '" data-lb="user:' + E(p.id) + '">' +
      '<span class="lbrk">' + p.rank + '</span>' + av(p) +
      '<span class="lbmain"><b>' + E(p.name || 'بدون اسم') + (mine ? ' <span class="lbflag">أنت</span>' : '') + '</b>' +
      '<span>' + svg(IC.flame, 'lbflame') + num(p.streak) + ' يوم متتالي</span></span>' +
      '<span class="lbpts">' + num(p.points) + '<small>نقطة</small></span>' +
      '</li>';
  }
  function nextBar(d){
    var me = d.me || {};
    if (!me.rank) return '';
    var first = me.rank === 1, target = me.next == null ? me.points : me.next;
    var need = Math.max(0, target - me.points + 1);
    var pct = first ? 100 : (target > 0 ? Math.min(100, Math.round(me.points / (target + 1) * 100)) : 0);
    return '<div class="lbnext">' +
      '<div class="lbme"><div><small>مركزك</small><b>' + me.rank + '</b></div>' +
      '<div><small>نقاطك</small><b>' + num(me.points) + '</b></div>' +
      '<div><small>أيام متتالية</small><b>' + num(me.streak) + '</b></div></div>' +
      '<div class="lbbar gold"><i style="width:' + pct + '%"></i></div>' +
      '<p>' + (first ? 'أنت في المركز الأول 🎉' : 'باقي ' + num(need) + ' نقطة للمركز ' + (me.rank - 1)) + '</p></div>';
  }
  /* ---------- قائمة بلا نهاية: تُعرض على دفعات، وتُطلب الصفحات التالية من الخادم ---------- */
  var PAGE = 30, moreObs = null;
  function fullList(d){
    var list = (d.top || []).slice();
    if (d.me && d.me.id && !list.some(function(p){ return p.id === d.me.id; })) {
      list.push({ id: d.me.id, name: d.me.name, photo: d.me.photo, points: d.me.points, streak: d.me.streak, rank: d.me.rank, isMe: true });
      list.sort(function(a, b){ return b.points - a.points; });
    }
    list.forEach(function(p, i){ if (!p.rank) p.rank = i + 1; if (d.me && p.id === d.me.id) p.isMe = true; });
    return list;
  }
  function moreHTML(rest){
    if (ST.moreErr) return '<button type="button" class="lbbtn" data-lb="more">تعذّر تحميل المزيد، إعادة المحاولة</button>';
    return rest.length > ST.shown || ST.more ? 'جاري تحميل المزيد…' : '';
  }
  function watchMore(){
    if (moreObs) { moreObs.disconnect(); moreObs = null; }
    var el = document.getElementById('lbmore');
    if (!el || ST.moreErr || typeof IntersectionObserver !== 'function') return;
    moreObs = new IntersectionObserver(function(en){ if (en[0].isIntersecting) loadMore(); }, { rootMargin: '400px' });
    moreObs.observe(el);
  }
  function paintMore(){
    var ul = document.getElementById('lbrest'), el = document.getElementById('lbmore');
    if (!ul || !el || !ST.data) return;
    var rest = fullList(ST.data).slice(3);
    ul.innerHTML = rest.slice(0, ST.shown).map(row).join('');
    el.innerHTML = moreHTML(rest);
    if (el.innerHTML) watchMore(); else if (moreObs) moreObs.disconnect();
  }
  function loadMore(){
    var d = ST.data;
    if (!d || ST.fetching || ST.view !== 'board') return;
    if (fullList(d).length - 3 > ST.shown) { ST.shown += PAGE; paintMore(); return; }
    if (!ST.more) { paintMore(); return; }
    ST.fetching = true;
    req('lbState', { period: ST.period, offset: (d.top || []).length, limit: 50 }).then(function(r){
      if (ST.data !== d) return;
      var seen = {};
      (d.top || []).forEach(function(p){ seen[p.id] = 1; });
      var fresh = (r.top || []).filter(function(p){ return !seen[p.id]; });
      if (fresh.length) { d.top = d.top.concat(fresh); ST.shown += PAGE; } else ST.more = false;
      ST.fetching = false; paintMore();
    }).catch(function(){
      if (ST.data !== d) return;
      ST.fetching = false; ST.moreErr = true; paintMore();
    });
  }
  function boardHTML(d){
    var list = fullList(d), rest = list.slice(3);
    return '<div class="lbstage">' + hero() + tabs() + (list.length ? podium(list) : emptyBox()) + '</div>' +
      (list.length ? nextBar(d) : '') +
      (rest.length ? '<h2 class="lbsechead">باقي المتسابقين</h2><ul class="lblist" id="lbrest">' + rest.slice(0, ST.shown).map(row).join('') + '</ul>' +
        '<div class="lbmore" id="lbmore">' + moreHTML(rest) + '</div>' : '') +
      '<div class="lbactions">' +
      '<button type="button" class="lbcta" data-lb="chal"><span class="lbic">' + svg(IC.star) + '</span>' +
      '<b>التحديات</b><span>' + challengeSummary(d) + '</span></button>' +
      '<button type="button" class="lbcta" data-lb="rules"><span class="lbic">' + svg(IC.book) + '</span>' +
      '<b>قوانين المسابقة</b><span>كيف تُحسب النقاط والترتيب</span></button></div>';
  }
  function challengeSummary(d){
    var ch = d.challenges || [], done = ch.filter(function(c){ return c.done; }).length;
    if (!ch.length) return 'لا توجد تحديات متاحة';
    return 'أكملت ' + done + ' من ' + ch.length + ' في هذه الفترة';
  }

  function chalCard(c){
    var busy = !!ST.busy[c.id];
    var pct = c.target > 1 ? Math.round((c.progress || 0) / c.target * 100) : (c.done ? 100 : 0);
    var btn;
    if (c.done) btn = '<button type="button" class="lbbtn ok" disabled>تم ' + svg(IC.check) + '</button>';
    else if (c.auto) btn = '<button type="button" class="lbbtn ghost" disabled>تلقائي</button>';
    else if (!c.started) btn = '<button type="button" class="lbbtn" data-lb="start:' + E(c.id) + '"' + (busy ? ' disabled' : '') + '>ابدأ التحدي</button>';
    else if (c.target > 1) btn = '<button type="button" class="lbbtn" data-lb="inc:' + E(c.id) + '"' + (busy ? ' disabled' : '') + '>+10</button>';
    else btn = '<button type="button" class="lbbtn" data-lb="done:' + E(c.id) + '"' + (busy ? ' disabled' : '') + '>خلصت</button>';
    var prog = (c.started || c.done) && c.target > 1
      ? '<div class="lbbar"><i style="width:' + pct + '%"></i></div>' : '';
    return '<div class="lbcard ' + (c.done ? 'done' : '') + '">' +
      '<span class="lbic">' + svg(IC[c.icon] || IC.star) + '</span>' +
      '<span class="lbmain"><b>' + E(c.title) + '</b><span>' + E(c.note) +
      (c.target > 1 ? ' · ' + num(c.progress) + '/' + num(c.target) : '') + '</span>' + prog + '</span>' +
      '<span class="lbptsbadge">+' + c.points + '</span>' + btn + '</div>';
  }
  function chalHTML(d){
    var day = (d.challenges || []).filter(function(c){ return c.period === 'day'; });
    var week = (d.challenges || []).filter(function(c){ return c.period === 'week'; });
    var me = d.me || {};
    return subHero('التحديات', 'يومية وأسبوعية، والنقاط تتحسب لوحدها') +
      '<div class="lbscore"><div class="lbsc"><small>نقاطك هذا الأسبوع</small><b>' + num(me.points) + '</b>' +
      '<span>المركز ' + (me.rank || '—') + ' · ' + num(me.streak) + ' يوم متتالي</span></div>' +
      '<span class="lbtrophy">' + LOGO + '</span></div>' +
      (day.length ? '<h2 class="lbsechead">تحديات اليوم</h2><div class="lbchal">' + day.map(chalCard).join('') + '</div>' : '') +
      (week.length ? '<h2 class="lbsechead">تحديات الأسبوع</h2><div class="lbchal">' + week.map(chalCard).join('') + '</div>' : '') +
      '<p class="lbnote">التحديات اللي عليها زر «خلصت» أنت اللي بتأكدها بنفسك، والتطبيق بيسجلها مرة واحدة في اليوم. جزء الختمة لوحده بيتحسب من الخادم لما الجزء يخلص فعلًا.</p>';
  }

  /* القوانين على شكل كبسولات: كل قاعدة في كبسولة، ولكل كبسولة ⓘ صغيرة تفتح تفصيلها.
     نفس شكل كبسولة الهيدر: نفس الحد ونصف القطر والخلفية. */
  var RULES = [
    ['نقاط الوقت', 'كل 30 دقيقة من النشاط الحقيقي داخل التطبيق = 5 نقاط.', 'النشاط الحقيقي هو قراءة صفحة أو تشغيل تلاوة أو استخدام شاشة فعلًا. ترك التطبيق مفتوحًا دون استخدام، أو وجوده في الخلفية، لا يُحسب.'],
    ['صفحة قرآن', '5 نقاط لكل صفحة تُقرأ في المصحف.', 'تُحتسب عند تقليب الصفحة فعلًا، لا عند فتح المصحف.'],
    ['جزء ختمة', '100 نقطة عند إتمام جزء في ختمة.', 'يُحتسب تلقائيًا من الخادم عندما يُعلَّم الجزء كمكتمل، ولا يمكن تأكيده يدويًا.'],
    ['أذكار', '20 نقطة لأذكار الصباح و20 لأذكار المساء.', 'مرة واحدة لكل فترة، ويؤكدها المستخدم بنفسه بزر «خلصت».'],
    ['تسبيح', '5 نقاط لكل مرة.', 'تُحتسب من عدّاد السبحة في التطبيق.'],
    ['صورة آية', '10 نقاط عند مشاركتها أو وضعها في قصة.', 'تُحتسب عند المشاركة الفعلية للصورة.'],
    ['جلسة استماع', '5 نقاط لكل جلسة تلاوة أو راديو أو تلفاز.', 'تُحتسب بعد دقيقة تشغيل متصلة على الأقل.'],
    ['شاشة أخرى', 'نقطة واحدة عند استخدام أي شاشة في التطبيق.', 'مرة لكل شاشة في المدة الواحدة، وليس عند فتح التطبيق فقط.'],
    ['التحديات', 'لكل تحدٍّ نقاطه المكتوبة بجانبه.', 'التحدي اليومي مرة كل يوم، والأسبوعي مرة كل أسبوع، ولا يُحتسب مرتين في نفس المدة.'],
    ['حساب الترتيب', 'اليوم والأسبوع وكل الوقت.', 'ترتيب اليوم يجمع نقاط اليوم، والأسبوع يجمع نقاط الأسبوع من أوله، وكل الوقت يجمع كل النقاط. عند التساوي يتقدّم صاحب الأيام المتتالية الأكثر.'],
    ['ضمانات', 'النقاط تُحسب في الخادم فقط.', 'لا يقبل الخادم أي رقم من التطبيق، والنقطة لا تُحتسب إلا إذا حدث الفعل، ولا تُحتسب مرتين لنفس العمل.']
  ];
  function rulesHTML(){
    return subHero('قوانين المسابقة', 'اضغط على أي قاعدة لتفاصيلها') +
      '<div class="lbcaps">' + RULES.map(function(r, i){
        return '<div class="lbrulecap" data-lb="rule:' + i + '">' +
          '<span class="lbrc-t"><b>' + E(r[0]) + '</b><span>' + E(r[1]) + '</span></span>' +
          '<span class="lbrc-i" aria-hidden="true">i</span>' +
          '<p class="lbrc-d">' + E(r[2]) + '</p></div>';
      }).join('') + '</div>';
  }

  function body(){
    if (ST.loading && !ST.data) return '<div class="lbempty lbempty-load">'+(window.__rmSpin?window.__rmSpin():'جاري التحميل…')+'</div>';
    if (ST.err && !ST.data) return '<div class="lbempty">تعذّر التحميل.<br><button type="button" class="lbbtn" data-lb="reload">إعادة المحاولة</button></div>';
    var d = ST.data || { top: [], me: {}, challenges: [] };
    if (ST.view === 'rules') return rulesHTML();
    return ST.view === 'chal' ? chalHTML(d) : boardHTML(d);
  }

  /* التطبيق يضيف كارت «آية اليوم» لكل صفحة بعد الرسم؛ نشيله من صفحتنا ونتابع أي إضافة لاحقة. */
  function cleanView(){
    try{
      var v = document.getElementById('view');
      if (!v || !document.getElementById('lbroot')) return;
      Array.prototype.slice.call(v.children).forEach(function(c){
        if (c.id === 'lbroot') return;
        if (c.classList && (c.classList.contains('bkb') || c.classList.contains('lbw'))) return;
        c.remove();
      });
    }catch(e){}
  }
  /* كارت «آية اليوم» يظهر فوق صفحتنا في التطبيق ولا يخصّها: نزيله أينما ظهر خارج جذرنا. */
  function killAya(){
    try{
      if (!document.getElementById('lbroot')) return;
      var all = document.querySelectorAll('#view *, body > *');
      for (var i = 0; i < all.length; i++) {
        var e = all[i];
        if (e.id === 'lbroot' || (e.closest && e.closest('#lbroot'))) continue;
        var t = e.textContent || '';
        if (t.indexOf('آية اليوم') === -1) continue;
        var card = e;
        while (card.parentElement && card.parentElement !== document.body && !(card.parentElement.id === 'view')) card = card.parentElement;
        if (card.id === 'lbroot' || card.classList.contains('lbw')) continue;
        card.remove();
      }
    }catch(x){}
  }
  var viewObs = null;
  function watchView(){
    if (viewObs) return;
    var v = document.getElementById('view');
    if (!v || typeof MutationObserver !== 'function') return;
    viewObs = new MutationObserver(function(){ if (document.getElementById('lbroot')) { cleanView(); killAya(); } });
    viewObs.observe(v, { childList: true });
  }

  function paint(){
    killAya();
    var root = document.getElementById('lbroot');
    if (!root) return;
    var guest = !(window.__rmAuthSignedIn && window.__rmAuthSignedIn());
    root.innerHTML = (guest && ST.view !== 'rules') ? (hero() + guestCard()) : body();
    cleanView();
    watchView();
    watchMore();
  }

  function guestCard(){
    return '<div class="card co-empty">سجّل الدخول للانضمام إلى المسابقة والظهور في لوحة المتسابقين' +
      '<div class="co-actions" style="justify-content:center"><button type="button" class="co-b co-primary" onclick="window.__rmAuthOpenUi&&window.__rmAuthOpenUi()">تسجيل الدخول</button></div></div>';
  }
  function page(){
    if (!(window.__rmAuthSignedIn && window.__rmAuthSignedIn())) { setTimeout(function(){ if (document.getElementById('lbroot')) mount(); }, 0); return '<div class="lbw" id="lbroot">' + hero() + guestCard() + '</div>'; }
    setTimeout(function(){ if (document.getElementById('lbroot')) { mount(); load(); } }, 0);
    return '<div class="lbw" id="lbroot">' + hero() + '<div class="lbempty lbempty-load">' + (window.__rmSpin ? window.__rmSpin() : 'جاري التحميل…') + '</div></div>';
  }

  function load(){
    ST.loading = true;
    if (!ST.data) paint();
    else if (window.__rmLoad) window.__rmLoad(true);
    var done = function(){ if (window.__rmLoad) window.__rmLoad(false); };
    req('lbState', { period: ST.period }).then(function(d){
      done(); ST.data = d; ST.err = ''; ST.loading = false; ST.shown = PAGE; ST.more = true; ST.fetching = false; ST.moreErr = false; paint(); maybeCelebrate(d);
    }).catch(function(e){
      done(); ST.err = String(e); ST.loading = false; paint();
    });
  }

  /* ---------- الاحتفال بالوصول للثلاثة الأوائل ---------- */
  function maybeCelebrate(d){
    var me = d && d.me;
    if (!me || !me.rank || me.rank > 3) return;
    var key = 'rm_lb_cele_' + ST.period;
    var seen = 0;
    try { seen = Number(localStorage.getItem(key) || 0); } catch (e) {}
    if (seen && seen <= me.rank) return;
    try { localStorage.setItem(key, String(me.rank)); } catch (e) {}
    showCelebration(me, d);
  }
  function showCelebration(me, d){
    var old = document.getElementById('lbcele'); if (old) old.remove();
    var colors = ['#e6cf8b', '#7fd1b0', '#ffffff', '#c9a24a'];
    var conf = '';
    for (var i = 0; i < 26; i++) {
      conf += '<i style="left:' + (Math.random() * 100).toFixed(1) + '%;background:' + colors[i % colors.length] +
        ';animation-duration:' + (2.4 + Math.random() * 2).toFixed(1) + 's;animation-delay:' + (Math.random() * 1.2).toFixed(1) + 's"></i>';
    }
    var el = document.createElement('div');
    el.className = 'lbcele'; el.id = 'lbcele';
    el.innerHTML = '<div class="lbconf">' + conf + '</div><div class="lbcwrap">' +
      '<div class="lbcrown">' + svg(IC.crown) + '</div>' +
      '<div class="lbcav">' + (me.photo ? '<img alt="" src="' + E(me.photo) + '">' : E((me.name || '؟').charAt(0))) + '</div>' +
      '<h2>مبروك يا ' + E((me.name || '').split(' ')[0] || 'صاحبي') + '!</h2>' +
      '<p>وصلت إلى المركز ' + me.rank + ' 🎉</p>' +
      '<div class="lbcstats"><div><b>' + num(me.points) + '</b><small>نقطة</small></div>' +
      '<div><b>' + num(me.streak) + '</b><small>يوم متتالي</small></div>' +
      '<div><b>' + num((d.challenges || []).filter(function(c){ return c.done; }).length) + '</b><small>تحدي مكتمل</small></div></div>' +
      '<div class="lbcbtns"><button type="button" data-lb="share">شارك ترتيبك</button>' +
      '<button type="button" class="ghost" data-lb="cele-close">تمام</button></div></div>';
    document.body.appendChild(el);
  }

  /* ---------- بطاقة المشارك ---------- */
  function openUser(id){
    if (!id) return;
    req('lbUser', { person: id }).then(function(d){
      var p = d.person || {};
      var old = document.getElementById('lbsheet'); if (old) old.remove();
      var el = document.createElement('div');
      el.className = 'lbsheet'; el.id = 'lbsheet';
      el.innerHTML = '<div class="lbscard"><header>' + av(p) +
        '<div><b>' + E(p.name || 'بدون اسم') + (p.verified ? ' <span class="lbflag">موثّق</span>' : '') + '</b>' +
        '<span>' + (p.username ? '@' + E(p.username) : '') + (p.level ? ' · ' + E(p.level) : '') + '</span></div></header>' +
        (p.bio ? '<p style="font-size:12.5px;color:color-mix(in srgb,var(--tx) 70%,transparent);margin:0 0 8px">' + E(p.bio) + '</p>' : '') +
        '<div class="lbgrid"><div><b>' + num(d.points) + '</b><small>نقطة</small></div>' +
        '<div><b>' + num(d.week) + '</b><small>هذا الأسبوع</small></div>' +
        '<div><b>' + (d.rank || '—') + '</b><small>المركز</small></div>' +
        '<div><b>' + num(d.streak) + '</b><small>يوم متتالي</small></div>' +
        '<div><b>' + num(d.done) + '</b><small>تحدي مكتمل</small></div></div>' +
        '<button type="button" class="lbclose" data-lb="sheet-close">إغلاق</button></div>';
      el.addEventListener('click', function(ev){ if (ev.target === el) el.remove(); });
      document.body.appendChild(el);
    }).catch(function(){ toast('تعذّر فتح الملف'); });
  }

  function shareRank(){
    var me = (ST.data && ST.data.me) || {};
    var txt = 'أنا في المركز ' + (me.rank || '—') + ' في لوحة المتسابقين في تطبيق رفيق المسلم بـ ' + num(me.points) + ' نقطة.\n' +
      'الحقني في التحديات: ' + (location.origin || '');
    if (navigator.share) { navigator.share({ text: txt }).catch(function(){}); return; }
    var done = function(){ toast('تم نسخ ترتيبك'); };
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(txt).then(done, function(){ toast('مش قادر أنسخ'); });
    else toast('مش قادر أنسخ');
  }

  /* ---------- الأحداث ---------- */
  function mount(){
    if (mount.bound) return;
    mount.bound = true;
    document.addEventListener('click', function(ev){
      var el = ev.target && ev.target.closest ? ev.target.closest('[data-lb]') : null;
      if (!el) return;
      var act = el.getAttribute('data-lb');
      if (act === 'tab:all' || act === 'tab:day' || act === 'tab:week') {
        ST.period = act.slice(4); ST.view = 'board'; ST.data = null; paint(); load(); return;
      }
      if (act === 'chal') { ST.view = 'chal'; paint(); return; }
      if (act === 'rules') { ST.view = 'rules'; paint(); return; }
      if (act.indexOf('rule:') === 0) { el.classList.toggle('open'); return; }
      if (act === 'board') { ST.view = 'board'; paint(); return; }
      if (act === 'reload') { load(); return; }
      if (act === 'more') { ST.moreErr = false; loadMore(); return; }
      if (act === 'share') { shareRank(); return; }
      if (act === 'cele-close') { var c = document.getElementById('lbcele'); if (c) c.remove(); return; }
      if (act === 'sheet-close') { var s = document.getElementById('lbsheet'); if (s) s.remove(); return; }
      if (act.indexOf('user:') === 0) { openUser(act.slice(5)); return; }
      if (act.indexOf('start:') === 0) { actChallenge(act.slice(6), 'start'); return; }
      if (act.indexOf('done:') === 0) { actChallenge(act.slice(5), 'done'); return; }
      if (act.indexOf('inc:') === 0) { actChallenge(act.slice(4), 'inc'); return; }
    });
  }

  function actChallenge(id, kind){
    if (ST.busy[id]) return;
    ST.busy[id] = true; paint();
    var op = kind === 'start' ? 'lbStart' : (kind === 'done' ? 'lbDone' : 'lbInc');
    var args = { ch: id };
    if (kind === 'inc') args.n = 10;
    req(op, args).then(function(){
      ST.busy[id] = false;
      return req('lbState', { period: ST.period }).then(function(d){ ST.data = d; paint(); });
    }).catch(function(e){
      ST.busy[id] = false; paint();
      toast(e === 'not_started' ? 'اضغط «ابدأ التحدي» الأول' : 'حصلت مشكلة، جرّب تاني');
    });
  }

  /* ---------- تسجيل نشاط التطبيق ---------- */
  var actQueue = {}, actTimer = null;
  function act(kind, n){
    if (!kind) return;
    actQueue[kind] = (actQueue[kind] || 0) + Math.max(1, Math.min(50, Number(n) || 1));
    if (actTimer) return;
    actTimer = setTimeout(function(){
      var q = actQueue; actQueue = {}; actTimer = null;
      Object.keys(q).forEach(function(k){
        req('lbAct', { kind: k, n: q[k] }).catch(function(){});
      });
    }, 1200);
  }

  /* نقاط الوقت: ٥ لكل ٣٠ دقيقة نشاط حقيقي. لا تُحسب إلا والتطبيق في المقدمة والمستخدم بيتفاعل. */
  var actMs = 0, lastTouch = 0, tickTimer = null, flushTimer = null;
  function touch(){ lastTouch = Date.now(); }
  ['pointerdown','keydown','scroll','touchstart'].forEach(function(ev){
    document.addEventListener(ev, touch, { passive: true, capture: true });
  });
  function activeNow(){
    if (document.visibilityState && document.visibilityState !== 'visible') return false;
    return lastTouch && (Date.now() - lastTouch) < 60000;
  }
  function startClock(){
    if (tickTimer) return;
    if (!(window.__rmAuthSignedIn && window.__rmAuthSignedIn())) return;
    tickTimer = setInterval(function(){ if (activeNow()) actMs += 15000; }, 15000);
    flushTimer = setInterval(function(){
      if (actMs < 10000) return;
      var send = actMs; actMs = 0;
      req('lbTick', { ms: send }).catch(function(){ actMs += send; });
    }, 60000);
  }
  if (document.readyState !== 'loading') startClock(); else document.addEventListener('DOMContentLoaded', startClock);

  /* البوابة: لوحة المتسابقين تظهر فقط لحساب مسجّل دخول (جوجل أو بريد عادي). غير المسجّل لا يرى الزر. */
  function gate(){
    try{
      var on = !(window.__rmLocked && window.__rmLocked('lb'));
      var els = document.querySelectorAll('[data-go="lb"]');
      for (var i = 0; i < els.length; i++) {
        var b = els[i];
        if (on) { b.removeAttribute('hidden'); b.style.display = ''; }
        else { b.setAttribute('hidden', ''); b.style.display = 'none'; }
        var wrap = b.parentElement;
        if (wrap && wrap.classList && wrap.classList.contains('gl')) {
          var any = wrap.querySelector('[data-go]:not([hidden])');
          var head = wrap.previousElementSibling;
          if (head && head.classList && head.classList.contains('gh')) head.style.display = any ? '' : 'none';
          wrap.style.display = any ? '' : 'none';
        }
      }
    }catch(e){}
  }
  setInterval(gate, 1500);
  if (document.readyState !== 'loading') setTimeout(gate, 300); else document.addEventListener('DOMContentLoaded', function(){ setTimeout(gate, 300); });

  /* الحد الأدنى للتفاعل الحقيقي: لا نقاط لشاشة مفتوحة من غير فعل. */
  var lastPage = 0, lastScreen = {}, listenStart = 0, listenAwarded = 0;
  function actPage(n){ var t = Date.now(); if (t - lastPage < 20000) return; lastPage = t; act('quran_page', n || 1); }
  function actListen(state){
    if (state === 'start') { listenStart = Date.now(); return; }
    if (state === 'stop') {
      var mins = (Date.now() - listenStart) / 60000;
      listenStart = 0;
      if (mins >= 1 && listenAwarded < 6) { listenAwarded++; act('listen', 1); }
    }
  }
  function actScreen(key){
    var t = Date.now(), k = String(key || 'app');
    if (lastScreen[k] && t - lastScreen[k] < 600000) return;
    lastScreen[k] = t; act('activity', 1);
  }
  document.addEventListener('click', function(ev){
    var el = ev.target && ev.target.closest ? ev.target.closest('[data-go]') : null;
    if (el) { actScreen(el.getAttribute('data-go')); return; }
    var tb = ev.target && ev.target.closest ? ev.target.closest('[data-tab],[data-p],[data-npc]') : null;
    if (tb) actScreen('nav');
  }, true);

  /* استماع: أي مشغّل صوت في التطبيق (تلاوة، راديو، تلفاز، المصحف) يبدأ/يتوقف */
  document.addEventListener('play', function(e){ try{ if(e.target&&e.target.tagName==='AUDIO') actListen('start'); }catch(x){} }, true);
  document.addEventListener('pause', function(e){ try{ if(e.target&&e.target.tagName==='AUDIO') actListen('stop'); }catch(x){} }, true);
  document.addEventListener('ended', function(e){ try{ if(e.target&&e.target.tagName==='AUDIO') actListen('stop'); }catch(x){} }, true);
  /* تقليب صفحة في المصحف: سحب أفقي داخل شاشة القراءة */
  (function(){
    var x0=null;
    document.addEventListener('touchstart', function(e){ try{ if(document.body.classList.contains('sub-pg')&&document.querySelector('#rd')) x0=e.touches[0].clientX; }catch(x){} }, {passive:true,capture:true});
    document.addEventListener('touchend', function(e){ try{ if(x0==null)return; var dx=Math.abs((e.changedTouches[0].clientX)-x0); x0=null; if(dx>60) actPage(1); }catch(x){} }, {passive:true,capture:true});
  })();

  window.RMLB = { page: page, act: act, reload: load, actPage: actPage, actListen: actListen, actScreen: actScreen };
})();
