/* ===== ركن الأطفال (رفيق المسلم) =====
 * صفحة تعمل بلا إنترنت، بلا روابط خارجية ولا إعلانات، ولا تُربَط بالدردشة أو الحساب.
 * المحتوى في kids-data.js (يُولَّد بواسطة gen/kids_build.py) ولكل عنصر فيه مصدره.
 * التقدّم (القصص المقروءة، الحفظ، الشارات) يُحفظ محليًا في مفتاح مستقل rm_kids_v1،
 * ولا يمرّ على save()/المزامنة الخاصة بالتطبيق.
 */
(function () {
"use strict";

var D = window.RMKIDS_DATA;
if (!D) {
  window.RMKIDS = {
    page: function () { return '<h1>ركن الأطفال</h1><div class="card">تعذّر تحميل المحتوى.</div>'; },
    mount: function () {}, leave: function () {}
  };
  return;
}

var KEY = "rm_kids_v1";
var THEMES = [["warm", "هادئ دافئ"], ["mint", "أخضر هادئ"], ["night", "ليلي"]];
var SLOTS = [5, 10, 15, 20, 30, 45];
var REP = 3;          // عدد مرات التكرار لكل آية/حديث
var ROUND = 8;        // أسئلة كل جولة

/* ---------- الحفظ المحلي ---------- */
function norm(r) {
  if (!r || typeof r !== "object") r = {};
  if ([1, 2, 3].indexOf(r.fs) < 0) r.fs = 2;
  if (!THEMES.some(function (t) { return t[0] === r.th; })) r.th = "warm";
  ["read", "learn", "rep", "duas"].forEach(function (k) { if (!r[k] || typeof r[k] !== "object") r[k] = {}; });
  if (!r.q || typeof r.q !== "object") r.q = {};
  r.q.best = +r.q.best || 0; r.q.plays = +r.q.plays || 0; r.q.perfect = +r.q.perfect || 0;
  return r;
}
var P;
try { P = norm(JSON.parse(localStorage.getItem(KEY) || "null")); } catch (e) { P = norm(null); }
function store() { try { localStorage.setItem(KEY, JSON.stringify(P)); } catch (e) {} }

/* ---------- أيقونات خطية موحّدة (بدل الإيموجي) ---------- */
var SV = {
  book: '<path d="M12 6.5C10.5 5 8 4.5 4.5 4.8v13c3.5-.3 6 .2 7.5 1.7 1.5-1.5 4-2 7.5-1.7v-13C16 4.5 13.5 5 12 6.5z"/><path d="M12 6.5v13"/>',
  moon: '<path d="M20 14.6A8.5 8.5 0 0 1 9.4 4a8.5 8.5 0 1 0 10.6 10.6z"/><path d="M17.5 3.5v3M16 5h3"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6 7 7M17 17l1.4 1.4M5.6 18.4 7 17M17 7l1.4-1.4"/>',
  star: '<path d="M12 3.6l2.5 5.2 5.7.8-4.1 4 1 5.7-5.1-2.7-5.1 2.7 1-5.7-4.1-4 5.7-.8z"/>',
  heart: '<path d="M12 20s-7.5-4.6-7.5-10A4.3 4.3 0 0 1 12 7.3 4.3 4.3 0 0 1 19.5 10c0 5.4-7.5 10-7.5 10z"/>',
  dice: '<rect x="4" y="4" width="16" height="16" rx="4"/><circle cx="9" cy="9" r="1" fill="currentColor" stroke="none"/><circle cx="12" cy="12" r="1" fill="currentColor" stroke="none"/><circle cx="15" cy="15" r="1" fill="currentColor" stroke="none"/>',
  food: '<path d="M7 3v7M5 3v4.5a2 2 0 0 0 4 0V3M7 10v11M17 3c-2.2 1.8-2.7 5-2.7 8H17M17 11v10"/>',
  door: '<path d="M6 21V4.5L16 3v18M4 21h16M13 12h.01"/>',
  people: '<circle cx="9" cy="8" r="3"/><path d="M3.5 19c0-3 2.5-5 5.5-5s5.5 2 5.5 5"/><circle cx="17" cy="9" r="2.4"/><path d="M16 14c3 0 5 1.8 5 4.5"/>',
  leaf: '<path d="M5 19c0-8 5-13 14-14 0 9-5 14-13 14z"/><path d="M5 19l7-7"/>',
  medal: '<circle cx="12" cy="14" r="5.5"/><path d="M8.5 9.5 6.5 3.5h4l1.5 3 1.5-3h4l-2 6"/><path d="M12 11.8l.9 1.8 2 .3-1.4 1.4.3 2-1.8-.9-1.8.9.3-2L9.1 13.9l2-.3z"/>',
  sparks: '<path d="M10 4l1.6 4.4L16 10l-4.4 1.6L10 16l-1.6-4.4L4 10l4.4-1.6z"/><path d="M18 14l.8 2.2 2.2.8-2.2.8L18 20l-.8-2.2-2.2-.8 2.2-.8z"/>',
  target: '<circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="4.5"/><circle cx="12" cy="12" r=".8" fill="currentColor"/>',
  trophy: '<path d="M8 4h8v5a4 4 0 0 1-8 0z"/><path d="M8 6H5a3 3 0 0 0 3 4M16 6h3a3 3 0 0 1-3 4M12 13v4M8.5 20h7M10 17h4"/>',
  lock: '<rect x="5" y="11" width="14" height="9" rx="2.5"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
  hands: '<path d="M3.5 10.5c1.8-.4 3.6.3 4.8 1.8l3.7 3.5M20.5 10.5c-1.8-.4-3.6.3-4.8 1.8L12 15.8"/><path d="M5 18.5c3.2.6 5.4-.2 7-2.7 1.6 2.5 3.8 3.300 7 2.7"/><path d="M12 3.5v4M9.8 5.2 12 7.5l2.2-2.3"/>'
};
function ico(n, cls) { return '<svg class="kd-sv' + (cls ? " " + cls : "") + '" viewBox="0 0 24 24" aria-hidden="true">' + (SV[n] || SV.star) + '</svg>'; }
var CATI = { anb: "star", sira: "moon", sahb: "people", akhlaq: "heart" };
var DUAI = { sleep: "moon", wake: "sun", morning: "sun", food: "food", home: "door", quran: "book" };

/* ---------- أدوات ---------- */
function esc(s) {
  return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) {
    return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c];
  });
}
function nf(n) { try { return window.RMUI && RMUI.ad ? RMUI.ad(n) : String(n); } catch (e) { return String(n); } }
function say(t) { try { if (window.RMUI && RMUI.toast) RMUI.toast(t); } catch (e) {} }
function count(o) { var n = 0; for (var k in o) if (o[k]) n++; return n; }
function shuffle(a) {
  a = a.slice();
  for (var i = a.length - 1; i > 0; i--) { var j = Math.floor(Math.random() * (i + 1)); var t = a[i]; a[i] = a[j]; a[j] = t; }
  return a;
}
function minLabel(m) { return m <= 2 ? "دقيقتان" : nf(m) + " دقائق"; }

/* ---------- الشارات ---------- */
var BADGES = [
  { id: "r1", ic: "leaf", t: "قارئ صغير", d: "اقرأ قصة واحدة", ok: function () { return count(P.read) >= 1; } },
  { id: "r8", ic: "book", t: "راوي الحكايات", d: "اقرأ ٨ قصص", ok: function () { return count(P.read) >= 8; } },
  { id: "rall", ic: "medal", t: "ختمتُ القصص", d: "اقرأ كل القصص", ok: function () { return count(P.read) >= D.stories.length; } },
  { id: "l1", ic: "star", t: "حافظ صغير", d: "احفظ سورة كاملة", ok: function () { return count(P.learn) >= 1; } },
  { id: "l5", ic: "sparks", t: "حافظ ماهر", d: "احفظ ٥ سور", ok: function () { return count(P.learn) >= 5; } },
  { id: "d5", ic: "heart", t: "أحبّ الأذكار", d: "علّم ٥ أدعية بأنك حفظتها", ok: function () { return count(P.duas) >= 5; } },
  { id: "q3", ic: "target", t: "مجتهد", d: "العب ٣ جولات أسئلة", ok: function () { return P.q.plays >= 3; } },
  { id: "qp", ic: "trophy", t: "بطل الأسئلة", d: "أجب عن كل أسئلة جولة بشكل صحيح", ok: function () { return P.q.perfect >= 1; } }
];
function badgeSet() { var o = {}; BADGES.forEach(function (b) { o[b.id] = b.ok(); }); return o; }
function checkBadges(before) {
  var now = badgeSet();
  BADGES.forEach(function (b) { if (now[b.id] && !before[b.id]) say("شارة جديدة: " + b.t); });
}

/* ---------- مؤقّت النوم ---------- */
var T = { end: 0, iv: null, nat: false };
function slNative() { return !!(window.AndroidNative && window.AndroidNative.sleepSet); }
function remain() { return Math.max(0, Math.round((T.end - Date.now()) / 1000)); }
function mmss(s) { var m = Math.floor(s / 60), r = s % 60; return nf((m < 10 ? "0" : "") + m + ":" + (r < 10 ? "0" : "") + r); }
function slTick() {
  if (!T.end) return;
  var s = remain();
  var a = document.getElementById("kd-slt"), b = document.getElementById("kd-slt2");
  if (a) a.textContent = mmss(s);
  if (b) b.textContent = mmss(s);
  if (s <= 0) slFinish();
}
function slStart(min) {
  slStop(true);
  T.end = Date.now() + min * 60000;
  T.iv = setInterval(slTick, 1000);
  /* نشغّل مؤقّت النوم الجاهز في التطبيق أيضًا ليتوقف أي صوت يعمل (تلاوة/راديو) حتى لو أُطفئت الشاشة */
  if (slNative()) { try { window.AndroidNative.sleepSet(min, 15, false); T.nat = true; } catch (e) { T.nat = false; } }
  say("سيتوقف كل شيء بعد " + nf(min) + " دقيقة");
  draw(true);
}
function slStop(silent) {
  if (T.iv) { clearInterval(T.iv); T.iv = null; }
  if (T.nat && window.AndroidNative && window.AndroidNative.sleepCancel) { try { window.AndroidNative.sleepCancel(); } catch (e) {} }
  var was = T.end;
  T.end = 0; T.nat = false;
  if (was && !silent) { say("تم إلغاء المؤقّت"); draw(true); }
}
function slFinish() {
  if (T.iv) { clearInterval(T.iv); T.iv = null; }
  T.end = 0; T.nat = false;
  try { if (typeof window.slStopPage === "function") window.slStopPage(false); } catch (e) {}
  try { document.querySelectorAll("audio,video").forEach(function (a) { try { a.pause(); } catch (e) {} }); } catch (e) {}
  try { if (window.RMADK) window.RMADK.stop(); } catch (e) {}
  st.v = "menu"; st.sl = false;
  draw(false);
  if (document.querySelector(".kd-ov")) return;
  var o = document.createElement("div");
  o.className = "kd-ov";
  o.setAttribute("role", "dialog");
  o.setAttribute("aria-label", "انتهى وقت القراءة");
  o.innerHTML = '<div class="kd-ovb"><div class="kd-ovm">' + ico("moon") + '</div><h2>تصبح على خير</h2><p>انتهى وقت القراءة. نَم قرير العين.</p><button type="button" data-kd="ovx">إغلاق</button></div>';
  document.body.appendChild(o);
  setTimeout(function () { o.classList.add("on"); }, 30);
}

/* ---------- الحالة ---------- */
var st = { dopen: {}, v: "menu", id: null, tab: "s", sl: false, hide: false, rv: {}, rc: false, qz: null };

/* ---------- عناصر مشتركة ---------- */
function toolbar() {
  var fs = P.fs;
  return '<div class="kd-tb" role="toolbar" aria-label="وضع القراءة المريح">' +
    '<div class="kd-g"><button type="button" class="kd-ib" data-kd="fs-" aria-label="تصغير الخط"' + (fs <= 1 ? " disabled" : "") + '>أ−</button>' +
    '<button type="button" class="kd-ib" data-kd="fs+" aria-label="تكبير الخط"' + (fs >= 3 ? " disabled" : "") + '>أ+</button></div>' +
    '<div class="kd-g">' + THEMES.map(function (t) {
      return '<button type="button" class="kd-dot kd-d-' + t[0] + (P.th === t[0] ? " on" : "") + '" data-kd="th" data-k="' + t[0] + '" aria-label="' + t[1] + '" aria-pressed="' + (P.th === t[0]) + '"></button>';
    }).join("") + '</div>' +
    '<button type="button" class="kd-ib kd-mn' + (T.end ? " on" : "") + '" data-kd="sl" aria-label="مؤقّت النوم" aria-expanded="' + !!st.sl + '">' + ico("moon") + '<span id="kd-slt" class="kd-slt">' + (T.end ? mmss(remain()) : "") + '</span></button>' +
    '</div>' + (st.sl ? slPanel() : "");
}
function slPanel() {
  return '<div class="kd-sp"><b>مؤقّت النوم</b><p>تنطفئ القراءة ويتوقف الصوت بعد:</p><div class="kd-ch">' +
    SLOTS.map(function (m) { return '<button type="button" class="kd-chip" data-kd="slset" data-k="' + m + '">' + nf(m) + ' د</button>'; }).join("") + '</div>' +
    (T.end ? '<div class="kd-run"><span>المتبقّي: <b id="kd-slt2">' + mmss(remain()) + '</b></span><button type="button" class="kd-chip" data-kd="slx">إلغاء المؤقّت</button></div>' : "") + '</div>';
}
function backBar(label, to) {
  return '<button type="button" class="kd-back" data-kd="' + (to || "menu") + '"><span aria-hidden="true">›</span> ' + esc(label || "ركن الأطفال") + '</button>';
}
function srcBox(s) { return '<div class="kd-src"><b>المصدر</b>' + esc(s) + '</div>'; }

/* ---------- القائمة ---------- */
function tiles() {
  var T2 = [
    ["stories", "book", "قصص قبل النوم", nf(D.stories.filter(function (s) { return s.cat !== "akhlaq"; }).length) + " قصة من القرآن والسيرة", "c1"],
    ["duas", "hands", "أدعية وأذكار الطفل", "النوم والأكل والخروج والصباح", "c2"],
    ["memo", "star", "حفظ بسيط", "قصار السور وأحاديث قصيرة", "c3"],
    ["akhlaq", "heart", "أخلاق وآداب", "الصدق وبرّ الوالدين والسلام", "c4"],
    ["quiz", "dice", "ألعاب وأسئلة", "اختر الإجابة الصحيحة واجمع الشارات", "c5"]
  ];
  return '<div class="kd-grid">' + T2.map(function (x) {
    return '<button type="button" class="kd-tile ' + x[4] + '" data-kd="' + x[0] + '"><span class="kd-ti">' + ico(x[1]) + '</span><b>' + x[2] + '</b><small>' + x[3] + '</small></button>';
  }).join("") + '</div>';
}
function badgesCard() {
  var set = badgeSet();
  return '<div class="kd-card"><h3 class="kd-h">شاراتي</h3><div class="kd-bd">' + BADGES.map(function (b) {
    return '<div class="kd-b' + (set[b.id] ? " on" : "") + '"><span class="kd-bi">' + ico(set[b.id] ? b.ic : "lock") + '</span><b>' + b.t + '</b><small>' + b.d + '</small></div>';
  }).join("") + '</div></div>';
}
function vMenu() {
  return '<div class="kd-hero"><div class="kd-hm">' + ico("moon") + '</div><div><b>أهلًا بك يا صغيري</b><p>اختر ما تحبّ، وإن أحببت فاقرأ مع أمّك أو أبيك.</p></div></div>' +
    tiles() + badgesCard() +
    '<div class="kd-note">كل ما في هذه الصفحة بلا إنترنت وبلا إعلانات، وتقدّمك محفوظ على هذا الجهاز فقط.</div>';
}

/* ---------- القصص ---------- */
function storyCard(s) {
  var rd = P.read[s.id];
  return '<button type="button" class="kd-sc' + (rd ? " rd" : "") + '" data-kd="story" data-k="' + s.id + '"><span class="kd-si">' + ico(CATI[s.cat]) + '</span>' +
    '<span class="kd-st"><b>' + esc(s.title) + '</b><small>' + esc(s.sub) + ' · ' + minLabel(s.min) + '</small></span>' +
    (rd ? '<span class="kd-ck" aria-label="تمت قراءتها">✓</span>' : '') + '</button>';
}
function vStories() {
  var out = backBar() + '<h2 class="kd-t">قصص قبل النوم</h2><p class="kd-lead">قصص قصيرة وبسيطة من القرآن الكريم والسيرة النبوية الصحيحة، ولكل قصة مصدرها.</p>';
  D.cats.forEach(function (c) {
    var L = D.stories.filter(function (s) { return s.cat === c.id; });
    if (!L.length) return;
    out += '<h3 class="kd-h">' + esc(c.title) + '</h3>' + L.map(storyCard).join("");
  });
  return out;
}
function vAkhlaq() {
  var L = D.stories.filter(function (s) { return s.cat === "akhlaq"; });
  return backBar() + '<h2 class="kd-t">أخلاق وآداب</h2><p class="kd-lead">الصدق وبرّ الوالدين والسلام وآداب الطعام، في قصص قصيرة صحيحة النقل.</p>' + L.map(storyCard).join("");
}
function storyIdx(id) { for (var i = 0; i < D.stories.length; i++) if (D.stories[i].id === id) return i; return -1; }
function vStory() {
  var i = storyIdx(st.id);
  if (i < 0) { st.v = "stories"; return vStories(); }
  var s = D.stories[i], rd = !!P.read[s.id];
  var from = s.cat === "akhlaq" ? "akhlaq" : "stories";
  var prev = D.stories[i - 1], next = D.stories[i + 1];
  return backBar(from === "akhlaq" ? "أخلاق وآداب" : "قصص قبل النوم", from) +
    '<div class="kd-sh"><span class="kd-sbig">' + ico(CATI[s.cat]) + '</span><h2 class="kd-t">' + esc(s.title) + '</h2><small>' + esc(s.sub) + ' · ' + minLabel(s.min) + '</small></div>' +
    '<article class="kd-read">' + s.p.map(function (p) { return '<p>' + esc(p) + '</p>'; }).join("") + '</article>' +
    (s.ayat.length ? '<div class="kd-aya"><h3 class="kd-h">من القرآن الكريم</h3>' + s.ayat.map(function (a) {
      return '<p class="kd-q">﴿ ' + esc(a.text) + ' ﴾</p><small class="kd-ref">' + esc(a.ref) + '</small>';
    }).join("") + '</div>' : '') +
    '<div class="kd-les"><b>ماذا تعلّمنا؟</b><p>' + esc(s.lesson) + '</p></div>' +
    srcBox(s.src) +
    '<button type="button" class="kd-btn' + (rd ? " done" : "") + '" data-kd="done" data-k="' + s.id + '"' + (rd ? " disabled" : "") + '>' + (rd ? "✓ أحسنتَ، قرأتَ القصة" : "أنهيتُ القصة") + '</button>' +
    '<div class="kd-nav">' +
      (prev ? '<button type="button" class="kd-chip" data-kd="story" data-k="' + prev.id + '">‹ ' + esc(prev.title) + '</button>' : '<span></span>') +
      (next ? '<button type="button" class="kd-chip" data-kd="story" data-k="' + next.id + '">' + esc(next.title) + ' ›</button>' : '<span></span>') +
    '</div>';
}

/* ---------- الأدعية والأذكار ---------- */
function listenIco() { return '<svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M8 5.5v13a1 1 0 0 0 1.5.9l10-6.5a1 1 0 0 0 0-1.8l-10-6.5A1 1 0 0 0 8 5.5z"/></svg>'; }
function duaText(id) { var t = ""; D.duas.forEach(function (g) { g.items.forEach(function (d) { if (d.id === id) t = d.text; }); }); return t; }
function duaCard(d) {
  var got = !!P.duas[d.id];
  return '<div class="kd-dua' + (got ? " got" : "") + '" data-adk-card="kd:' + esc(d.id) + '"><b class="kd-dt">' + esc(d.title) + '</b>' +
    '<p class="kd-q">' + esc(d.text) + '</p>' +
    '<div class="kd-when">' + esc(d.when) + '</div>' +
    '<div class="adk-st" aria-live="polite"><span class="adk-eq" aria-hidden="true"><i></i><i></i><i></i><i></i></span><span class="adk-stt">يُقرأ الآن</span></div>' +
    '<div class="kd-row"><small class="kd-ref">' + esc(d.src) + '</small>' +
    '<button type="button" class="kd-chip adk-b kd-lis" data-kd="listen" data-k="' + esc(d.id) + '" data-s="" aria-label="استماع">' + listenIco() + '<span>استماع</span></button>' +
    '<button type="button" class="kd-chip' + (got ? " on" : "") + '" data-kd="dua" data-k="' + d.id + '" aria-pressed="' + got + '">' + (got ? "✓ حفظتُه" : "حفظتُه؟") + '</button></div></div>';
}
function vDuas() {
  return backBar() + '<h2 class="kd-t">أدعية وأذكار الطفل</h2><p class="kd-lead">كلمات قصيرة وسهلة نقولها في يومنا. وتحت كل واحدة مصدرها.</p>' +
    D.duas.map(function (g, i) {
      var op = st.dopen[g.id] === undefined ? i === 0 : st.dopen[g.id];
      return '<details class="kd-det" data-g="' + esc(g.id) + '"' + (op ? " open" : "") + '><summary><span class="kd-gi">' + ico(DUAI[g.id]) + '</span> ' + esc(g.title) + '<i aria-hidden="true"></i></summary>' + g.items.map(duaCard).join("") + '</details>';
    }).join("");
}

/* ---------- حفظ بسيط ---------- */
function dots(n) { var s = ""; for (var i = 0; i < REP; i++) s += '<i class="' + (i < n ? "on" : "") + '"></i>'; return '<span class="kd-dots" aria-label="كرّرتها ' + nf(Math.min(n, REP)) + ' من ' + nf(REP) + '">' + s + '</span>'; }
function firstWord(t) { return t.split(" ")[0] + " …"; }
function memoRow(key, text, extra) {
  var n = P.rep[key] || 0, done = n >= REP;
  var shown = !st.hide || st.rv[key];
  return '<div class="kd-ay' + (done ? " done" : "") + '" data-adk-card="kd:' + key + '"><p class="kd-q' + (shown ? "" : " hid") + '"' + (shown ? "" : ' data-kd="rv" data-k="' + key + '" role="button" tabindex="0"') + '>' + esc(shown ? text : firstWord(text)) + '</p>' +
    (extra || "") +
    '<div class="adk-st" aria-live="polite"><span class="adk-eq" aria-hidden="true"><i></i><i></i><i></i><i></i></span><span class="adk-stt">يُقرأ الآن</span></div>' +
    '<button type="button" class="kd-chip adk-b kd-lis" data-kd="listen" data-k="' + key + '" data-s="" aria-label="استماع">' + listenIco() + '<span>استماع</span></button>' +
    '<div class="kd-rp">' + dots(n) + '<button type="button" class="kd-chip' + (done ? " on" : "") + '" data-kd="rep" data-k="' + key + '">' + (done ? "✓ أتقنتها" : "كرّرتُها") + '</button></div></div>';
}
function surahDone(sr) { for (var i = 0; i < sr.verses.length; i++) if ((P.rep[sr.id + ":" + i] || 0) < REP) return false; return true; }
function vMemo() {
  var sTab = st.tab === "s";
  var out = backBar() + '<h2 class="kd-t">حفظ بسيط</h2><p class="kd-lead">اقرأ الآية بصوتك ثلاث مرات، ثم اضغط «كرّرتُها». اقرأ مع أمك أو أبيك.</p>' +
    '<div class="kd-tabs" role="tablist"><button type="button" role="tab" class="kd-chip' + (sTab ? " on" : "") + '" data-kd="tab" data-k="s" aria-selected="' + sTab + '">قصار السور</button>' +
    '<button type="button" role="tab" class="kd-chip' + (sTab ? "" : " on") + '" data-kd="tab" data-k="h" aria-selected="' + !sTab + '">أحاديث قصيرة</button></div>';
  if (sTab) {
    out += D.memo.surahs.map(function (sr) {
      var dn = P.learn[sr.id];
      return '<button type="button" class="kd-sc' + (dn ? " rd" : "") + '" data-kd="surah" data-k="' + sr.id + '"><span class="kd-si">' + ico(dn ? "star" : "book") + '</span>' +
        '<span class="kd-st"><b>سورة ' + esc(sr.name) + '</b><small>' + nf(sr.verses.length) + ' آيات</small></span>' + (dn ? '<span class="kd-ck">✓</span>' : '') + '</button>';
    }).join("");
  } else {
    out += '<div class="kd-hide"><button type="button" class="kd-chip' + (st.hide ? " on" : "") + '" data-kd="hide" aria-pressed="' + !!st.hide + '">غطِّ النص للتجربة</button></div>' +
      D.memo.hadiths.map(function (h, i) {
        return memoRow("h" + i, h.text, '<small class="kd-ref">' + esc(h.narrator) + ' · ' + esc(h.src) + ' · ' + esc(h.grade) + (h.part ? " · جزء من الحديث" : "") + '</small>');
      }).join("");
  }
  return out;
}
function vSurah() {
  var sr = null;
  D.memo.surahs.forEach(function (x) { if (x.id === st.id) sr = x; });
  if (!sr) { st.v = "memo"; return vMemo(); }
  var dn = surahDone(sr);
  return backBar("حفظ بسيط", "memo") + '<h2 class="kd-t">سورة ' + esc(sr.name) + '</h2>' +
    (dn ? '<div class="kd-les"><b>ما شاء الله!</b><p>أتقنتَ هذه السورة. راجعها كل يوم قليلًا.</p></div>' : '') +
    '<div class="kd-hide"><button type="button" class="kd-chip' + (st.hide ? " on" : "") + '" data-kd="hide" aria-pressed="' + !!st.hide + '">غطِّ الآيات للتجربة</button></div>' +
    sr.verses.map(function (t, i) { return memoRow(sr.id + ":" + i, t); }).join("") +
    srcBox("القرآن الكريم، سورة " + sr.name + " (نص المصحف في التطبيق).") +
    '<button type="button" class="kd-btn ghost" data-kd="reset" data-k="' + sr.id + '">' + (st.rc === sr.id ? "اضغط مرة أخرى للتأكيد" : "ابدأ من جديد") + '</button>';
}

/* ---------- ألعاب وأسئلة ---------- */
function vQuizIntro() {
  return backBar() + '<h2 class="kd-t">ألعاب وأسئلة</h2><p class="kd-lead">اختر الإجابة الصحيحة. كل جولة ' + nf(ROUND) + ' أسئلة من القصص والأذكار، ولا يوجد وقت محدّد.</p>' +
    '<div class="kd-card kd-center"><div class="kd-big">' + ico("dice") + '</div><p>أفضل نتيجة: <b>' + nf(P.q.best) + '</b> من ' + nf(ROUND) + ' · الجولات: <b>' + nf(P.q.plays) + '</b></p>' +
    '<button type="button" class="kd-btn" data-kd="qstart">ابدأ اللعب</button></div>' + badgesCard();
}
function vQuiz() {
  var z = st.qz;
  if (!z) return vQuizIntro();
  if (z.i >= z.list.length) return vQuizEnd();
  var q = z.list[z.i];
  var letters = z.opts.map(function (oi, k) {
    var cls = "kd-op";
    if (z.ans !== null) { if (oi === q.a) cls += " ok"; else if (k === z.ans) cls += " no"; }
    return '<button type="button" class="' + cls + '" data-kd="ans" data-k="' + k + '"' + (z.ans !== null ? " disabled" : "") + '>' + esc(q.o[oi]) + '</button>';
  }).join("");
  var fb = "";
  if (z.ans !== null) {
    var okk = z.opts[z.ans] === q.a;
    fb = '<div class="kd-fb ' + (okk ? "ok" : "no") + '"><b>' + (okk ? "أحسنت!" : "لا بأس، تعلّمنا شيئًا جديدًا") + '</b><p>' + esc(q.w) + '</p>' +
      '<button type="button" class="kd-btn" data-kd="qnext">' + (z.i + 1 >= z.list.length ? "عرض النتيجة" : "السؤال التالي") + '</button></div>';
  }
  return '<div class="kd-qp"><span>سؤال ' + nf(z.i + 1) + ' من ' + nf(z.list.length) + '</span><span class="kd-sc2">' + ico("star") + ' ' + nf(z.score) + '</span></div>' +
    '<div class="kd-bar" aria-hidden="true"><i style="width:' + Math.round(z.i / z.list.length * 100) + '%"></i></div>' +
    '<h2 class="kd-qq">' + esc(q.q) + '</h2><div class="kd-ops">' + letters + '</div>' + fb;
}
function vQuizEnd() {
  var z = st.qz, n = z.list.length, pct = z.score / n;
  var stars = pct >= 0.9 ? 3 : pct >= 0.6 ? 2 : pct > 0 ? 1 : 0;
  var msg = pct === 1 ? "ما شاء الله! أجبتَ عن كل الأسئلة بشكل صحيح." : pct >= 0.6 ? "أحسنتَ! أنت تتقدّم بسرعة." : "بداية جميلة. اقرأ القصص ثم جرّب مرة أخرى.";
  var s = ""; for (var i = 0; i < 3; i++) s += '<span class="' + (i < stars ? "on" : "") + '">★</span>';
  return '<div class="kd-card kd-center"><div class="kd-stars" aria-label="' + nf(stars) + ' من ٣ نجوم">' + s + '</div><h2 class="kd-t">' + nf(z.score) + ' من ' + nf(n) + '</h2><p>' + msg + '</p>' +
    '<button type="button" class="kd-btn" data-kd="qstart">العب مرة أخرى</button><button type="button" class="kd-btn ghost" data-kd="qexit">رجوع</button></div>' + badgesCard();
}
function newRound() {
  var list = shuffle(D.quiz).slice(0, ROUND);
  st.qz = { list: list, i: 0, score: 0, ans: null, opts: shuffle([0, 1, 2]) };
}

/* ---------- الصفحة ---------- */
function body() {
  switch (st.v) {
    case "stories": return vStories();
    case "story": return vStory();
    case "akhlaq": return vAkhlaq();
    case "duas": return vDuas();
    case "memo": return vMemo();
    case "surah": return vSurah();
    case "quiz": return vQuiz();
    default: return vMenu();
  }
}
function page() {
  return '<h1>ركن الأطفال</h1><div class="kd kd-th-' + P.th + ' kd-fs' + P.fs + '" id="kd">' + toolbar() + '<div class="kd-body">' + body() + '</div></div>';
}
function draw(keepScroll) {
  var v = document.getElementById("view");
  if (!v || !v.querySelector(".kd")) return;
  var sc = v.scrollTop, back = v.querySelector(".bkb");
  v.innerHTML = page();
  if (back) v.insertAdjacentElement("afterbegin", back);
  v.scrollTop = keepScroll ? sc : 0;
  try { if (window.RMADK) window.RMADK.apply(); } catch (e) {}
}

/* ---------- الأحداث ---------- */
document.addEventListener("click", function (e) {
  var t = e.target && e.target.closest ? e.target.closest("[data-kd]") : null;
  if (!t) return;
  var a = t.getAttribute("data-kd"), k = t.getAttribute("data-k");
  var ov = document.querySelector(".kd-ov");
  if (a === "ovx") { if (ov && ov.parentNode) ov.parentNode.removeChild(ov); return; }
  var v = document.getElementById("view");
  if (!v || !v.querySelector(".kd")) return;
  var keep = false;
  switch (a) {
    case "listen":
      try {
        if (!window.RMADK) return;
        var vm = /^(\d+):(\d+)$/.exec(k), hm = /^h(\d+)$/.exec(k);
        if (vm) { /* آية: بصوت القارئ المختار في التطبيق */
          var vs = null; D.memo.surahs.forEach(function (x) { if (x.id === +vm[1]) vs = x; });
          if (vs) window.RMADK.toggle("kd:" + k, vs.verses[+vm[2]], [vm[1] + ":" + (+vm[2] + 1)]);
        } else if (hm) window.RMADK.toggle("kd:" + k, D.memo.hadiths[+hm[1]].text);
        else window.RMADK.toggle("kd:" + k, duaText(k));
      } catch (e) {}
      return;
    case "menu": st.v = "menu"; st.qz = null; break;
    case "stories": case "duas": case "memo": case "akhlaq": st.v = a; st.rc = false; break;
    case "quiz": st.v = "quiz"; st.qz = null; break;
    case "story": st.v = "story"; st.id = k; break;
    case "surah": st.v = "surah"; st.id = +k; st.rc = false; break;
    case "tab": st.tab = k; keep = true; break;
    case "hide": st.hide = !st.hide; st.rv = {}; keep = true; break;
    case "rv": st.rv[k] = true; keep = true; break;
    case "fs-": P.fs = Math.max(1, P.fs - 1); store(); keep = true; break;
    case "fs+": P.fs = Math.min(3, P.fs + 1); store(); keep = true; break;
    case "th": P.th = k; store(); keep = true; break;
    case "sl": st.sl = !st.sl; keep = true; break;
    case "slset": slStart(+k); return;
    case "slx": slStop(false); return;
    case "done":
      if (!P.read[k]) { var b0 = badgeSet(); P.read[k] = 1; store(); say("أحسنت!"); checkBadges(b0); }
      keep = true; break;
    case "dua":
      var b1 = badgeSet();
      if (P.duas[k]) delete P.duas[k]; else P.duas[k] = 1;
      store(); checkBadges(b1); keep = true; break;
    case "rep":
      var b2 = badgeSet();
      P.rep[k] = Math.min(REP, (P.rep[k] || 0) + 1);
      var m = /^(\d+):/.exec(k);
      if (m) {
        D.memo.surahs.forEach(function (sr) { if (String(sr.id) === m[1] && surahDone(sr)) P.learn[sr.id] = 1; });
      }
      store(); checkBadges(b2); keep = true; break;
    case "reset":
      if (st.rc !== +k) { st.rc = +k; keep = true; break; }
      D.memo.surahs.forEach(function (sr) {
        if (sr.id === +k) { sr.verses.forEach(function (_, i) { delete P.rep[sr.id + ":" + i]; }); delete P.learn[sr.id]; }
      });
      store(); st.rc = false; st.rv = {}; keep = true; break;
    case "qstart": newRound(); st.v = "quiz"; break;
    case "qexit": st.qz = null; st.v = "menu"; break;
    case "ans":
      var z = st.qz;
      if (!z || z.ans !== null) return;
      z.ans = +k;
      if (z.opts[z.ans] === z.list[z.i].a) z.score++;
      keep = true; break;
    case "qnext":
      var zz = st.qz;
      if (!zz) return;
      zz.i++; zz.ans = null; zz.opts = shuffle([0, 1, 2]);
      if (zz.i >= zz.list.length) {
        var b3 = badgeSet();
        P.q.plays++; if (zz.score > P.q.best) P.q.best = zz.score; if (zz.score === zz.list.length) P.q.perfect++;
        store(); checkBadges(b3);
      }
      break;
    default: return;
  }
  draw(keep);
});
/* حالة فتح/طيّ مجموعات الأدعية تُحفظ، فلا تنطوي المجموعة عند الضغط على «حفظتُه؟» وإعادة الرسم */
document.addEventListener("toggle", function (e) {
  var d = e.target;
  if (d && d.classList && d.classList.contains("kd-det")) st.dopen[d.getAttribute("data-g")] = d.open;
}, true);
document.addEventListener("keydown", function (e) {
  if ((e.key === "Enter" || e.key === " ") && e.target && e.target.getAttribute && e.target.getAttribute("data-kd") === "rv") { e.preventDefault(); e.target.click(); }
});

/* ---------- ربط الصفحة بالتطبيق ---------- */
function mount() { if (T.end && !T.iv) T.iv = setInterval(slTick, 1000); slTick(); }
function leave() { try { if (window.RMADK) window.RMADK.stop(); } catch (e) {} st.dopen = {}; st.v = "menu"; st.qz = null; st.sl = false; st.rc = false; st.rv = {}; st.hide = false; }

window.RMKIDS = { page: page, mount: mount, leave: leave, data: D };
})();
