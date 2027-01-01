/* Rafiq Muslim cross-device sync. Tokens stay native; this module sees only the user's local app data. */
(function () {
  "use strict";
  var A = window.__rmApp;
  if (!A || !A.S || !window.RafiqSync) return;

  var DOMAINS = ["profile", "settings", "progress", "dhikr", "favorites"];
  var META_KEY = "rm_sync_meta";
  var SETTINGS_KEYS = [
    "theme", "lang", "sound", "haptic", "clickSnd", "hourly", "hs", "he", "amOn", "amT", "pmOn", "pmT", "speak", "vol",
    "qlh", "qfont", "qvn", "qsc", "tj", "hoff", "gk", "fsz", "wxNotif", "wg", "cm", "am",
    "pAlert", "adhanOn", "preOn", "preSec", "iqOn", "adhanPlay", "adhanNotif", "adhanSnd",
    "fkOn", "fkT", "fsOn", "fsT", "fdOn", "fdT", "fgOn", "fgT", "fAyah", "fHadith", "fCnt",
    "fN", "fDone", "fKh", "fSkip", "wStyle", "salOn", "salMode", "salTimes", "hdOn", "hdT",
    "syOn", "syT", "syMon", "syThu", "syWh", "syAsh", "syArf", "khR", "khT", "gdOn",
    "gdMode", "gdMin", "gdWk", "gdWkT", "lockOn", "lockWx", "lockDk", "wTheme", "wGlass", "wText"
  ];
  var PROGRESS_KEYS = ["prayers", "wlog", "ach", "kh", "rz", "rm", "rmq", "qd", "wp"];
  var FAVORITE_KEYS = ["fav", "bm", "bmp", "fv"];
  var state = { signedIn: false, syncing: false, dirty: false, timer: 0, lastMessage: "", accountId: "", pendingAccountId: "" };
  var meta = loadMeta();
  var durable = loadDurable();

  function obj(v) { return !!v && typeof v === "object" && !Array.isArray(v); }
  function clone(v) { try { return v == null ? v : JSON.parse(JSON.stringify(v)); } catch (e) { return v; } }
  function keys(v) { return obj(v) ? Object.keys(v) : []; }
  function stable(v) {
    if (Array.isArray(v)) return "[" + v.map(stable).join(",") + "]";
    if (obj(v)) return "{" + Object.keys(v).sort().map(function (k) { return JSON.stringify(k) + ":" + stable(v[k]); }).join(",") + "}";
    return JSON.stringify(v);
  }
  function emptyMeta() {
    return { deviceId: makeId(), versions: {}, stamps: {}, lastLocal: {}, lastSync: 0, lastAttempt: 0,
      dhikr: { initialized: false, tasbeehByDevice: {}, adhByDevice: {}, tasbeehOwn: {}, adhOwn: {}, tasbeehBaseline: {}, adhBaseline: {}, targetStamp: 0, dhikrStamp: 0, lastTarget: 33, lastDhikr: 0 },
      favorites: { baseline: {}, times: {}, tombstones: {} } };
  }
  function loadMeta() {
    var m = emptyMeta();
    try {
      var raw = localStorage.getItem(META_KEY), saved = raw ? JSON.parse(raw) : null;
      if (obj(saved)) {
        Object.keys(saved).forEach(function (k) { m[k] = saved[k]; });
        m.versions = obj(m.versions) ? m.versions : {};
        m.stamps = obj(m.stamps) ? m.stamps : {};
        m.lastLocal = obj(m.lastLocal) ? m.lastLocal : {};
        m.dhikr = Object.assign(emptyMeta().dhikr, obj(m.dhikr) ? m.dhikr : {});
        m.favorites = Object.assign(emptyMeta().favorites, obj(m.favorites) ? m.favorites : {});
        if (typeof m.deviceId !== "string" || !m.deviceId) m.deviceId = makeId();
      }
    } catch (e) { }
    return m;
  }
  function saveMeta() { try { localStorage.setItem(META_KEY, JSON.stringify(meta)); } catch (e) { } }
  function loadDurable() {
    var d = { accountHash: "", dhikr: {}, favorites: {} };
    try { var saved = JSON.parse(localStorage.getItem("rafiq_sync_state") || "null"); if (obj(saved)) { d.accountHash = typeof saved.accountHash === "string" ? saved.accountHash : ""; d.dhikr = obj(saved.dhikr) ? saved.dhikr : {}; d.favorites = obj(saved.favorites) ? saved.favorites : {}; } } catch (e) { }
    return d;
  }
  function saveDurable() { try { localStorage.setItem("rafiq_sync_state", JSON.stringify(durable)); } catch (e) { } }
  function accountFingerprint(value) {
    var a = 2166136261, b = 2246822519;
    for (var i = 0; i < value.length; i++) { var c = value.charCodeAt(i); a = Math.imul(a ^ c, 16777619); b = Math.imul(b ^ c, 3266489917); }
    return (a >>> 0).toString(16).padStart(8, "0") + (b >>> 0).toString(16).padStart(8, "0");
  }
  function makeId() {
    var bytes = new Uint8Array(16);
    try { crypto.getRandomValues(bytes); } catch (e) { for (var i = 0; i < bytes.length; i++) bytes[i] = Math.floor(Math.random() * 256); }
    return Array.prototype.map.call(bytes, function (b) { return ("0" + b.toString(16)).slice(-2); }).join("");
  }
  function parseLocal(key, fallback) { try { var v = JSON.parse(localStorage.getItem(key) || "null"); return v == null ? fallback : v; } catch (e) { return fallback; } }
  function pick(source, list) { var out = {}; list.forEach(function (k) { if (source && Object.prototype.hasOwnProperty.call(source, k)) out[k] = clone(source[k]); }); return out; }
  function hasMeaningful(v) {
    if (v == null || v === "" || v === false || v === 0) return false;
    if (Array.isArray(v)) return v.length > 0;
    if (obj(v)) return Object.keys(v).some(function (k) { return hasMeaningful(v[k]); });
    return true;
  }
  function stamp(domain, raw, meaningful) {
    var encoded = stable(raw), previous = meta.lastLocal[domain];
    if (previous === undefined) meta.stamps[domain] = meaningful ? Date.now() : 0;
    else if (previous !== encoded) meta.stamps[domain] = Date.now();
    meta.lastLocal[domain] = encoded;
    return Number(meta.stamps[domain]) || 0;
  }

  function mergeDeep(a, b) {
    if (typeof a === "number" && typeof b === "number") return Math.max(a, b);
    if (typeof a === "boolean" && typeof b === "boolean") return a || b;
    if (Array.isArray(a) && Array.isArray(b)) {
      if (a.length === b.length && a.every(function (v) { return typeof v === "boolean"; }) && b.every(function (v) { return typeof v === "boolean"; }))
        return a.map(function (v, i) { return !!v || !!b[i]; });
      var seen = {}, out = [];
      a.concat(b).forEach(function (v) { var k = stable(v); if (!seen[k]) { seen[k] = true; out.push(clone(v)); } });
      return out;
    }
    if (obj(a) && obj(b)) {
      var outObj = {}, all = {};
      Object.keys(a).concat(Object.keys(b)).forEach(function (k) { all[k] = true; });
      Object.keys(all).forEach(function (k) {
        if (Object.prototype.hasOwnProperty.call(a, k) && Object.prototype.hasOwnProperty.call(b, k)) outObj[k] = mergeDeep(a[k], b[k]);
        else outObj[k] = clone(Object.prototype.hasOwnProperty.call(b, k) ? b[k] : a[k]);
      });
      return outObj;
    }
    return clone(b === undefined || b === null ? a : b);
  }

  function localProfile(hasServer) {
    var journey = window.__rmJourney && window.__rmJourney.get ? window.__rmJourney.get() : {};
    var raw = { journey: journey || {}, userName: typeof A.S.userName === "string" ? A.S.userName : "" };
    var meaningful = !!(raw.userName || raw.journey.name || raw.journey.day || raw.journey.cel);
    var st = stamp("profile", raw, meaningful);
    if (meta.lastLocal.profile === stable(raw) && !meaningful && hasServer && !meta.versions.profile) st = 0;
    return { journey: raw.journey, userName: raw.userName, _stamp: st };
  }
  function localSettings() {
    var raw = pick(A.S, SETTINGS_KEYS), defaults = window._D || {}, meaningful = false;
    Object.keys(raw).forEach(function (k) { if (stable(raw[k]) !== stable(defaults[k])) meaningful = true; });
    var st = stamp("settings", raw, meaningful);
    return { values: raw, _stamp: st, _default: !meaningful };
  }
  function localProgress() { return { values: pick(A.S, PROGRESS_KEYS) }; }

  function addCounterDelta(current, baseline, own) {
    if (typeof current === "number") return Math.max(0, Number(own) || 0) + Math.max(0, current - (Number(baseline) || 0));
    if (!obj(current)) return clone(own || {});
    var out = obj(own) ? clone(own) : {};
    Object.keys(current).forEach(function (k) { out[k] = addCounterDelta(current[k], baseline && baseline[k], own && own[k]); });
    return out;
  }
  function counterMerge(a, b) {
    if (typeof a === "number" && typeof b === "number") return Math.max(a, b);
    if (obj(a) || obj(b)) {
      var out = {}, all = {};
      Object.keys(obj(a) ? a : {}).concat(Object.keys(obj(b) ? b : {})).forEach(function (k) { all[k] = true; });
      Object.keys(all).forEach(function (k) { out[k] = counterMerge(a && a[k], b && b[k]); });
      return out;
    }
    return Number(a) || Number(b) || 0;
  }
  function counterSum(deviceMap) {
    var total = {};
    Object.keys(obj(deviceMap) ? deviceMap : {}).forEach(function (device) { total = counterAdd(total, deviceMap[device]); });
    return total;
  }
  function counterAdd(a, b) {
    if (typeof a === "number" || typeof b === "number") return (Number(a) || 0) + (Number(b) || 0);
    var out = {}, all = {};
    Object.keys(obj(a) ? a : {}).concat(Object.keys(obj(b) ? b : {})).forEach(function (k) { all[k] = true; });
    Object.keys(all).forEach(function (k) { out[k] = counterAdd(a && a[k], b && b[k]); });
    return out;
  }
  function mergeDeviceMaps(a, b) {
    var out = {}, all = {};
    Object.keys(obj(a) ? a : {}).concat(Object.keys(obj(b) ? b : {})).forEach(function (k) { all[k] = true; });
    Object.keys(all).forEach(function (k) { out[k] = counterMerge(a && a[k], b && b[k]); });
    return out;
  }
  function legacyCounterMap(payload, kind) {
    if (obj(payload[kind + "ByDevice"])) return payload[kind + "ByDevice"];
    if (obj(payload[kind])) return { legacy: payload[kind] };
    return {};
  }
  function localDhikr(serverPayload) {
    var d = meta.dhikr, localT = obj(A.S.tasbeeh) ? A.S.tasbeeh : {}, localA = obj(A.S.adh) ? A.S.adh : {};
    if (!d.initialized) {
      var serverTByDevice = serverPayload ? legacyCounterMap(serverPayload, "tasbeeh") : {};
      var serverAByDevice = serverPayload ? legacyCounterMap(serverPayload, "adh") : {};
      var baseT = obj(durable.dhikr.tasbeeh) ? durable.dhikr.tasbeeh : {};
      var baseA = obj(durable.dhikr.adh) ? durable.dhikr.adh : {};
      d.tasbeehOwn = positiveDifference(localT, baseT);
      d.adhOwn = positiveDifference(localA, baseA);
      d.tasbeehByDevice = mergeDeviceMaps(serverTByDevice, {});
      d.adhByDevice = mergeDeviceMaps(serverAByDevice, {});
    } else {
      d.tasbeehOwn = addCounterDelta(localT, d.tasbeehBaseline, d.tasbeehOwn);
      d.adhOwn = addCounterDelta(localA, d.adhBaseline, d.adhOwn);
    }
    d.tasbeehByDevice = obj(d.tasbeehByDevice) ? d.tasbeehByDevice : {};
    d.adhByDevice = obj(d.adhByDevice) ? d.adhByDevice : {};
    d.tasbeehByDevice[meta.deviceId] = d.tasbeehOwn;
    d.adhByDevice[meta.deviceId] = d.adhOwn;
    var target = Number(A.S.target) || 33, selectedDhikr = Number(A.S.dhikr) || 0;
    if (d.lastTarget !== target) { d.targetStamp = Date.now(); d.lastTarget = target; }
    if (d.lastDhikr !== selectedDhikr) { d.dhikrStamp = Date.now(); d.lastDhikr = selectedDhikr; }
    saveMeta();
    return { tasbeehByDevice: clone(d.tasbeehByDevice), adhByDevice: clone(d.adhByDevice),
      sessions: clone(Array.isArray(A.S.sessions) ? A.S.sessions : []), target: target, targetStamp: Number(d.targetStamp) || 0, targetDefault: target === 33,
      dhikr: selectedDhikr, dhikrStamp: Number(d.dhikrStamp) || 0, dhikrDefault: selectedDhikr === 0 };
  }
  function positiveDifference(current, baseline) {
    if (typeof current === "number") return Math.max(0, current - (Number(baseline) || 0));
    if (!obj(current)) return {};
    var out = {};
    Object.keys(current).forEach(function (k) { var d = positiveDifference(current[k], baseline && baseline[k]); if (hasMeaningful(d)) out[k] = d; });
    return out;
  }

  function itemMap(value) {
    var out = {};
    if (Array.isArray(value)) value.forEach(function (v) { out[stable(v)] = clone(v); });
    else if (obj(value)) Object.keys(value).forEach(function (k) { out[k] = clone(value[k]); });
    return out;
  }
  function localFavorites(hasServer) {
    var source = { fav: A.S.fav, bm: A.S.bm, bmp: A.S.bmp, fv: A.S.fv, tlfav: parseLocal("rm_tlfav", []) };
    var fm = meta.favorites, items = {}, tombstones = {};
    if (!fm.initialized && obj(durable.favorites)) {
      fm.baseline = clone(durable.favorites.baseline || {}); fm.times = clone(durable.favorites.times || {}); fm.tombstones = clone(durable.favorites.tombstones || {});
      fm.initialized = true;
    }
    fm.baseline = obj(fm.baseline) ? fm.baseline : {}; fm.times = obj(fm.times) ? fm.times : {}; fm.tombstones = obj(fm.tombstones) ? fm.tombstones : {};
    Object.keys(source).forEach(function (collection) {
      var current = itemMap(source[collection]), previous = itemMap(fm.baseline[collection] || {});
      var times = obj(fm.times[collection]) ? fm.times[collection] : {};
      var deleted = obj(fm.tombstones[collection]) ? fm.tombstones[collection] : {};
      Object.keys(previous).forEach(function (key) { if (!Object.prototype.hasOwnProperty.call(current, key)) deleted[key] = Date.now(); });
      items[collection] = {};
      Object.keys(current).forEach(function (key) {
        if (!Object.prototype.hasOwnProperty.call(previous, key)) {
          times[key] = Date.now();
          if (deleted[key]) delete deleted[key];
        } else if (stable(previous[key]) !== stable(current[key])) times[key] = Date.now();
        if (times[key] == null) times[key] = Date.now();
        items[collection][key] = { value: current[key], at: Number(times[key]) || 0 };
      });
      fm.baseline[collection] = current; fm.times[collection] = times; fm.tombstones[collection] = deleted; fm.initialized = true;
      tombstones[collection] = clone(deleted);
    });
    saveMeta();
    return { items: items, tombstones: tombstones };
  }
  function normalizeFavorites(payload) {
    var out = { items: {}, tombstones: obj(payload && payload.tombstones) ? clone(payload.tombstones) : {} };
    if (obj(payload && payload.items)) out.items = clone(payload.items);
    else {
      ["fav", "bm", "bmp", "fv", "tlfav"].forEach(function (c) {
        var map = itemMap(payload && payload[c]); out.items[c] = {};
        Object.keys(map).forEach(function (k) { out.items[c][k] = { value: map[k], at: 0 }; });
      });
    }
    return out;
  }
  function mergeFavorites(local, remote) {
    var a = normalizeFavorites(local || {}), b = normalizeFavorites(remote || {}), out = { items: {}, tombstones: {} };
    ["fav", "bm", "bmp", "fv", "tlfav"].forEach(function (c) {
      var ai = a.items[c] || {}, bi = b.items[c] || {}, at = a.tombstones[c] || {}, bt = b.tombstones[c] || {};
      var merged = {}, deleted = {}, all = {};
      Object.keys(ai).concat(Object.keys(bi)).forEach(function (k) { all[k] = true; });
      Object.keys(at).concat(Object.keys(bt)).forEach(function (k) { all[k] = true; });
      Object.keys(all).forEach(function (k) {
        var av = ai[k], bv = bi[k], tv = Math.max(Number(at[k]) || 0, Number(bt[k]) || 0);
        var best = !av ? bv : !bv ? av : (Number(av.at) >= Number(bv.at) ? av : bv);
        if (tv) deleted[k] = tv;
        if (best && (!tv || Number(best.at) > tv)) merged[k] = clone(best);
      });
      out.items[c] = merged; out.tombstones[c] = deleted;
    });
    return out;
  }

  function buildPayload(domain, serverPayload) {
    if (domain === "profile") return localProfile(!!serverPayload);
    if (domain === "settings") return localSettings();
    if (domain === "progress") return localProgress();
    if (domain === "dhikr") return localDhikr(serverPayload);
    if (domain === "favorites") return localFavorites(!!serverPayload);
    return {};
  }
  function mergeDomain(domain, local, remote) {
    remote = remote || {};
    if (domain === "profile") {
      var a = local.journey || {}, b = remote.journey || {}, useLocal = (Number(local._stamp) || 0) >= (Number(remote._stamp) || 0);
      var journey = mergeDeep(a, b);
      journey.day = Math.max(Number(a.day) || 0, Number(b.day) || 0);
      journey.cel = Math.max(Number(a.cel) || 0, Number(b.cel) || 0);
      journey.last = String(a.last || "") > String(b.last || "") ? a.last : (b.last || a.last || "");
      journey.name = useLocal ? (a.name || b.name || "") : (b.name || a.name || "");
      return { journey: journey, userName: useLocal ? (local.userName || remote.userName || "") : (remote.userName || local.userName || ""), _stamp: Math.max(Number(local._stamp) || 0, Number(remote._stamp) || 0) };
    }
    if (domain === "settings") {
      var ls = Number(local._stamp) || 0, rs = Number(remote._stamp) || 0;
      var useLocal = ls > rs || (ls === rs && local._default !== true);
      var chosen = useLocal ? local : remote;
      return { values: clone(chosen.values || {}), _stamp: Math.max(ls, rs), _default: chosen._default === true };
    }
    if (domain === "progress") return { values: mergeDeep(local.values || {}, remote.values || {}) };
    if (domain === "dhikr") {
      var lt = legacyCounterMap(local, "tasbeeh"), rt = legacyCounterMap(remote, "tasbeeh");
      var la = legacyCounterMap(local, "adh"), ra = legacyCounterMap(remote, "adh");
      var sessions = [], seen = {};
      (Array.isArray(local.sessions) ? local.sessions : []).concat(Array.isArray(remote.sessions) ? remote.sessions : []).forEach(function (v) { var k = stable(v); if (!seen[k]) { seen[k] = true; sessions.push(clone(v)); } });
      var localTargetStamp = Number(local.targetStamp) || 0, remoteTargetStamp = Number(remote.targetStamp) || 0;
      var useLocalTarget = localTargetStamp > remoteTargetStamp || (localTargetStamp === remoteTargetStamp && local.targetDefault !== true);
      var localDhikrStamp = Number(local.dhikrStamp) || 0, remoteDhikrStamp = Number(remote.dhikrStamp) || 0;
      var useLocalDhikr = localDhikrStamp > remoteDhikrStamp || (localDhikrStamp === remoteDhikrStamp && local.dhikrDefault !== true);
      return { tasbeehByDevice: mergeDeviceMaps(lt, rt), adhByDevice: mergeDeviceMaps(la, ra), sessions: sessions,
        target: Math.max(1, Number(useLocalTarget ? local.target : remote.target) || Number(local.target) || Number(remote.target) || 33),
        targetStamp: Math.max(localTargetStamp, remoteTargetStamp), targetDefault: useLocalTarget ? local.targetDefault === true : remote.targetDefault === true,
        dhikr: Number(useLocalDhikr ? local.dhikr : remote.dhikr) || 0, dhikrStamp: Math.max(localDhikrStamp, remoteDhikrStamp),
        dhikrDefault: useLocalDhikr ? local.dhikrDefault === true : remote.dhikrDefault === true };
    }
    if (domain === "favorites") return mergeFavorites(local, remote);
    return clone(local);
  }

  function setCollection(key, map) {
    var current = A.S[key];
    if (Array.isArray(current)) A.S[key] = Object.keys(map).map(function (k) { return clone(map[k]); });
    else A.S[key] = clone(map);
  }
  function applyDomain(domain, payload) {
    applying = true;
    try {
      if (domain === "profile") {
        if (typeof payload.userName === "string") A.S.userName = payload.userName;
        if (window.__rmJourney && window.__rmJourney.apply) window.__rmJourney.apply(payload.journey || {});
        meta.stamps.profile = Number(payload._stamp) || 0;
      } else if (domain === "settings") {
        var values = payload.values || {};
        Object.keys(values).forEach(function (k) { if (SETTINGS_KEYS.indexOf(k) >= 0) A.S[k] = clone(values[k]); });
        meta.stamps.settings = Number(payload._stamp) || 0;
      } else if (domain === "progress") {
        var progress = payload.values || {};
        Object.keys(progress).forEach(function (k) { if (PROGRESS_KEYS.indexOf(k) >= 0) A.S[k] = clone(progress[k]); });
      } else if (domain === "dhikr") {
        var d = meta.dhikr, tmap = obj(payload.tasbeehByDevice) ? payload.tasbeehByDevice : legacyCounterMap(payload, "tasbeeh");
        var amap = obj(payload.adhByDevice) ? payload.adhByDevice : legacyCounterMap(payload, "adh");
        A.S.tasbeeh = counterSum(tmap); A.S.adh = counterSum(amap);
        A.S.sessions = Array.isArray(payload.sessions) ? clone(payload.sessions) : [];
        A.S.target = Math.max(1, Number(payload.target) || Number(A.S.target) || 33);
        A.S.dhikr = Number(payload.dhikr) || 0;
        d.targetStamp = Number(payload.targetStamp) || 0; d.dhikrStamp = Number(payload.dhikrStamp) || 0;
        d.lastTarget = A.S.target; d.lastDhikr = A.S.dhikr;
        d.tasbeehByDevice = clone(tmap); d.adhByDevice = clone(amap);
        d.tasbeehOwn = clone(tmap[meta.deviceId] || {}); d.adhOwn = clone(amap[meta.deviceId] || {});
        d.tasbeehBaseline = clone(A.S.tasbeeh); d.adhBaseline = clone(A.S.adh); d.initialized = true;
      } else if (domain === "favorites") {
        var fav = normalizeFavorites(payload), fm = meta.favorites;
        ["fav", "bm", "bmp", "fv", "tlfav"].forEach(function (c) {
          var values = {}, times = {}, live = fav.items[c] || {}, deleted = fav.tombstones[c] || {};
          Object.keys(live).forEach(function (k) { values[k] = clone(live[k].value); times[k] = Number(live[k].at) || 0; });
          fm.baseline[c] = values; fm.times[c] = times; fm.tombstones[c] = clone(deleted); fm.initialized = true;
          if (c === "tlfav") { try { localStorage.setItem("rm_tlfav", JSON.stringify(Array.isArray(parseLocal("rm_tlfav", [])) ? Object.keys(values).map(function (k) { return values[k]; }) : values)); } catch (e) { } }
          else setCollection(c, values);
        });
      }
      A.save();
      meta.lastLocal[domain] = stable(domain === "profile" ? { journey: window.__rmJourney && window.__rmJourney.get ? window.__rmJourney.get() : {}, userName: A.S.userName || "" } :
        domain === "settings" ? pick(A.S, SETTINGS_KEYS) : domain === "progress" ? pick(A.S, PROGRESS_KEYS) : {});
      saveMeta();
    } finally { applying = false; }
  }

  function commitDurable(domain) {
    if (domain === "dhikr") {
      durable.dhikr = { tasbeeh: clone(A.S.tasbeeh || {}), adh: clone(A.S.adh || {}) };
    } else if (domain === "favorites") {
      durable.favorites = { baseline: clone(meta.favorites.baseline || {}), times: clone(meta.favorites.times || {}), tombstones: clone(meta.favorites.tombstones || {}) };
    }
    if (state.accountId) durable.accountHash = accountFingerprint(state.accountId);
    saveDurable();
  }

  function isEmptyPayload(domain, payload) {
    if (domain === "profile") return !(payload.userName || (payload.journey && (payload.journey.name || payload.journey.day || payload.journey.cel)));
    if (domain === "progress") return !hasMeaningful(payload.values || {});
    if (domain === "dhikr") return !hasMeaningful(payload.tasbeehByDevice) && !hasMeaningful(payload.adhByDevice) && !(payload.sessions || []).length && (Number(payload.target) || 33) === 33 && !(Number(payload.dhikr) || 0);
    if (domain === "favorites") return !hasMeaningful(payload.items) && !hasMeaningful(payload.tombstones);
    return false;
  }

  var applying = false;
  function nativeCall(op, args) {
    return new Promise(function (resolve, reject) {
      if (!window.RafiqSync || typeof window.RafiqSync.postMessage !== "function" || typeof window.RafiqSync.addEventListener !== "function") { reject(new Error("sync_unavailable")); return; }
      var id = "s" + Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
      var timer = setTimeout(function () { delete pending[id]; reject(new Error("sync_timeout")); }, 45000);
      pending[id] = function (response) { clearTimeout(timer); resolve(response); };
      var request = Object.assign({ id: id, op: op }, args || {});
      try { window.RafiqSync.postMessage(JSON.stringify(request)); }
      catch (e) { clearTimeout(timer); delete pending[id]; reject(new Error("sync_unavailable")); }
    });
  }
  var pending = Object.create(null);
  window.RafiqSync.addEventListener("message", function (event) {
    var response; try { response = JSON.parse(event.data); } catch (e) { return; }
    if (response && pending[response.id]) { var done = pending[response.id]; delete pending[response.id]; done(response); }
  });

  function syncError(code) {
    var map = { signed_out: "سجّل الدخول أولًا لمزامنة بياناتك.", auth_error: "انتهت الجلسة. سجّل الدخول مرة أخرى.",
      network_error: "تعذّر الاتصال. تحقق من الإنترنت وحاول مرة أخرى.", rate_limited: "طلبات مزامنة كثيرة. انتظر قليلًا.",
      payload_too_large: "بعض البيانات أكبر من الحد المسموح للمزامنة.", sync_schema_unavailable: "تعذّر الوصول إلى جدول المزامنة. راجع إعداد Supabase.",
      busy: "المزامنة مشغولة بطلب آخر.", sync_timeout: "انتهت مهلة المزامنة. حاول مرة أخرى.",
      sync_unavailable: "قناة المزامنة غير متاحة في إصدار WebView الحالي.", sync_request_failed: "فشل طلب المزامنة.", server_error: "حدث خطأ مؤقت بالخادم." };
    return map[code] || "تعذّرت المزامنة. حاول مرة أخرى.";
  }
  function toast(message, ok) {
    var el = document.getElementById("rm-sync-toast");
    if (!el) { el = document.createElement("div"); el.id = "rm-sync-toast"; el.style.cssText = "position:fixed;z-index:10001;bottom:calc(22px + env(safe-area-inset-bottom,0px));left:50%;transform:translateX(-50%);max-width:88vw;padding:12px 17px;border-radius:16px;background:#123f2e;color:#fff;border:1px solid #d6b56d;box-shadow:0 8px 28px rgba(0,0,0,.25);font:600 13px/1.6 var(--font);text-align:center;opacity:0;transition:opacity .2s"; document.body.appendChild(el); }
    el.textContent = message; el.style.opacity = "1"; clearTimeout(toast.timer); toast.timer = setTimeout(function () { el.style.opacity = "0"; }, 3000);
  }

  function pushWithConflict(domain, payload, baseVersion) {
    var attempt = 0;
    function next(current, version) {
      if (attempt++ >= 3) return Promise.reject(new Error("sync_conflict_limit"));
      return nativeCall("push", { domain: domain, payload: current, baseVersion: version, deviceId: meta.deviceId, schemaVer: 1 }).then(function (response) {
        if (!response.ok) throw new Error(response.error || "sync_request_failed");
        var r = response.result || {}, status = r.out_status;
        if (status === "ok") return Number(r.out_version) || version + 1;
        if (status === "missing") return next(current, 0);
        if (status === "conflict") {
          var merged = mergeDomain(domain, current, r.out_payload || {});
          applyDomain(domain, merged);
          return next(merged, Number(r.out_version) || 0);
        }
        throw new Error("sync_request_failed");
      });
    }
    return next(payload, baseVersion);
  }

  function createPreSyncSnapshot() {
    try {
      if (localStorage.getItem("rm_sync_snapshot")) return;
      var keysToKeep = SETTINGS_KEYS.concat(PROGRESS_KEYS, ["userName", "tasbeeh", "adh", "sessions", "target", "dhikr"], FAVORITE_KEYS);
      var snapshot = { createdAt: Date.now(), values: pick(A.S, keysToKeep), journey: window.__rmJourney && window.__rmJourney.get ? window.__rmJourney.get() : null, tlfav: parseLocal("rm_tlfav", []) };
      localStorage.setItem("rm_sync_snapshot", JSON.stringify(snapshot));
    } catch (e) { }
  }

  /* What the settings page shows that a sync can change. If it is unchanged the page is NOT rebuilt (rebuilding it
     on every sync made the whole screen flash and jump); only the account card's sync button / time is updated. */
  function uiSig() { try { return stable(pick(A.S, SETTINGS_KEYS)) + "|" + String(A.S.userName || ""); } catch (e) { return ""; } }
  function repaintSettings(sigBefore) {
    if (!(A.S && A.S.tab === "set")) return;
    if (sigBefore !== undefined && uiSig() !== sigBefore) { if (A.render) A.render(); return; }
    if (window.__rmAcctPaint && window.__rmAcctPaint()) return;
    if (A.render) A.render();
  }
  window.__rmSyncing = function () { return !!state.syncing; };

  function syncAll(manual) {
    if (state.syncing) { state.dirty = true; return Promise.resolve(false); }
    if (!state.signedIn) return Promise.resolve(false);
    if (state.pendingAccountId) {
      if (!state.mergeOk) {
        if (window.__rmAsk) window.__rmAsk(`تم تسجيل الدخول بحساب مختلف عن الحساب الذي تمت مزامنته سابقًا.

يمكن دمج بيانات هذا الجهاز مع بيانات الحساب الجديد دون حذف بياناته. هل تريد المتابعة بالدمج؟

إذا اخترت إلغاء، فلن تتم المزامنة الآن.`, function () { state.mergeOk = true; syncAll(manual); }, function () { toast("تم إيقاف المزامنة حتى تختار دمج البيانات.", false); });
        return Promise.resolve(false);
      }
      state.mergeOk = false;
      meta = emptyMeta(); meta.accountId = state.pendingAccountId;
      durable = { accountHash: accountFingerprint(state.pendingAccountId), dhikr: {}, favorites: {} };
      state.accountId = state.pendingAccountId; state.pendingAccountId = "";
      saveMeta(); saveDurable();
    }
    if (!manual && navigator.onLine === false) return Promise.resolve(false);
    state.syncing = true; meta.lastAttempt = Date.now(); saveMeta(); createPreSyncSnapshot();
    var sigBefore = uiSig();
    repaintSettings(sigBefore);
    return nativeCall("pull").then(function (response) {
      if (!response.ok) throw new Error(response.error || "sync_request_failed");
      var rows = Array.isArray(response.rows) ? response.rows : [], byDomain = {};
      rows.forEach(function (row) { if (row && DOMAINS.indexOf(row.domain) >= 0) byDomain[row.domain] = row; });
      var chain = Promise.resolve();
      DOMAINS.forEach(function (domain) {
        chain = chain.then(function () {
          var row = byDomain[domain] || null, remote = row ? row.payload || {} : null;
          var local = buildPayload(domain, remote);
          if (!row) {
            if (isEmptyPayload(domain, local)) return;
            return pushWithConflict(domain, local, 0).then(function (version) { applyDomain(domain, local); meta.versions[domain] = version; commitDurable(domain); saveMeta(); });
          }
          var merged = mergeDomain(domain, local, remote);
          applyDomain(domain, merged);
          if (stable(merged) === stable(remote)) { meta.versions[domain] = Number(row.version) || 0; commitDurable(domain); saveMeta(); return; }
          return pushWithConflict(domain, merged, Number(row.version) || 0).then(function (version) { meta.versions[domain] = version; commitDurable(domain); saveMeta(); });
        });
      });
      return chain;
    }).then(function () {
      meta.lastSync = Date.now(); saveMeta();
      try { localStorage.removeItem("rm_sync_snapshot"); } catch (e) { }
      state.lastMessage = "تمت المزامنة"; if (manual) toast(state.lastMessage, true); return true; // automatic background syncs stay silent
    }).catch(function (error) {
      state.lastMessage = syncError(error && error.message); if (manual) toast(state.lastMessage, false); return false;
    }).finally(function () {
      state.syncing = false; saveMeta(); repaintSettings(sigBefore);
      if (state.dirty && state.signedIn) { state.dirty = false; clearTimeout(state.timer); state.timer = setTimeout(function () { syncAll(false); }, 7000); }
    });
  }

  window.__syncSoon = function () {
    if (applying || !state.signedIn) return;
    if (state.syncing) { state.dirty = true; return; }
    clearTimeout(state.timer); state.timer = setTimeout(function () { syncAll(false); }, 7000);
  };
  window.__rmSyncNow = function () { return syncAll(true); };
  window.__syncAuthChanged = function (signedIn, userId) {
    state.signedIn = !!signedIn;
    if (state.signedIn) {
      var uid = typeof userId === "string" ? userId : "";
      var previous = meta.accountId || durable.accountHash || "";
      var currentFingerprint = uid ? accountFingerprint(uid) : "";
      if (uid && previous && (meta.accountId ? uid !== previous : currentFingerprint !== previous)) state.pendingAccountId = uid;
      else if (uid) { state.pendingAccountId = ""; meta.accountId = uid; durable.accountHash = currentFingerprint; state.accountId = uid; saveMeta(); saveDurable(); }
      setTimeout(function () { syncAll(false); }, 1200);
    } else { clearTimeout(state.timer); state.timer = 0; }
  };
  document.addEventListener("click", function (e) { if (e.target.closest("[data-sync-now]")) { e.preventDefault(); syncAll(true); } });
  window.addEventListener("online", function () { if (state.signedIn) syncAll(false); });
  document.addEventListener("visibilitychange", function () {
    if (!document.hidden && state.signedIn && Date.now() - (Number(meta.lastAttempt) || 0) >= 300000) syncAll(false);
  });
  // rm_tlfav is stored outside S; observe only that key so its changes also enter the debounce queue.
  try {
    var rawSetItem = Storage.prototype.setItem, rawRemoveItem = Storage.prototype.removeItem;
    Storage.prototype.setItem = function (key, value) { rawSetItem.call(this, key, value); if (this === window.localStorage && key === "rm_tlfav") window.__syncSoon(); };
    Storage.prototype.removeItem = function (key) { rawRemoveItem.call(this, key); if (this === window.localStorage && key === "rm_tlfav") window.__syncSoon(); };
  } catch (e) { }
  // If auth.js completed its initial status check before this file loaded, ask it to refresh once.
  if (window.__rmAuthRefresh) window.__rmAuthRefresh();
})();
