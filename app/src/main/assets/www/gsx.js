/* ===== توسعة البحث الشامل: القراء + مساجد مصر + تلميحات ===== */
(function () {
  "use strict";
  var X = { mosques: null, reciters: null };
  function norm(s) {
    return String(s || "").toLowerCase()
      .replace(/[\u064B-\u065F\u0670\u0640\u06D6-\u06ED]/g, "")
      .replace(/[أإآٱ]/g, "ا").replace(/ى/g, "ي").replace(/ة/g, "ه")
      .replace(/ؤ/g, "و").replace(/ئ/g, "ي").replace(/\s+/g, " ").trim();
  }
  function esc(s) { return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) { return ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]; }); }
  function lev(a, b) {
    var m = a.length, n = b.length, prev = [], cur = [], i, j;
    for (j = 0; j <= n; j++) prev[j] = j;
    for (i = 1; i <= m; i++) {
      cur[0] = i;
      for (j = 1; j <= n; j++) cur[j] = Math.min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
      prev = cur.slice();
    }
    return prev[n];
  }
  function sim(q, t) {
    if (!q || !t) return 0;
    if (t.indexOf(q) > -1) return 1;
    var a = q.split(" "), b = t.split(" ");
    for (var i = 0; i < a.length; i++) for (var j = 0; j < b.length; j++) {
      var s = a[i], u = b[j], short = Math.min(s.length, u.length);
      if (short < 3) continue;                                   /* «ال» و«مسجد» ما يطابقوش لوحدهم */
      if ((u.indexOf(s) === 0 || s.indexOf(u) === 0) && short >= 4) return 0.85;
      if (Math.abs(s.length - u.length) <= 1 && lev(s, u) <= 1) return 0.7;
    }
    return 0;
  }
  function load() {
    if (!X.mosques) fetch("data/eg-mosques.json", { cache: "force-cache" }).then(function (r) { return r.json(); })
      .then(function (j) { X.mosques = j; }).catch(function () {});
    if (!X.reciters) fetch("data/reciters.json", { cache: "force-cache" }).then(function (r) { return r.json(); })
      .then(function (j) { X.reciters = (j && (j.reciters || j)) || null; }).catch(function () {});
  }
  if (document.readyState === "complete") load(); else window.addEventListener("load", load);

  function rows(list, q, mk, sub) {
    var hits = [];
    (list || []).forEach(function (x) {
      if (!x) return;
      var h = norm(x.n || x.t || ""), d = h.indexOf(q) > -1 ? 1 : sim(q, h);
      if (d >= 0.7) hits.push({ x: x, d: d });
    });
    hits.sort(function (a, b) { return b.d - a.d; });
    return hits;
  }

  window.__gsExtra = {
    norm: norm, sim: sim,
    groups: function (q, limit) {
      load();
      var out = [];
      var ms = rows((X.mosques && X.mosques.m || []).map(function (r) { return { n: r[0], g: (X.mosques.g[r[3]] || ""), la: r[1], lo: r[2] }; }), q);
      if (ms.length) out.push({ n: ms.length, h: '<div class="xq-gh">المساجد <span class="gq-n">' + ms.length + '</span></div>' + ms.slice(0, limit).map(function (h) {
        return '<button class="gr gq-r" type="button" data-gs-mq="' + esc(h.x.n) + '"><span class="gq-t"><b>' + esc(h.x.n) + '</b><small>' + esc(h.x.g) + '</small></span><span class="chev"></span></button>';
      }).join("") });
      var rs = rows((X.reciters || []).map(function (r) { return { n: r && r.name, id: r && r.id }; }), q);
      if (rs.length) out.push({ n: rs.length, h: '<div class="xq-gh">القراء <span class="gq-n">' + rs.length + '</span></div>' + rs.slice(0, limit).map(function (h) {
        return '<button class="gr gq-r" type="button" data-go="tilawa"><span class="gq-t"><b>' + esc(h.x.n) + '</b><small>روضة التلاوة</small></span><span class="chev"></span></button>';
      }).join("") });
      return out;
    },
    suggest: function (q, limit) {
      var I = (window.__gsExtra && X) || X, out = [];
      function push(list, label, mk) {
        var hs = rows(list, q);
        hs.slice(0, 4).forEach(function (h) { out.push({ label: label, t: h.x.n, mk: mk(h.x), d: h.d }); });
      }
      push((X.mosques && X.mosques.m || []).map(function (r) { return { n: r[0], g: (X.mosques.g[r[3]] || "") }; }), "مسجد", function (x) { return 'data-gs-mq="' + esc(x.n) + '"'; });
      push((X.reciters || []).map(function (r) { return { n: r && r.name }; }), "قارئ", function () { return 'data-go="tilawa"'; });
      out.sort(function (a, b) { return b.d - a.d; });
      return out.slice(0, limit || 6);
    }
  };
})();
