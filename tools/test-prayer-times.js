#!/usr/bin/env node
/*
 * Prayer-times regression test (run before every release):   node tools/test-prayer-times.js
 *
 * What it does
 *   1. Pulls the app's own calculation (the block between /*CALC*​/ and /*ENDCALC*​/ in index.html, plus the METH.xxx method
 *      tables) and runs it as-is, so it tests the code that ships, not a copy.
 *   2. Compares it with an INDEPENDENT reference written here: full NOAA solar-position series evaluated at the moment of each
 *      event (the app uses a faster low-precision formula evaluated once at noon). Agreement within a minute or so means the
 *      app's formulas, angles, Asr factor, high-latitude rule and time-zone handling are all intact.
 *   3. Checks Egypt's built-in daylight-saving rule against the system time-zone database.
 *   4. Optionally checks real published timetables you add to tools/prayer-reference.json.
 *
 * What it can NOT do: it does not prove the times equal any particular authority's printed timetable (that is what step 4 is
 * for), and it does not touch the Java side (it only reads the times the web layer hands over).
 *
 * Exit code 0 = all good, 1 = at least one check failed.
 */
'use strict';
const fs = require('fs'), path = require('path'), vm = require('vm');

const ROOT = path.join(__dirname, '..');
const HTML = fs.readFileSync(process.env.PRAYER_TEST_HTML || path.join(ROOT, 'app/src/main/assets/www/index.html'), 'utf8');   // env override: used to prove the test can fail

// ---------------------------------------------------------------- load the app's calculation
const a = HTML.indexOf('/*CALC*/'), b = HTML.indexOf('/*ENDCALC*/');
if (a < 0 || b < 0 || b < a) { console.error('FAIL: /*CALC*/ ... /*ENDCALC*/ markers not found in index.html'); process.exit(1); }
const calcSrc = HTML.slice(a, b);
// extra methods are added later in the file with statements like  METH.kuwait={...};
const methExtra = (HTML.match(/METH\.\w+=\{[^}]*\};/g) || []).join('\n');
const sandbox = { Date, Math, Intl, isNaN, Number, Object };
vm.createContext(sandbox);
vm.runInContext(calcSrc + '\n' + methExtra + '\nthis.__x={calc:calc,METH:METH,tzInfo:tzInfo,egyInfo:egyInfo};', sandbox);
const APP = sandbox.__x;

// ---------------------------------------------------------------- reference conventions (kept here on purpose, so a changed angle in the app is caught)
// f = Fajr angle, i = Isha angle, im = Isha is this many minutes after Maghrib, g = Maghrib angle below horizon (instead of sunset), d = Dhuhr minutes after transit
const CONV = {
  mwl:     { f: 18,   i: 17 },
  egypt:   { f: 19.5, i: 17.5, d: 0 },
  makkah:  { f: 18.5, im: 90 },
  karachi: { f: 18,   i: 18 },
  isna:    { f: 15,   i: 15 },
  kuwait:  { f: 18,   i: 17.5 },
  qatar:   { f: 18,   im: 90 },
  uae:     { f: 18.2, i: 18.2 },
  algeria: { f: 18,   i: 17 },
  morocco: { f: 19,   i: 17 },
  tunisia: { f: 18,   i: 18 },
  diyanet: { f: 18,   i: 17 },
  tehran:  { f: 17.7, i: 14, g: 4.5 },
  seasia:  { f: 20,   i: 18 },
  sasia:   { f: 18,   i: 18 },
  casia:   { f: 18,   i: 17 },
};

// ---------------------------------------------------------------- independent reference (NOAA solar equations)
const R = Math.PI / 180;
function solar(jd) {                       // declination (deg) and equation of time (minutes) at a Julian date
  const T = (jd - 2451545) / 36525;
  const L0 = (280.46646 + T * (36000.76983 + T * 0.0003032)) % 360;
  const M = 357.52911 + T * (35999.05029 - 0.0001537 * T);
  const e = 0.016708634 - T * (0.000042037 + 0.0000001267 * T);
  const C = Math.sin(M * R) * (1.914602 - T * (0.004817 + 0.000014 * T)) + Math.sin(2 * M * R) * (0.019993 - 0.000101 * T) + Math.sin(3 * M * R) * 0.000289;
  const om = 125.04 - 1934.136 * T;
  const lam = L0 + C - 0.00569 - 0.00478 * Math.sin(om * R);
  const eps = 23 + (26 + (21.448 - T * (46.815 + T * (0.00059 - T * 0.001813))) / 60) / 60 + 0.00256 * Math.cos(om * R);
  const dec = Math.asin(Math.sin(eps * R) * Math.sin(lam * R)) / R;
  const y = Math.tan(eps * R / 2) ** 2;
  const eq = 4 * (y * Math.sin(2 * L0 * R) - 2 * e * Math.sin(M * R) + 4 * e * y * Math.sin(M * R) * Math.cos(2 * L0 * R)
    - 0.5 * y * y * Math.sin(4 * L0 * R) - 1.25 * e * e * Math.sin(2 * M * R)) / R;
  return { dec, eq };
}
function reference(y, mo, d, lat, lng, tz, method, am) {
  const c = CONV[method], jd0 = Date.UTC(y, mo, d) / 864e5 + 2440587.5;
  const at = ut => solar(jd0 + ut / 24);
  let transit = 12 - lng / 15;                                   // UT hours
  for (let k = 0; k < 4; k++) transit = 12 - lng / 15 - at(transit).eq / 60;
  const ha = (angle, ut) => {                                     // hour angle (hours) for a sun altitude, NaN if never reached
    const dec = at(ut).dec, cc = (Math.sin(angle * R) - Math.sin(dec * R) * Math.sin(lat * R)) / (Math.cos(dec * R) * Math.cos(lat * R));
    return cc > 1 || cc < -1 ? NaN : Math.acos(cc) / R / 15;
  };
  const event = (angleFn, sign) => {
    let t = transit;
    for (let k = 0; k < 5; k++) { const h = ha(angleFn(t), t); if (isNaN(h)) return NaN; t = transit + sign * h; }
    return t;
  };
  const asrAngle = t => Math.atan(1 / (am + Math.tan(Math.abs(lat - at(t).dec) * R))) / R;
  const sunrise = event(() => -0.833, -1), sunset = event(() => -0.833, +1);
  let fajr = event(() => -c.f, -1);
  const maghrib = c.g ? event(() => -c.g, +1) : sunset;
  let isha = c.im ? maghrib + c.im / 60 : event(() => -c.i, +1);
  if (Math.abs(lat) > 48 && !isNaN(sunrise) && !isNaN(sunset)) {  // seventh-of-the-night rule above 48 degrees (same convention as the app)
    const night = 24 - (sunset - sunrise), sf = sunrise - night / 7, si = sunset + night / 7;
    if (isNaN(fajr) || fajr < sf) fajr = sf;
    if (!c.im && (isNaN(isha) || isha > si)) isha = si;
  }
  const dhuhr = transit + (c.d == null ? 1 : c.d) / 60, asr = event(asrAngle, +1);
  return [fajr, sunrise, dhuhr, asr, maghrib, isha].map(x => x + tz);
}

// ---------------------------------------------------------------- cases
// [name, lat, lng, IANA zone, method, Asr factor (1 = majority, 2 = Hanafi)]
const CITIES = [
  ['Cairo', 30.0444, 31.2357, 'Africa/Cairo', 'egypt', 1],
  ['Alexandria', 31.2001, 29.9187, 'Africa/Cairo', 'egypt', 1],
  ['Aswan', 24.0889, 32.8998, 'Africa/Cairo', 'egypt', 1],
  ['Makkah', 21.42, 39.83, 'Asia/Riyadh', 'makkah', 1],
  ['Riyadh', 24.71, 46.68, 'Asia/Riyadh', 'makkah', 1],
  ['Dubai', 25.20, 55.27, 'Asia/Dubai', 'uae', 1],
  ['Kuwait City', 29.38, 47.99, 'Asia/Kuwait', 'kuwait', 1],
  ['Casablanca', 33.57, -7.59, 'Africa/Casablanca', 'morocco', 1],
  ['Algiers', 36.75, 3.06, 'Africa/Algiers', 'algeria', 1],
  ['Tunis', 36.80, 10.18, 'Africa/Tunis', 'tunisia', 1],
  ['Istanbul', 41.01, 28.98, 'Europe/Istanbul', 'diyanet', 1],
  ['Tehran', 35.69, 51.39, 'Asia/Tehran', 'tehran', 1],
  ['Karachi (Hanafi)', 24.86, 67.01, 'Asia/Karachi', 'karachi', 2],
  ['Jakarta', -6.21, 106.85, 'Asia/Jakarta', 'seasia', 1],
  ['London', 51.51, -0.13, 'Europe/London', 'mwl', 1],
  ['New York', 40.71, -74.01, 'America/New_York', 'isna', 1],
  ['Sydney', -33.87, 151.21, 'Australia/Sydney', 'mwl', 1],
  ['Oslo', 59.91, 10.75, 'Europe/Oslo', 'mwl', 1],
];
// [y, month(1-12), d] - solstices, equinoxes, today, leap day, and both sides of Egypt's two clock changes
const DATES = [[2026, 1, 15], [2026, 3, 20], [2026, 4, 23], [2026, 4, 24], [2026, 4, 25], [2026, 6, 21], [2026, 9, 23], [2026, 10, 28], [2026, 10, 29],
  [2026, 10, 30], [2026, 11, 22], [2026, 12, 21], [2027, 2, 10], [2028, 2, 29]];
const NAMES = ['Fajr', 'Sunrise', 'Dhuhr', 'Asr', 'Maghrib', 'Isha'];
const TOL_MIN = 1.5;       // allowed difference, minutes, for ordinary latitudes (the app's formula is the faster, approximate one)
const TOL_HIGH_MIN = 4;    // above 48 degrees the sun's path is shallow, so a small angle error moves the time more

let fails = 0, checks = 0;
function fail(msg) { fails++; console.log('  FAIL ' + msg); }
const hm = h => { if (isNaN(h)) return '--:--'; const t = Math.round(((h % 24) + 24) % 24 * 60); return String(Math.floor(t / 60) % 24).padStart(2, '0') + ':' + String(t % 60).padStart(2, '0'); };
const wrap = x => ((x + 12) % 24 + 24) % 24 - 12;

// ---------------------------------------------------------------- 1. method tables
console.log('1) method tables (angles in the app vs the documented conventions)');
for (const k of Object.keys(CONV)) {
  const m = APP.METH[k], c = CONV[k]; checks++;
  if (!m) { fail(k + ': method missing in the app'); continue; }
  for (const key of ['f', 'i', 'im', 'g']) if ((c[key] == null) !== (m[key] == null) || (c[key] != null && c[key] !== m[key])) fail(`${k}.${key}: app=${m[key]} expected=${c[key]}`);
  if ((c.d != null ? c.d : null) !== (m.d != null ? m.d : null)) fail(`${k}.d (Dhuhr offset): app=${m.d} expected=${c.d}`);
}
for (const k of Object.keys(APP.METH)) if (!CONV[k]) console.log(`  note: the app has a method "${k}" this test does not cover (add it to CONV)`);

// ---------------------------------------------------------------- 2. app vs reference
console.log(`2) app vs independent reference: ${CITIES.length} cities x ${DATES.length} dates x 6 prayers (tolerance ${TOL_MIN} min, ${TOL_HIGH_MIN} min above 48 degrees)`);
const worst = {};
let worstAll = { dev: 0, what: '' };
for (const [name, lat, lng, zone, method, am] of CITIES) {
  for (const [y, m1, d] of DATES) {
    const info = APP.tzInfo(zone, new Date(Date.UTC(y, m1 - 1, d, 12)));          // the same time-zone helper the app uses
    if (info.y !== y || info.m !== m1 - 1 || info.d !== d) { /* noon UTC can fall on another local date for far-east zones; use the local date the app reports */ }
    const app = APP.calc(info.y, info.m, info.d, lat, lng, info.off, method, am);
    const ref = reference(info.y, info.m, info.d, lat, lng, info.off, method, am);
    const tol = Math.abs(lat) > 48 ? TOL_HIGH_MIN : TOL_MIN;
    for (let p = 0; p < 6; p++) {
      checks++;
      const tag = `${name} ${info.y}-${String(info.m + 1).padStart(2, '0')}-${String(info.d).padStart(2, '0')} ${NAMES[p]}`;
      if (isNaN(app[p]) !== isNaN(ref[p])) { fail(`${tag}: app=${hm(app[p])} reference=${hm(ref[p])} (one of them has no result)`); continue; }
      if (isNaN(app[p])) { fail(`${tag}: no result (NaN) from both`); continue; }
      const dev = Math.abs(wrap(app[p] - ref[p])) * 60;
      if (!worst[name] || dev > worst[name].dev) worst[name] = { dev, tag: `${NAMES[p]} ${info.y}-${info.m + 1}-${info.d}` };
      if (dev > worstAll.dev) worstAll = { dev, what: tag };
      if (dev > tol) fail(`${tag}: app=${hm(app[p])} reference=${hm(ref[p])} (off by ${dev.toFixed(1)} min)`);
    }
    // sanity: strictly increasing order of the day (Isha may wrap past midnight at high latitude)
    checks++;
    const seq = [app[0], app[1], app[2], app[3], app[4], app[5]];
    for (let p = 1; p < 6; p++) if (!(seq[p] > seq[p - 1]) && !(p === 5 && Math.abs(lat) > 48)) { fail(`${name} ${info.y}-${info.m + 1}-${info.d}: ${NAMES[p]} (${hm(seq[p])}) is not after ${NAMES[p - 1]} (${hm(seq[p - 1])})`); break; }
  }
}
console.log('   largest difference per city (minutes):');
console.log('   ' + Object.keys(worst).map(k => `${k} ${worst[k].dev.toFixed(2)}`).join(' | '));
console.log(`   largest overall: ${worstAll.dev.toFixed(2)} min  (${worstAll.what})`);

// ---------------------------------------------------------------- 3. Egypt daylight saving
console.log("3) Egypt's built-in daylight-saving rule vs the system time-zone database");
function intlParts(zone, ms) {
  const o = {}; new Intl.DateTimeFormat('en-US', { timeZone: zone, hour12: false, year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric', second: 'numeric' })
    .formatToParts(new Date(ms)).forEach(p => { o[p.type] = p.value; });
  const u = Date.UTC(+o.year, o.month - 1, +o.day, +o.hour % 24, +o.minute, +o.second);
  return { y: +o.year, m: o.month - 1, d: +o.day, off: Math.round((u - Math.floor(ms / 1000) * 1000) / 36e5 * 4) / 4 };
}
const julyOff = intlParts('Africa/Cairo', Date.UTC(2026, 6, 15)).off;
if (julyOff !== 3) {
  console.log(`   SKIPPED: this machine's time-zone data has no Egyptian daylight saving (July offset = ${julyOff}); update Node/ICU/tzdata to run this check`);
} else {
  let n = 0, bad = 0;
  for (let ms = Date.UTC(2024, 0, 1); ms < Date.UTC(2031, 0, 1); ms += 3600e3 * 3) {   // every 3 hours for 7 years: catches the exact switch hour
    const x = APP.egyInfo(new Date(ms)), y = intlParts('Africa/Cairo', ms); n++;
    if (x.off !== y.off || x.y !== y.y || x.m !== y.m || x.d !== y.d) { if (bad++ < 5) fail(`Cairo at ${new Date(ms).toISOString()}: app offset=${x.off} date=${x.y}-${x.m + 1}-${x.d}, system offset=${y.off} date=${y.y}-${y.m + 1}-${y.d}`); }
  }
  checks++; if (bad > 5) fail(`... and ${bad - 5} more Cairo mismatches`);
  console.log(`   compared ${n} instants, ${bad} mismatches`);
}

// ---------------------------------------------------------------- 4. optional real timetables
const refFile = path.join(__dirname, 'prayer-reference.json');
if (fs.existsSync(refFile)) {
  const list = (JSON.parse(fs.readFileSync(refFile, 'utf8')).cases || []);
  console.log(`4) published timetables in tools/prayer-reference.json: ${list.length} case(s)`);
  for (const c of list) {
    const info = APP.tzInfo(c.zone, new Date(Date.UTC(...c.date.split('-').map((v, i) => i === 1 ? +v - 1 : +v), 12)));
    const app = APP.calc(info.y, info.m, info.d, c.lat, c.lng, info.off, c.method, c.am || 1), tol = c.tolerance_min != null ? c.tolerance_min : 2;
    c.times.forEach((t, p) => {
      if (t == null) return; checks++;
      const [h, m] = t.split(':').map(Number), dev = Math.abs(wrap(app[p] - (h + m / 60))) * 60;
      if (dev > tol) fail(`${c.name} ${c.date} ${NAMES[p]}: app=${hm(app[p])} published=${t} (off by ${dev.toFixed(1)} min, allowed ${tol})`);
    });
  }
} else console.log('4) no tools/prayer-reference.json - skipped');

console.log(`\n${checks} checks, ${fails} failed`);
if (fails) { console.log('FAILED'); process.exit(1); }
console.log('OK');
