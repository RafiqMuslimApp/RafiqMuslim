/* Account entry point only. Credentials and OTPs are entered in native Android dialogs, never in the WebView DOM. */
(function () {
  "use strict";
  var A = window.__rmApp;
  if (!A || !A.V || typeof A.V.set !== "function") return;
  /* Last known sign-in flag (not a token; "rm_auth*" is never backed up). Lets a cold start keep the page/top bar of a
     signed-in user instead of flashing "signed out" and bouncing to Home until the native status answers. */
  var HINT = "rm_auth_hint";
  var hintGet = function () { try { return localStorage.getItem(HINT) === "1"; } catch (e) { return false; } };
  var hintSet = function (v) { try { localStorage.setItem(HINT, v ? "1" : "0"); } catch (e) { } };
  var state = { supported: !!window.RafiqAuth, signedIn: !!window.RafiqAuth && hintGet(), user: null, checking: false };
  var pending = Object.create(null), seq = 0;
  var english = function () { try { return A.S && A.S.lang === "en"; } catch (e) { return false; } };
  var tr = function (ar, en) { return english() ? en : ar; };
  var themeName = function () { try { var h = document.documentElement, t = h.getAttribute("data-theme"); if (h.hasAttribute("data-cz")) return "charcoal"; return t === "dark" || t === "midnight" ? t : "light"; } catch (e) { return "light"; } };
  var esc = function (s) { return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) { return ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]; }); };

  var logoSrc = function () { return themeName() === "charcoal" ? "images/app-logo-charcoal.png" : "images/app-logo.png"; };
  var mailHtml = function () { return '<svg viewBox="0 0 24 24" aria-hidden="true"><g fill="none" stroke="#f2d58a" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="5.5" width="18" height="13" rx="2.5"/><path d="M3.8 7.5l8.2 6 8.2-6"/></g></svg>'; };
  var logoHtml = function () { return '<img src="' + logoSrc() + '" alt="" draggable="false">'; };


  var css = document.createElement("style");
  css.textContent = `
  .rm-auth-card{margin:10px 0 14px;border:1px solid var(--ckm-bd);border-radius:22px;padding:14px;background:linear-gradient(145deg,var(--ckm-bg),var(--ckg));box-shadow:0 8px 24px rgba(0,0,0,.06)}
  .rm-auth-head{display:flex;align-items:center;gap:11px}.rm-auth-mark{width:42px;height:42px;border-radius:15px;display:grid;place-items:center;background:transparent;overflow:hidden;box-shadow:0 0 0 1.5px rgba(214,180,103,.75);flex:none}
  .rm-auth-title{font-weight:800;font-size:15px;color:var(--tx)}.rm-auth-sub{font-size:12.5px;line-height:1.7;color:var(--mu);margin-top:3px}
  .rm-auth-mark svg{width:24px;height:24px;display:block}
  .rm-wl-btn .rm-auth-mark:has(svg){box-shadow:0 0 0 1.5px rgba(214,180,103,.75);background:rgba(255,255,255,.08)}
  .rm-auth-mark img{width:100%;height:100%;display:block;object-fit:cover;border-radius:inherit}
  .rm-wl{margin-top:14px}.rm-wl-or{display:flex;align-items:center;gap:10px;color:var(--mu);font-size:12.5px;margin-bottom:10px}.rm-wl-or:before,.rm-wl-or:after{content:"";flex:1;height:1px;background:var(--ckm-bd)}
  .rm-wl-btn{all:unset;box-sizing:border-box;width:100%;display:flex;align-items:center;gap:11px;padding:10px 12px;border-radius:16px;border:1.5px solid rgba(214,180,103,.8);background:linear-gradient(135deg,#1c7651,#14563d);box-shadow:0 6px 18px rgba(13,77,54,.28);cursor:pointer;text-align:start}
  .rm-wl-btn:active{transform:scale(.98)}.rm-wl-btn:focus-visible{outline:2px solid var(--gr)}.rm-wl-btn .rm-auth-mark{width:38px;height:38px;border-radius:13px}
  .rm-wl-t b{display:block;font-size:14px;font-weight:800;color:#fff;line-height:1.5}.rm-wl-t small{display:block;font-size:12px;color:#fff;opacity:.9;margin-top:2px;line-height:1.6}
  .rm-wl-opt{all:unset;box-sizing:border-box;width:100%;display:flex;align-items:center;justify-content:center;gap:10px;height:52px;border-radius:16px;font-family:inherit;font-size:15.5px;font-weight:800;cursor:pointer;margin-bottom:10px;-webkit-tap-highlight-color:transparent}
  .rm-wl-opt:active{transform:scale(.98)}.rm-wl-opt:focus-visible{outline:2px solid var(--gr)}.rm-wl-opt svg{width:22px;height:22px;flex:none;display:block}
  .rm-wl-opt.mail{background:linear-gradient(135deg,#1c7651,#14563d);color:#fff;border:1.5px solid rgba(214,180,103,.8);box-shadow:0 6px 18px rgba(13,77,54,.28)}
  .rm-wl-opt.mail svg{stroke:#f2d58a}
  .rm-wl-opt.goog{background:#fff;color:#2b2b2b;border:1px solid rgba(0,0,0,.18);box-shadow:0 2px 8px rgba(0,0,0,.12)}
  .rm-wl-lg{all:unset;display:block;margin:2px auto 12px;padding:4px 10px;font-size:13px;color:var(--mu);cursor:pointer;text-align:center;-webkit-tap-highlight-color:transparent}.rm-wl-lg b{color:var(--gd);font-weight:700}
  #pgno{background:#d93636 !important;color:#fff !important;border:1px solid #b32626 !important}
  .rm-wl-n{margin:9px 2px 0;font-size:12px;line-height:1.7;color:var(--mu)}
  .rm-ac{display:flex;align-items:flex-start;gap:13px}.rm-ac .rm-auth-mark{width:54px;height:54px;border-radius:19px;position:relative;overflow:visible;flex:none}
  .rm-ac-dot{position:absolute;bottom:-3px;inset-inline-start:-3px;width:15px;height:15px;border-radius:50%;background:#2ea06e;border:3px solid var(--sf,#fff);box-sizing:border-box}
  .rm-ac-info{min-width:0;flex:1;display:flex;flex-direction:column;gap:3px}.rm-ac-hi{font-size:11.5px;font-weight:700;color:#d6b467;letter-spacing:.2px;line-height:1.7}
  .rm-ac-name{font-weight:800;font-size:17px;line-height:1.55;color:var(--tx);white-space:normal;overflow-wrap:anywhere}
  .rm-ac-mail{font-size:12.5px;color:var(--mu);line-height:1.6;white-space:normal;overflow-wrap:anywhere}
  #co-account .co-tgbtn{justify-content:flex-start}
  #co-account .co-tgbtn>.co-av{flex:none}
  #co-account .co-tgtxt{flex:1;min-width:0;text-align:start}
  #co-account .co-tglab.co-trunc{white-space:nowrap;overflow:hidden;text-overflow:ellipsis;line-height:1.45;display:block}
  #co-account .co-tglab .co-verified{vertical-align:-3px;margin-inline-start:4px}
  #co-account .co-tgsub{line-height:1.4;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
  .rm-ac-chips{display:flex;flex-wrap:wrap;gap:6px;margin-top:13px}
  .rm-chip{display:inline-flex;align-items:center;gap:6px;height:26px;padding:0 10px;border-radius:999px;font-size:11.5px;font-weight:700;color:var(--tx);border:1px solid var(--ckm-bd);background:rgba(127,127,127,.10)}
  .rm-chip.ok{color:#2ea06e;border-color:rgba(46,160,110,.45);background:rgba(46,160,110,.12)}.rm-chip i{width:7px;height:7px;border-radius:50%;background:#2ea06e;display:block}.rm-chip svg{width:13px;height:13px;display:block}
  .rm-ac-sync{margin-top:10px;padding-top:10px;border-top:1px solid var(--ckm-bd);font-size:12px;color:var(--mu);display:flex;align-items:center;gap:6px}
  .rm-ac-btns{display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:12px}
  .rm-btn{all:unset;box-sizing:border-box;display:flex;align-items:center;justify-content:center;gap:7px;height:48px;min-width:0;border-radius:14px;font-weight:800;font-size:14px;line-height:1;cursor:pointer;text-align:center;-webkit-tap-highlight-color:transparent;white-space:nowrap}
  .rm-btn:active{transform:scale(.98)}.rm-btn:focus-visible{outline:2px solid var(--gr)}.rm-btn[aria-busy="true"]{opacity:.65;pointer-events:none}.rm-btn svg{width:18px;height:18px;flex:none;display:block}
  .rm-btn.green{background:linear-gradient(135deg,#1c7651,#14563d);color:#fff;border:1px solid rgba(214,180,103,.5)}
  .rm-btn.gold{background:linear-gradient(135deg,#e0c27a,#b08a35);color:#241a06;border:1px solid rgba(255,255,255,.2)}
  .rm-btn.full{width:100%;margin-top:12px}
  @keyframes rmspin{to{transform:rotate(-360deg)}}.rm-btn[aria-busy="true"] svg{animation:rmspin 1s linear infinite}
  `;
  document.head.appendChild(css);

  function bridgeReady() {
    return !!(window.RafiqAuth && typeof window.RafiqAuth.postMessage === "function" && typeof window.RafiqAuth.addEventListener === "function");
  }
  function receive(event) {
    var data;
    try { data = JSON.parse(event.data); } catch (e) { return; }
    if (!data || !data.id || !pending[data.id]) return;
    var done = pending[data.id]; delete pending[data.id]; clearTimeout(done.timer); done.resolve(data);
  }
  if (bridgeReady()) window.RafiqAuth.addEventListener("message", receive);

  function call(op, args, timeoutMs) {
    return new Promise(function (resolve) {
      if (!bridgeReady()) { resolve({ ok: false, error: "unsupported" }); return; }
      var id = "a" + Date.now().toString(36) + (++seq).toString(36);
      var timer = setTimeout(function () { if (pending[id]) { delete pending[id]; resolve({ ok: false, error: "timeout" }); } }, timeoutMs || 30000);
      pending[id] = { resolve: resolve, timer: timer };
      try { window.RafiqAuth.postMessage(JSON.stringify(Object.assign({ id: id, op: op }, args || {}))); }
      catch (e) { clearTimeout(timer); delete pending[id]; resolve({ ok: false, error: "unsupported" }); }
    });
  }

  var lastCardSig = "";
  function refreshStatus() {
    if (!bridgeReady()) { state.supported = false; return Promise.resolve(); }
    state.checking = true;
    return call("status").then(function (r) {
      state.checking = false;
      var was = state.signedIn;
      if (r.ok) { state.signedIn = !!r.signedIn; state.user = r.user || null; hintSet(state.signedIn); }
      /* The server rejected the saved session (expired / revoked): say so once instead of silently signing out. */
      if (r.ok && !r.signedIn && r.expired && was) { try { A.toast(tr("انتهت جلسة الدخول، سجّل الدخول من جديد", "Your session expired. Please sign in again.")); } catch (e) { } }
      /* Confirmed signed out: a name typed before accounts existed is dropped; the bar shows "Sign in". */
      if (r.ok && !r.signedIn && window.__rmGuestify) window.__rmGuestify();
      fillWelcome();
      if (was !== state.signedIn && window.__rmNameRepaint) window.__rmNameRepaint();
      /* Login-only features (level, achievements, the game) appear/disappear with the account state. */
      if (was !== state.signedIn && A.S && ["home", "qall", "stats", "ach", "game", "weather", "wzg", "wzs", "set", "radio", "tv"].indexOf(A.S.tab) > -1) { try { A.render(); } catch (e) { } }
      if (was !== state.signedIn && state.signedIn && window.__rmBkNow) window.__rmBkNow();
      if (A.S && A.S.tab === "set") {
        var sig = [state.supported, state.signedIn, state.user && state.user.email, state.user && state.user.name, state.user && (state.user.providers || []).join(",")].join("|");
        if (sig !== lastCardSig || !(window.__rmAcctPaint && window.__rmAcctPaint())) A.render();
        lastCardSig = sig;
      }
      if (r.ok && window.__rmCommunityAuth) window.__rmCommunityAuth(state.signedIn && state.user && state.user.id || "");
      if (window.__syncAuthChanged) window.__syncAuthChanged(state.signedIn, state.user && state.user.id || "");
    });
  }
  window.__rmAuthRefresh = refreshStatus;
  window.__rmAuthOpenUi = function (mode) { openNative(mode); };

  function openNative(mode) {
    if (!bridgeReady()) { refreshStatus(); return; }
    var args = { lang: english() ? "en" : "ar", theme: themeName() };
    if (mode === "email" || mode === "login" || mode === "google") args.mode = mode;
    call("open", args).then(function () { [1200, 8000, 20000, 45000, 90000].forEach(function (ms) { setTimeout(refreshStatus, ms); }); });
  }
  /* Profile picture is only allowed while signed in (state kept fresh by refreshStatus). */
  window.__rmAuthSignedIn = function () { return !!state.signedIn; };
  /* Top-bar name tap: same native name window; cb({ok,name}) or cb({ok:false,error}). */
  window.__rmAuthName = function (current, cb) {
    if (!bridgeReady()) { cb({ ok: false, error: "unsupported" }); return; }
    call("name", { lang: english() ? "en" : "ar", theme: themeName(), current: String(current || "").slice(0, 60) }, 600000).then(cb);
  };
  var svgS = function (inner, extra) { return '<svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"' + (extra || "") + '>' + inner + '</svg>'; };
  var ICON_SYNC = svgS('<path d="M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8"/><path d="M21 3v5h-5"/><path d="M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16"/><path d="M8 16H3v5"/>');
  var ICON_USER = svgS('<path d="M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>');
  var ICON_MAIL = svgS('<rect x="3" y="5.5" width="18" height="13" rx="2.5"/><path d="M3.8 7.5l8.2 6 8.2-6"/>');
  var ICON_G = '<svg viewBox="0 0 48 48" aria-hidden="true"><path fill="#4285F4" d="M45.12 24.5c0-1.56-.14-3.06-.4-4.5H24v8.51h11.84c-.51 2.75-2.06 5.08-4.39 6.64v5.52h7.11c4.16-3.83 6.56-9.47 6.56-16.17z"/><path fill="#34A853" d="M24 46c5.94 0 10.92-1.97 14.56-5.33l-7.11-5.52c-1.97 1.32-4.49 2.1-7.45 2.1-5.73 0-10.58-3.87-12.31-9.07H4.34v5.7C7.96 41.07 15.4 46 24 46z"/><path fill="#FBBC05" d="M11.69 28.18C11.25 26.86 11 25.45 11 24s.25-2.86.69-4.18v-5.7H4.34A21.991 21.991 0 0 0 2 24c0 3.55.85 6.91 2.34 9.88l7.35-5.7z"/><path fill="#EA4335" d="M24 10.75c3.23 0 6.13 1.11 8.41 3.29l6.31-6.31C34.91 4.18 29.93 2 24 2 15.4 2 7.96 6.93 4.34 14.12l7.35 5.7c1.73-5.2 6.58-9.07 12.31-9.07z"/></svg>';
  function arCount(n, one, two, few, many) { return n === 1 ? one : n === 2 ? two : (n >= 3 && n <= 10) ? n + " " + few : n + " " + many; }
  /* "Last sync" line, read from the sync module's own saved timestamp (display only). */
  function lastSyncText() {
    try {
      var t = Number((JSON.parse(localStorage.getItem("rm_sync_meta") || "{}") || {}).lastSync) || 0;
      if (!t) return tr("لم تتم مزامنة بعد", "Not synced yet");
      var s = Math.max(0, Math.round((Date.now() - t) / 1000));
      if (s < 60) return tr("آخر مزامنة: الآن", "Last sync: just now");
      var m = Math.round(s / 60);
      if (m < 60) return tr("آخر مزامنة: منذ " + arCount(m, "دقيقة", "دقيقتين", "دقائق", "دقيقة"), "Last sync: " + m + " min ago");
      var h = Math.round(m / 60);
      if (h < 24) return tr("آخر مزامنة: منذ " + arCount(h, "ساعة", "ساعتين", "ساعات", "ساعة"), "Last sync: " + h + " h ago");
      var d = Math.round(h / 24);
      return tr("آخر مزامنة: منذ " + arCount(d, "يوم", "يومين", "أيام", "يومًا"), "Last sync: " + d + " d ago");
    } catch (e) { return ""; }
  }
  function syncingNow() { try { return !!(window.__rmSyncing && window.__rmSyncing()); } catch (e) { return false; } }
  /* Update only the sync time + button inside the card (no page rebuild, so nothing flashes or jumps). */
  window.__rmAcctPaint = function () {
    var card = document.querySelector(".rm-auth-card"); if (!card) return false;
    var b = card.querySelector("[data-sync-now]"), t = card.querySelector(".rm-ac-sync span"); if (!b || !t) return false;
    var busy = syncingNow(), l = b.querySelector("span");
    if (busy) b.setAttribute("aria-busy", "true"); else b.removeAttribute("aria-busy");
    if (l) l.textContent = busy ? tr("جارٍ المزامنة…", "Syncing…") : tr("مزامنة الآن", "Sync now");
    t.textContent = lastSyncText();
    return true;
  };
  function cardHtml() {
    if (state.supported && state.signedIn) {
      var u = state.user || {}, email = String(u.email || ""), at = email.indexOf("@");
      var name = String(u.name || "").replace(/\s+/g, " ").trim() || (at > 0 ? email.slice(0, at) : tr("حسابي", "My account"));
      var prov = Array.isArray(u.providers) ? u.providers : [];
      var chips = '<span class="rm-chip ok"><i></i>' + tr("متصل", "Connected") + '</span>';
      if (prov.indexOf("google") > -1) chips += '<span class="rm-chip">' + ICON_G + 'Google</span>';
      if (prov.indexOf("email") > -1 || prov.length === 0) chips += '<span class="rm-chip">' + ICON_MAIL + tr("البريد الإلكتروني", "Email") + '</span>';
      return '<div class="rm-auth-card"><div class="rm-ac"><div class="rm-auth-mark">' + logoHtml() + '<span class="rm-ac-dot"></span></div>'
        + '<div class="rm-ac-info"><div class="rm-ac-hi">' + tr("الحساب متصل", "Account connected") + '</div><div class="rm-ac-name">' + esc(name) + '</div><div class="rm-ac-mail">' + esc(email) + '</div></div></div>'
        + '<div id="co-account"></div>'
        + '<div class="rm-ac-chips">' + chips + '</div>'
        + '<div class="rm-ac-sync">' + ICON_SYNC.replace("<svg ", '<svg width="14" height="14" ') + '<span>' + esc(lastSyncText()) + '</span></div>'
        + '<div class="rm-ac-btns"><button class="rm-btn green" type="button" data-auth-open>' + ICON_USER + '<span>' + tr("إدارة الحساب", "Manage account") + '</span></button>'
        + '<button class="rm-btn gold" type="button" data-sync-now' + (syncingNow() ? ' aria-busy="true"' : '') + '>' + ICON_SYNC + '<span>' + (syncingNow() ? tr("جارٍ المزامنة…", "Syncing…") : tr("مزامنة الآن", "Sync now")) + '</span></button></div></div>';
    }
    var sub = tr("استخدم التطبيق دون حساب، أو سجّل الدخول لمزامنة بياناتك بين الأجهزة.", "Use the app without an account, or sign in to sync data across devices.");
    if (!state.supported) sub = tr("حدّث Android System WebView لتفعيل الحساب الآمن.", "Update Android System WebView to enable secure accounts.");
    return '<div class="rm-auth-card"><div class="rm-auth-head"><div class="rm-auth-mark">' + logoHtml() + '</div><div><div class="rm-auth-title">' + tr("الحساب اختياري", "Account is optional") + '</div><div class="rm-auth-sub">' + sub + '</div></div></div><button class="rm-btn green full" type="button" data-auth-open>' + ICON_USER + '<span>' + (state.supported ? tr("تسجيل الدخول أو إنشاء حساب", "Sign in or create account") : tr("إدارة الحساب", "Manage account")) + '</span></button></div>';
  }
  /* First-run welcome dialog: a single "start without signing up" button. Accounts are created from the top-bar
     "Sign in" button, so no name or email entry is offered here. Only a signed-in user sees the connected card. */
  function fillWelcome() {
    var slot = document.getElementById("pgacc-slot");
    if (!slot) return;
    var edit = !!document.getElementById("pgno");
    var ok = document.getElementById("pgok");
    if (!state.supported) { slot.innerHTML = ""; return; }
    if (!state.signedIn) {
      if (edit) { slot.innerHTML = ""; return; }
      /* First run: sign up with email or Google first, "start without signing up" sits underneath. */
      slot.innerHTML = '<button class="rm-wl-opt mail" type="button" data-auth-mode="email">' + ICON_MAIL + '<span>' + tr("التسجيل بالبريد الإلكتروني", "Sign up with email") + '</span></button>'
        + '<button class="rm-wl-opt goog" type="button" data-auth-mode="google">' + ICON_G + '<span>' + tr("التسجيل بحساب جوجل", "Sign up with Google") + '</span></button>'
        + '<button class="rm-wl-lg" type="button" data-auth-mode="login">' + tr("لديك حساب؟ <b>سجّل الدخول</b>", "Already have an account? <b>Sign in</b>") + '</button>';
      if (ok) { ok.className = "pgb sec"; ok.textContent = tr("ابدأ رحلتي بدون التسجيل", "Start my journey without signing up"); }
      return;
    }
    if (ok && !edit) { ok.className = "pgb"; ok.textContent = tr("\u0627\u0628\u062f\u0623 \u0631\u062d\u0644\u062a\u064a", "Start my journey"); }
    slot.innerHTML = '<div class="rm-wl"><button class="rm-wl-btn" type="button" data-auth-open><span class="rm-auth-mark">' + logoHtml() + '</span><span class="rm-wl-t"><b>' + tr("\u0627\u0644\u062d\u0633\u0627\u0628 \u0645\u062a\u0635\u0644", "Account connected") + '</b><small>' + esc(state.user && state.user.email || "") + '</small></span></button></div>';
  }
  /* Name shown in the top bar for a signed-in user who started as a guest: account name, else the email prefix. */
  window.__rmAuthUserName = function () {
    var u = state.user || {}, n = String(u.name || "").replace(/\s+/g, " ").trim();
    if (n) return n.slice(0, 20);
    var e = String(u.email || ""), i = e.indexOf("@");
    return (i > 0 ? e.slice(0, i) : "").slice(0, 20);
  };
  window.__rmAuthWelcome = function () { fillWelcome(); refreshStatus(); };

  var originalSettings = A.V.set;
  A.V.set = function () {
    var html = originalSettings.apply(this, arguments);
    return html.replace("<h1>الإعدادات</h1>", "<h1>الإعدادات</h1>" + cardHtml());
  };
  document.addEventListener("click", function (e) {
    var m = e.target.closest("[data-auth-mode]");
    if (m) { openNative(m.getAttribute("data-auth-mode")); return; }
    if (e.target.closest("[data-auth-open]")) { openNative(); return; }
  });
  refreshStatus();
  fillWelcome();
})();
