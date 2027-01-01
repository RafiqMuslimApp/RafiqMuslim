/* ===== دليل مساجد مصر — قائمة مدمجة (OpenStreetMap) + بحث وفلتر بالمحافظة =====
   البيانات: data/eg-mosques.json — أسماء المساجد المسجّلة في OpenStreetMap داخل مصر،
   مع الإحداثيات والمحافظة. تُحمَّل مرة واحدة وتُحفظ في الذاكرة. */
(function () {
  "use strict";
  var D = null, LOAD = null, Q = "", G = -1, ROOT = null, SHOWN = 60;

  function el(t, c) { var e = document.createElement(t); if (c) e.className = c; return e; }
  function esc(s) { return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) { return ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]; }); }
  function norm(s) {
    return String(s || "").toLowerCase()
      .replace(/[\u064B-\u065F\u0670\u0640]/g, "")
      .replace(/[أإآٱ]/g, "ا").replace(/ى/g, "ي").replace(/ة/g, "ه")
      .replace(/ؤ/g, "و").replace(/ئ/g, "ي").replace(/\s+/g, " ").trim();
  }
  function dist(a, b) {
    var R = 6371, dLat = (b[0] - a[0]) * Math.PI / 180, dLon = (b[1] - a[1]) * Math.PI / 180;
    var x = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(a[0] * Math.PI / 180) * Math.cos(b[0] * Math.PI / 180) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
    return 2 * R * Math.asin(Math.min(1, Math.sqrt(x)));
  }
  function myPos() {
    try { if (window.MQ && MQ.pos && MQ.pos.lat) return [MQ.pos.lat, MQ.pos.lng]; } catch (e) {}
    try { var c = window.S && S.city; if (c && c.lat && c.lng) return [c.lat, c.lng]; } catch (e) {}
    return null;
  }
  function load() {
    if (D) return Promise.resolve(D);
    if (LOAD) return LOAD;
    LOAD = fetch("data/eg-mosques.json", { cache: "force-cache" })
      .then(function (r) { if (!r.ok) throw 0; return r.json(); })
      .then(function (j) { D = j; return D; })
      .catch(function () { LOAD = null; throw 0; });
    return LOAD;
  }

  function results() {
    if (!D) return [];
    var q = norm(Q), p = myPos(), out = [];
    for (var i = 0; i < D.m.length; i++) {
      var r = D.m[i];
      if (G >= 0 && r[3] !== G) continue;
      if (q && norm(r[0]).indexOf(q) < 0 && norm(r[4] || "").indexOf(q) < 0) continue;
      out.push(r);
    }
    if (p) {
      out = out.map(function (r) { return { r: r, d: dist(p, [r[1], r[2]]) }; })
        .sort(function (a, b) { return a.d - b.d; })
        .map(function (x) { x.r._d = x.d; return x.r; });
    }
    return out;
  }

  function render() {
    if (!ROOT) return;
    var list = ROOT.querySelector(".mqd-list");
    var cnt = ROOT.querySelector(".mqd-count");
    if (!D) { list.innerHTML = '<p class="mqd-note">جارٍ التحميل…</p>'; return; }
    var rs = results();
    if (cnt) cnt.textContent = rs.length + " مسجد";
    if (!rs.length) { list.innerHTML = '<p class="mqd-note">مفيش نتايج. جرّب اسم تاني أو اختار «كل المحافظات».</p>'; return; }
    var p = myPos(), html = "", n = Math.min(SHOWN, rs.length);
    for (var i = 0; i < n; i++) {
      var r = rs[i], g = D.g[r[3]] || "";
      var d = (p && r._d != null) ? (r._d < 1 ? Math.round(r._d * 1000) + " م" : (Math.round(r._d * 10) / 10) + " كم") : "";
      var dis = r[4] ? esc(r[4]) : "";
      html += '<div class="mqd-row"><span class="mqd-ic"><svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M4 20v-6.2c0-1.6 1.2-2.6 2.6-3.2.5-.2.9-.7.9-1.3V8"/><path d="M20 20v-6.2c0-1.6-1.2-2.6-2.6-3.2-.5-.2-.9-.7-.9-1.3V8"/><path d="M12 4.2c1.7 1.3 2.6 2.9 2.6 4.6 0 .9-.3 1.6-.8 2.2h-3.6c-.5-.6-.8-1.3-.8-2.2 0-1.7.9-3.3 2.6-4.6z"/><path d="M9.6 20v-3.4a2.4 2.4 0 0 1 4.8 0V20"/><path d="M3 20h18"/></svg></span><span class="mqd-t"><b>' + esc(r[0]) + "</b><i>" + esc(g) + (dis ? " · " + dis : "") + (d ? " · " + d : "") + "</i></span>" +
        '<a class="mqd-map" href="https://www.openstreetmap.org/?mlat=' + r[1] + "&mlon=" + r[2] + "#map=17/" + r[1] + "/" + r[2] + '" target="_blank" rel="noopener noreferrer">الخريطة</a></div>';
    }
    if (rs.length > n) html += '<button type="button" class="mqd-more">اعرض المزيد (' + (rs.length - n) + ")</button>";
    list.innerHTML = html;
    var more = list.querySelector(".mqd-more");
    if (more) more.onclick = function () { SHOWN += 120; render(); };
  }

  function chips() {
    var box = ROOT.querySelector(".mqd-chips");
    var html = '<button type="button" class="mqd-chip on" data-g="-1">كل المحافظات</button>';
    if (D) for (var i = 0; i < D.g.length; i++) {
      var n = 0;
      for (var k = 0; k < D.m.length; k++) if (D.m[k][3] === i) { n = 1; break; }
      if (n) html += '<button type="button" class="mqd-chip" data-g="' + i + '">' + esc(D.g[i]) + "</button>";
    }
    box.innerHTML = html;
    box.onclick = function (e) {
      var b = e.target.closest("[data-g]"); if (!b) return;
      G = +b.getAttribute("data-g"); SHOWN = 60;
      [].forEach.call(box.querySelectorAll(".mqd-chip"), function (c) { c.classList.toggle("on", c === b); });
      render();
    };
  }

  function open() {
    if (ROOT) { ROOT.style.display = "flex"; return; }
    ROOT = el("div", "mqd");
    ROOT.innerHTML =
      '<div class="mqd-h"><button type="button" class="mqd-x" aria-label="إغلاق">✕</button><div><b>مساجد مصر</b><small>دليل من OpenStreetMap</small></div></div>' +
      '<div class="mqd-search"><input type="search" class="mqd-q" placeholder="ابحث باسم المسجد…" autocomplete="off"></div>' +
      '<div class="mqd-chips"></div>' +
      '<div class="mqd-count"></div>' +
      '<div class="mqd-list"><p class="mqd-note">جارٍ التحميل…</p></div>';
    document.body.appendChild(ROOT);
    ROOT.querySelector(".mqd-x").onclick = close;
    var q = ROOT.querySelector(".mqd-q"), t = null;
    q.addEventListener("input", function () { clearTimeout(t); t = setTimeout(function () { Q = q.value; SHOWN = 60; render(); }, 140); });
    render();
    load().then(function () { chips(); render(); }, function () {
      ROOT.querySelector(".mqd-list").innerHTML = '<p class="mqd-note">تعذّر تحميل الدليل. اتأكد من إن التطبيق مكتمل الملفات.</p>';
    });
  }
  function close() { if (ROOT) { ROOT.remove(); ROOT = null; } }

  function query(q){ Q=String(q||''); G=-1; SHOWN=60; if(ROOT){var i=ROOT.querySelector('.mqd-q');if(i)i.value=Q;var cs=ROOT.querySelectorAll('.mqd-chip');if(cs.length)[].forEach.call(cs,function(c,k){c.classList.toggle('on',k===0);});render();} }
  window.MQDIR = { open: open, close: close, query: query, _data: function () { return D; } };
})();
