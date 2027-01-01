/* ثيم «فحمي»: يحوّل كل لون أخضر في الواجهة (البطاقات والأيقونات والأزرار والكيبورد...) إلى رمادي فحمي.
   الفكرة: يمرّ على كل قواعد CSS الحالية واللاحقة (بما فيها اللي يضيفها التطبيق وقت التشغيل) ويبدّل أي لون أخضر
   بدرجة رمادي لها نفس السطوع، ويحفظ القيمة الأصلية ليرجعها عند الانتقال لأي ثيم آخر.
   نفس الشيء للألوان المكتوبة مباشرة داخل style و fill و stroke في العناصر.
   الألوان ذات المعنى (واتساب، جودة الهواء، مؤشر UV) وقوالب صور الآيات وألوان الودجت تبقى كما هي. */
(function () {
  "use strict";
  var ON = false, saved = [], seen = new WeakMap(), mo = null, pend = false;
  var PRE = /#|%23|rgb/i;
  var HEX = /(#|%23)([0-9a-f]{8}|[0-9a-f]{6}|[0-9a-f]{4}|[0-9a-f]{3})(?![0-9a-z])/gi;
  var FN = /rgba?\(\s*([\d.]+%?)\s*[,\s]\s*([\d.]+%?)\s*[,\s]\s*([\d.]+%?)\s*(?:[,\/]\s*([\d.]+%?)\s*)?\)/gi;
  var KEEP = { "144d37": 1, "0f3b2c": 1, "21c063": 1, "a5f0c5": 1, "25d366": 1, "34a853": 1, "43d17a": 1 };
  var ATT = ["style", "fill", "stroke", "stop-color", "flood-color", "color"];

  function isGreen(r, g, b) {
    var mx = Math.max(r, g, b), mn = Math.min(r, g, b), d = mx - mn;
    if (g !== mx || d < 3) return false;
    var s = d / (mx + mn > 255 ? 510 - mx - mn : mx + mn);
    if (s < 0.12) return false;
    var h = 60 * ((b - r) / d + 2);
    return h >= 70 && h <= 180;
  }
  function gy(r, g, b) { return Math.round(0.299 * r + 0.587 * g + 0.114 * b); }
  function h2(n) { n = Math.max(0, Math.min(255, n)); return (n < 16 ? "0" : "") + n.toString(16); }
  function num(v) { return /%$/.test(v) ? Math.round(parseFloat(v) * 2.55) : Math.round(parseFloat(v)); }

  function mapStr(str, keep) {
    if (!PRE.test(str)) return str;
    str = str.replace(HEX, function (all, pre, h) {
      var x = h.toLowerCase(), a = "";
      if (x.length === 3 || x.length === 4) {
        var e = ""; for (var i = 0; i < x.length; i++) e += x[i] + x[i]; x = e;
      }
      if (x.length === 8) { a = x.slice(6); x = x.slice(0, 6); }
      if (keep && KEEP[x]) return all;
      var r = parseInt(x.slice(0, 2), 16), g = parseInt(x.slice(2, 4), 16), b = parseInt(x.slice(4, 6), 16);
      if (!isGreen(r, g, b)) return all;
      var y = gy(r, g, b);
      return pre + h2(y) + h2(y) + h2(y) + a;
    });
    str = str.replace(FN, function (all, R, G, B, A) {
      var r = num(R), g = num(G), b = num(B);
      if (!isGreen(r, g, b)) return all;
      if (keep && KEEP[h2(r) + h2(g) + h2(b)]) return all;
      var y = gy(r, g, b);
      return A !== undefined && A !== "" ? "rgba(" + y + "," + y + "," + y + "," + A + ")" : "rgb(" + y + "," + y + "," + y + ")";
    });
    return str;
  }

  /* ---- قواعد CSS (تعديل في مكانها حتى لا يتغير ترتيب الأولوية) ---- */
  function fix(st) {
    var c = st.cssText;
    if (!c || !PRE.test(c)) return;
    /* ألوان التجويد (--tj1..9) تبقى بألوانها الأصلية (الأخضر والتركوازي وغيرها) حتى تتميز الأحكام عن بعضها */
    if (c.indexOf("--tj") > -1) return;
    /* شريط «أنت متصل بالإنترنت»: علامة الصح والإطار يبقوا أخضر */
    var pr = st.parentRule;
    if (pr && pr.selectorText && pr.selectorText.indexOf("#netp") > -1) return;
    var m = mapStr(c, false);
    if (m === c) return;
    saved.push([st, c]);
    st.cssText = m;
  }
  function walk(rules) {
    if (!rules) return;
    for (var i = 0; i < rules.length; i++) {
      var r = rules[i];
      if (r.style) fix(r.style);
      if (r.cssRules) walk(r.cssRules);
    }
  }
  function sheets() {
    var ss = document.styleSheets;
    for (var i = 0; i < ss.length; i++) {
      var s = ss[i], rules = null;
      try { rules = s.cssRules; } catch (e) { continue; }
      if (!rules) continue;
      var n = rules.length;
      if (seen.get(s) === n) continue;
      seen.set(s, n);
      walk(rules);
    }
  }

  /* ---- ألوان داخل خصائص العناصر ---- */
  function mapEl(el) {
    for (var i = 0; i < ATT.length; i++) {
      var a = ATT[i], v = el.getAttribute(a);
      if (!v || !PRE.test(v)) continue;
      var m = mapStr(v, true);
      if (m === v) continue;
      var o = el.__czo || (el.__czo = {});
      if (!(a in o)) o[a] = [v, m]; else o[a][1] = m;
      el.setAttribute(a, m);
      el.setAttribute("data-cz-o", "1");
    }
  }
  function mapTree(root) {
    if (!root || root.nodeType !== 1) return;
    mapEl(root);
    var l = root.querySelectorAll("[style],[fill],[stroke],[stop-color],[flood-color],[color]");
    for (var i = 0; i < l.length; i++) mapEl(l[i]);
  }

  function sched() {
    if (pend) return;
    pend = true;
    Promise.resolve().then(function () { pend = false; if (ON) sheets(); });
  }
  function onMut(list) {
    if (!ON) return;
    for (var i = 0; i < list.length; i++) {
      var r = list[i];
      if (r.type === "attributes") { mapEl(r.target); continue; }
      var t = r.target;
      if (t && t.tagName === "STYLE") sched();
      for (var j = 0; j < r.addedNodes.length; j++) {
        var n = r.addedNodes[j];
        if (n.nodeType !== 1) continue;
        var tg = n.tagName;
        if (tg === "STYLE" || tg === "LINK") sched(); else mapTree(n);
      }
    }
  }
  function onLoad(e) { if (ON && e.target && e.target.tagName === "LINK") sched(); }

  function restore() {
    var i;
    for (i = saved.length - 1; i >= 0; i--) {
      var s = saved[i];
      try { s[0].cssText = s[1]; } catch (e) {}
    }
    saved = []; seen = new WeakMap();
    var l = document.querySelectorAll("[data-cz-o]");
    for (i = 0; i < l.length; i++) {
      var el = l[i], o = el.__czo;
      if (o) for (var a in o) if (el.getAttribute(a) === o[a][1]) el.setAttribute(a, o[a][0]);
      el.__czo = null;
      el.removeAttribute("data-cz-o");
    }
  }

  function set(on) {
    on = !!on;
    var de = document.documentElement;
    if (on === ON) { if (on) sheets(); return; }
    ON = on;
    if (on) {
      de.setAttribute("data-cz", "1");
      sheets();
      if (!mo) mo = new MutationObserver(onMut);
      mo.observe(de, { childList: true, subtree: true, attributes: true, attributeFilter: ATT });
      document.addEventListener("load", onLoad, true);
      mapTree(de);
    } else {
      if (mo) mo.disconnect();
      document.removeEventListener("load", onLoad, true);
      de.removeAttribute("data-cz");
      restore();
    }
  }

  window.CZ = { set: set, map: mapStr };
})();
