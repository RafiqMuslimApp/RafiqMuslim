# Rafiq Muslim — source handoff (v1.4.9-Oliver-83, versionCode 99)

This archive is the Android app **source only**. It does not contain the signing keystore, `local.properties`, Gradle caches, or any built APK.

## Build

```
# put your own keystore + local.properties (sdk.dir) in place first
./gradlew assembleRelease \
  -PRELEASE_STORE_FILE=/path/to/your.jks \
  -PRELEASE_STORE_PASSWORD=... \
  -PRELEASE_KEY_ALIAS=... \
  -PRELEASE_KEY_PASSWORD=...
```

The web UI lives in `app/src/main/assets/www/` and is plain HTML/CSS/JS (no bundler). Open `index.html` from that folder in a browser to preview; the app-specific native bridge is stubbed by `RafiqCommunity` when previewing outside the APK.

## Changes since Oliver-79

### Facebook sign-in removed

The Facebook sign-in was taken out of the app completely, not hidden:

- `app/src/main/java/app/rafiq/muslim/FacebookSignIn.java` deleted.
- `app/src/main/res/values/facebook_signin.xml` deleted.
- `NativeAuthUi.java` — the Facebook button, its builder and its two call sites removed; the Google and email paths are untouched.
- `MainActivity.java` — the `rafiqmuslim://auth/facebook` deep-link handling removed from `onNewIntent` and `onCreate`.
- `SupabaseAuth.java` — the `facebook_session` op and its handler removed.

Google sign-in and email sign-in are exactly as they were.

### Mention picker and chat bars

- The @mention picker is an overlay above the composer: opaque capsule, rounded, with its own shadow, and the chat visible only around its edges.
- The message list now runs behind the header row and behind the composer row, so no background band shows above or below; the header capsules and the composer capsules sit on top of the chat.
- The @name capsule inside your own messages is white on a translucent white capsule so it stays readable on the green bubble.

## What this build adds

### 1. «لوحة المتسابقين» tab (leaderboard + challenges)

New files:

- `app/src/main/assets/www/lb.js` — leaderboard route: ranked list, top-three podium, daily/weekly challenges, rules capsules, celebration for top three, participant sheet, share-rank, activity hooks, time clock.
- `app/src/main/assets/www/lb.css` — styles for the above, including dark/midnight themes.

Edited files:

- `app/src/main/assets/www/index.html` — `lb.css` + `lb.js` includes, `V.lb`, `NW_PAGE.lb`, `IC.lb` (medal icon), `NAVFILL.lb` (filled variant), `TABS` gains `["lb","المتسابقون","lb"]`, menu entry «المسابقات», `__rmLocked` extended with `lb` and `coHub` so the tab is hidden with the same condition used by الختمة/الطقس/الودجت, and the bottom nav rebuilt as `‹ [scroller] ›`.
- `app/src/main/assets/www/community.js` — two activity hooks: `RMLB.act('quran_page')` on wird log, `RMLB.act('tasbih')` on tasbih add.

Points are computed server-side only. The client never sends a point amount; it sends an event name and the worker decides whether the event counts (see below).

### 2. Bottom navigation bar

- 7 items, each sized to its own label (`padding:4px 9px`, `min-width:48px`), gap 16px (12px at 320px width), no shrinking.
- Horizontal scroll with `‹` / `›` arrows; the selected item is scrolled to the center on every render; edge fade shows there is more content.
- Arrow state disables at each end. RTL-aware (uses `scrollLeft` sign as Chrome does in RTL).

## Backend (Cloudflare Worker `rafiq-community`)

`worker.mjs` gained these ops, each registered in `shape`, `READ_CREDIT` / `WRITE_CREDIT`, the `readonly` set, **and** the native allowlist in `CommunityChannel.java` (an op missing from that allowlist is dropped silently on the device):

| op | kind | purpose |
| --- | --- | --- |
| `lbState` | read | board + my rank + challenge state |
| `lbStart` | write | user pressed «ابدأ التحدي» (required before a challenge counts) |
| `lbInc` | write | progress increment (e.g. salawat count) |
| `lbDone` | write | challenge completion; returns 409 `not_started` without a prior `lbStart` |
| `lbUser` | read | another participant's profile/achievements |
| `lbAct` | write | activity event (quran page, tasbih, listening, screen open…) |
| `lbTick` | write | time claim, at most 60 minutes per claim |

### D1 tables (created on the existing `rafiq-community` database)

```sql
CREATE TABLE IF NOT EXISTS lb_events(
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id TEXT NOT NULL, ch_id TEXT NOT NULL, ref TEXT NOT NULL,
  points INTEGER NOT NULL, ts INTEGER NOT NULL, UNIQUE(user_id, ref));
CREATE TABLE IF NOT EXISTS lb_starts(
  user_id TEXT NOT NULL, ref TEXT NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY(user_id, ref));
CREATE TABLE IF NOT EXISTS lb_progress(
  user_id TEXT NOT NULL, ref TEXT NOT NULL, n INTEGER NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY(user_id, ref));
CREATE TABLE IF NOT EXISTS lb_time(
  user_id TEXT PRIMARY KEY, last_ts INTEGER, acc REAL);
CREATE INDEX IF NOT EXISTS lb_events_ts ON lb_events(ts);
CREATE INDEX IF NOT EXISTS lb_events_user ON lb_events(user_id);
```

`UNIQUE(user_id, ref)` is what makes double counting impossible: a challenge completion or an activity event can be credited once per `ref` (e.g. `kahf:2026-W52`).

### Points configuration (single place, top of `worker.mjs`)

```js
const LB_TIME={perMinute:5/30,maxClaimMs:60*60000};   // 30 minutes of real activity = 5 points
const LB_POINTS={
 quran_page:{points:5,gap:8000},
 verse_image:{points:10,gap:60000},
 listen:{points:5,gap:55000},
 adhkar_morning:{points:20,gap:3600000},
 adhkar_evening:{points:20,gap:3600000},
 tasbih:{points:5,gap:30000},
 khatma_part:{points:100,gap:600000},
 activity:{points:1,gap:45000}
};
```

`gap` is a server-side minimum interval in milliseconds per user per event type, measured on the server clock. There are no daily caps: more activity earns more points, but the server refuses events that arrive faster than `gap`, and refuses time claims larger than `maxClaimMs` (60 minutes) per call.

Challenges (`LB_CHALLENGES`, 7 entries) carry `points`, `period` (`day`/`week`) and `auto`:

| id | title | points | period | auto |
| --- | --- | --- | --- | --- |
| `quran_wird` | ورد القرآن اليومي | 50 | day | no |
| `adhkar_morning` | أذكار الصباح | 20 | day | no |
| `adhkar_evening` | أذكار المساء | 20 | day | no |
| `salawat100` | الصلاة على النبي ١٠٠ مرة | 30 | day | no |
| `khatma_part` | جزء في الختمة | 100 | day | **yes** |
| `kahf` | سورة الكهف يوم الجمعة | 100 | week | no |
| `streak7` | سبعة أيام متتالية | 150 | week | no |

`khatma_part` is credited automatically by the server inside the existing `case 'part'` path when a khatma part transitions to `done`. It cannot be self-reported.

**Known limitation, stated honestly:** every challenge except `khatma_part` is triggered by the client telling the worker it happened. The worker enforces one credit per period and a minimum gap, but it cannot verify that the user really read the page. Making these server-verifiable would need the content itself to be served by the worker with signed progress tokens; that is not in this build.

## Verification done before this archive

- Two real test accounts against the live worker: double completion awarded 0, `lbDone` without `lbStart` returned 409 `not_started`, a 30-minute time claim awarded 5 points and an immediate second claim awarded 0, a 20-event spam burst awarded 0.
- All test rows were deleted from `lb_events`, `lb_starts`, `lb_progress`, `lb_time` before packaging. The tables ship empty.
- Built APK assets were diffed against this source tree (`index.html`, `lb.js`, `lb.css`, `community.js` all identical).
- Rendered at 360px and 320px width: home, khatma, leaderboard; nav tap round trip home → leaderboard → khatma → leaderboard → home with the correct item selected each time and no page errors.


## Mosques map fix (same build)

The nearby-mosques page was already built on free, keyless sources, but the data call was failing: all three public Overpass mirrors the client used were down or refusing requests (connection refused / 504 / 504), so the page always ended in «تعذّر تحميل بيانات المساجد» while the map tiles themselves loaded fine.

What the page uses (all free, no key, no billing):

- Map: the app's own slippy map (Web Mercator, no SDK), tiles from CARTO Voyager raster over OpenStreetMap data, with `© OpenStreetMap © CARTO` attribution.
- Mosque data: OpenStreetMap via Overpass (`amenity=place_of_worship` + `religion=muslim`, `building=mosque`, `amenity=mosque`).
- Name search: Overpass name regex plus Nominatim.
- Walking route: OSRM foot profile at `routing.openstreetmap.de`; when it fails the map draws a straight dashed line instead.

Fix in this build:

- New Worker route `GET /v1/mq?lat=&lng=&r=` in `worker.mjs` (`mqNear`, `mqUpstream`). It queries four Overpass mirrors server-side with a 9 s timeout each, normalizes the elements, and caches the result in D1 table `mq_cache(k TEXT PRIMARY KEY, ts INTEGER, data TEXT NOT NULL)` for 30 days. Cache key is the coordinate rounded to two decimals plus the radius bucket, so neighbouring users share one upstream call.
- The client now asks the Worker first (`MQ_W + "/v1/mq?lat=...&lng=...&r=..."`) and keeps the direct Overpass mirrors as a fallback (`mqMirrors`). Radius still escalates 2 → 5 → 12 → 25 km until at least five mosques are found.
- The selected mosque's name is drawn as a label beside its pin, clamped inside the map bounds.
- The external «فتح في الخرائط» link was removed: directions stay inside the app (route line, distance, walking time, compass direction, map framed on both points). The app contains no Google Maps links or intents for this page.

Verification: `GET /v1/mq?lat=31.2001&lng=29.9187&r=2000` returned `src:"overpass"` with 27 mosques, then `src:"cache"` in 137 ms; nearest named results were مسجد المتيم (615 m), مسجد العارف بالله سيدي مفرح (676 m), مسجد المواساة (1070 m). Rendered at 360 px: list of 27, pins on the map, name label on the selected pin, user dot, drawn walking route, card showing ٩٩٠ م / ١٣ د / غرب.


### Map tiles: watermark fix (Oliver-72)

The tiles previously came from CARTO (`basemaps.cartocdn.com`). CARTO now serves keyless requests a blank tile stamped «API KEY REQUIRED · carto.com/basemaps/apikey», which showed as a watermark across the map. The tile source is now OpenStreetMap's own keyless servers:

- `https://tile.openstreetmap.org/{z}/{x}/{y}.png` (primary)
- `https://tile.openstreetmap.de/{z}/{x}/{y}.png` (fallback)

No API key, no billing, no watermark; attribution line reads «© OpenStreetMap contributors» (and OpenStreetMap.de when that server serves). The Esri fallback was removed for the same reason. In dark/midnight themes the light tiles are dimmed with a CSS filter (`invert(1) hue-rotate(180deg) brightness(.88)`) so the map is not a white rectangle at night.

Verified after the switch: all 15 tile requests in a render went to `tile.openstreetmap.org`, the rendered map shows no watermark, and the attribution line is clean. The route line in that render came from `routing.openstreetmap.de` (OSRM foot profile) and drew as a 44-vertex solid polyline with no dash pattern, i.e. the real walking route and not the straight-line fallback.


### Mosque name search: street results rejected (Oliver-73)

Searching a mosque name could return a *street* named after the mosque (for example «شارع مسجد القويري» in العجمي), shown with a mosque pin and labelled «مسجد».

Cause: `mqFromNom` requested Nominatim with `format=jsonv2`, which returns `category`, but the filter tested `r.class` (the jsonv1 field), so the street filter never matched anything. Any Nominatim result whose name contained «مسجد» was then accepted, and `mqType()` labels an unknown name «مسجد».

Fix in `mqFromNom`: filter on `r.category` (falling back to `r.class`), drop highway/place/boundary/waterway/natural/landuse/railway/aeroway/barrier/man_made/leisure/shop/tourism/historic/office/craft/emergency/power/route/military results, keep only `amenity=place_of_worship|mosque` from the amenity category, and reject names starting with شارع/طريق/ميدان/حي/كوبري/محطة/ميناء/مطار/سوق/مول unless the object is explicitly a mosque.

Verified: «مسجد القويري» now returns «لا توجد نتائج» with the honest message instead of a street, and a normal name search («المتيم» → مسجد المتيم) still works.


### Mosques: Egypt-wide import, curated names, and the startup data fix (Oliver-74)

**Imported mosque set.** The worker now serves nearby mosques from D1 table `mq_all` instead of calling Overpass per request:

```sql
CREATE TABLE mq_all(id INTEGER PRIMARY KEY AUTOINCREMENT, osm TEXT NOT NULL UNIQUE,
  lat REAL NOT NULL, lng REAL NOT NULL, name TEXT NOT NULL DEFAULT '',
  name_ar TEXT NOT NULL DEFAULT '', addr TEXT NOT NULL DEFAULT '', city TEXT NOT NULL DEFAULT '',
  src TEXT NOT NULL DEFAULT 'osm', at INTEGER NOT NULL);
CREATE INDEX mq_all_geo ON mq_all(lat,lng);
```

Source: OpenStreetMap via Overpass, area query `area["ISO3166-1"="EG"][admin_level=2]` with `amenity=place_of_worship` + `religion=muslim`, `building=mosque`, `amenity=mosque`. Result: **2,606 mosques**, **1,429 named**, **1,177 unnamed**. Import time end to end (fetch + 13 batched inserts): about 4 seconds; the D1 database is 2.8 MB. Inside the Egypt box (`MQ_BOX`) `/v1/mq` answers from `mq_all`; outside it falls back to Overpass, and the old 30-day Overpass cache stays as a second fallback.

**Curated names** (`mq_named`) layer on top: a row is `(lat, lng, name, src='app', by, at)`. The client matches by coordinates: within 30 m of an unnamed OSM element the curated name fills it in and the marker stays one; if the OSM element has its own name, OSM wins. The UI says so: the card shows «الاسم من قائمة رفيق — أضافه أحد المستخدمين، وليس من بيانات OpenStreetMap» and the list row carries a «بيانات رفيق» tag. Seeded with مسجد القويرى at 31.1069559, 29.7825429, supplied by the app owner. No name in this build comes from Google.

**Startup data fix.** `aysFBoot()` used to call `aysFAuto()`, which downloaded the whole display-font family from `cdn.jsdelivr.net` on every cold start: 67 requests, 2.24 MB in the first minute. It now only registers fonts already cached on the device; a font is downloaded when the user picks it. Measured on a cold start at 360 px: before 73 requests / 2,243,680 bytes, after 6 requests / ~85 KB of API traffic and zero font downloads.


### Image loading and caching (Oliver-75)

Twelve more `<img>` tags in `community.js` (feed photos, avatars, channel avatars, story blur) now carry `loading="lazy" decoding="async"`, so they are requested when they approach the viewport instead of at render time. Images served by the worker (`/v1/i/...`) already send `Cache-Control: public, max-age=31536000, immutable`, so a second visit reuses the device cache instead of re-downloading. Map tiles were already created only when the mosques map mounts; a cold start makes zero tile requests.


### Mentions in group chat (Oliver-76)

- **Picker (new).** Typing `@` in the chat composer opens a list of the group's members (round avatar, name and `@username`) above the input, filtered as you type. Tapping a member inserts `@username ` and closes the list. Implemented in `community.js` (`#co-msug` panel, members read from `window.__coMembers`, which the chat page sets from `d.group.members`); styles in `community.css` (`.co-msug`, `.co-msi`, `.co-msav`). Avatars use the app's own `av()` renderer, so a member without a picture gets the app fallback.
- **Capsule (new).** `hl()` renders each `@username` as `<b class="co-mention" data-muser="<id>">@username</b>`; the CSS gives it a translucent capsule tinted with the app green (and a light green variant in dark/midnight). Only the name is wrapped.
- **Tap → profile (new).** A capture-phase click handler on `.co-mention` opens that member's profile and stops the event so the message's own tap action does not fire. The profile is opened through the app's existing `data-co="profile:<id>"` route.
- **Server side (already existed).** `send` extracts up to 10 `@username` mentions and calls `pushMentions`, which sends a push «<sender> ذكرك في «ختمة»» to each mentioned member's registered devices.

Verified end to end in «ختمة التجربة»: a real message (seq 126) mentioning `@Oliver` was posted by the test account, the picker listed the three members and inserted the right username, the capsule rendered around the name only, and tapping it opened the profile page.


### Facebook sign-in scaffolding (Oliver-79)

Everything is in place except the Meta app itself, and the button stays hidden until that exists.

- `res/values/facebook_signin.xml` holds `facebook_app_id` (empty today). While it is empty, `FacebookSignIn.isConfigured()` is false and no Facebook button is drawn, so nothing looks live.
- `FacebookSignIn.java`: builds `https://<project>.supabase.co/auth/v1/authorize?provider=facebook&redirect_to=rafiqmuslim://auth/facebook&scopes=email,public_profile` and opens it with `ACTION_VIEW` (the device browser or a custom tab). Facebook therefore shows its own login form — no existing Facebook session or cookie is required — and Supabase returns to the app with the session tokens in the URL fragment. `handle(Uri)` parses them; tokens that arrive while no window is waiting are kept for the next open.
- `SupabaseAuth`: new op `facebook_session` verifies the access token against `/auth/v1/user` before installing the session (same `installSession` path as e-mail and Google). The App Secret never exists in the app; Supabase performs the code exchange.
- `NativeAuthUi`: `facebookButton()` draws the Facebook blue (#1877F2) button with the white “f” mark, 52dp tall and 16dp corners like the Google and e-mail buttons, and `addFacebookButton()` adds it right after Google on both sign-in screens — only when configured.
- `MainActivity`: `rafiqmuslim://auth/facebook` is consumed natively in `onNewIntent`/`onCreate` and never reaches the WebView.

Still required before it can work: a Meta app (Consumer), Facebook Login product with the redirect `https://ckmbfenmlsdsrhttfvdq.supabase.co/auth/v1/callback`, App ID in `facebook_signin.xml`, App ID + Secret in Supabase → Authentication → Providers → Facebook, and Live mode with a working public privacy-policy URL (the site's `privacy-policy.html` link currently returns 404).

## Notes

- Nothing outside the leaderboard feature was changed: prayer, Quran, sync, assistant and notification/FCM config are untouched, and the existing Supabase project is not used by these routes.
- The app's own religious text files are the only source of religious content in the new UI; the challenge titles and the rules text describe actions, they do not quote scripture.
