# رفيق المسلم — السورس الكامل

تطبيق أندرويد (WebView + طبقة أصلية) لتطبيق «رفيق المسلم»: مواقيت الصلاة والأذان، المصحف والتلاوات،
الأذكار، الختمة الجماعية والمحادثة بين الأعضاء، القناة، والقصص.

## المحتوى
- `app/` — مشروع أندرويد الكامل:
  - `app/src/main/java/app/rafiq/muslim/` — كود جافا (الأذان، المصحف، الختمة، الإشعارات، التحديث الذاتي…)
  - `app/src/main/assets/www/` — واجهة التطبيق (HTML/CSS/JS) وصور القراء (٢٣٠ صورة) والخطوط
  - `app/src/main/res/` — الموارد والأيقونات
  - `app/google-services.json` — إعدادات Firebase العميلة (مطلوبة للبناء، وهي بيانات عميل عادية تظهر داخل التطبيق)
- `community-worker/` — كود Cloudflare Worker الخاص بالمجتمع (الختمة/الشات/القناة). **تنبيه:** الملف الموجود هنا نسخة جزئية قديمة، والمصدر الحقيقي هو الكود المنشور على Cloudflare (اقرأ `community-worker/README-DEPLOY.md`).
- `supabase/` — سكربتات قاعدة البيانات
- `docs/` — ملاحظات الإعداد
- `gradle/`, `build.gradle`, `settings.gradle`, `gradlew` — نظام البناء

## البناء
1. نزّل JDK 17 و Android SDK (compileSdk 34).
2. اعمل ملف `local.properties` فيه مسار الـSDK:
   ```
   sdk.dir=/path/to/android-sdk
   ```
3. ضع ملف التوقيع بتاعك (`keystore`) — **مش موجود في الأرشيف لأسباب أمنية**.
4. ابنِ النسخة الموقّعة:
   ```
   ./gradlew assembleRelease \
     -PRELEASE_STORE_FILE=/path/to/your.jks \
     -PRELEASE_STORE_PASSWORD=... \
     -PRELEASE_KEY_ALIAS=... \
     -PRELEASE_KEY_PASSWORD=...
   ```
   الناتج: `app/build/outputs/apk/release/app-release.apk`
5. للتجربة السريعة بدون توقيع: `./gradlew assembleDebug`

## ملاحظات
- **لازم نفس مفتاح التوقيع** ونفس `applicationId` (`app.rafiq.muslim`) عشان التحديث يتركّب فوق النسخة القديمة من غير ما بيانات المستخدم تضيع.
- `versionCode` لازم يزيد مع كل نسخة، وإلا أندرويد يرفض التركيب.
- التحديث الذاتي بيقرأ `update.json` من:
  `https://raw.githubusercontent.com/RafiqMuslimApp/RafiqMuslim/main/update.json`
- بيانات المستخدم محفوظة محليًا في `localStorage` على نفس العنوان `appassets.androidplatform.net` — **ممنوع تغيير `HOST` في `MainActivity`** وإلا البيانات تضيع.
- الأرشيف **مافيهوش** مفتاح التوقيع ولا `local.properties` ولا أي أسرار ولا مفاتيح خدمة.
