# تفعيل «المتابعة باستخدام Google» — ما عليك تنفيذه أنت

الكود جاهز داخل المشروع. الزر يعمل فقط بعد الخطوات التالية (لم يُغيَّر أي إعداد حيّ في Google أو Supabase). حتى تنتهي منها يظهر الزر رسالة «لم يُجهَّز بعد» ولا يُرسل شيئًا.

## 1) Google Cloud Console (Credentials)
1. **شاشة الموافقة (OAuth consent screen):** أكملها، وللجمهور العام انقلها إلى **In production**؛ وفي وضع Testing يدخل فقط الحسابات التي تضيفها كـ Test users.
2. أنشئ **OAuth client ID** من نوع **Web application** (هذا هو المهم). انسخ منه **Client ID** و**Client secret**.
   - أضف في Authorized redirect URIs: `https://ckmbfenmlsdsrhttfvdq.supabase.co/auth/v1/callback`
3. أنشئ **OAuth client ID** من نوع **Android**:
   - Package name: `app.rafiq.muslim`
   - SHA-1: بصمة مفتاح توقيع النسخة التي سيثبّتها المستخدمون (الـ release keystore):
     `keytool -list -v -keystore rafiq-muslim-release.jks -alias <ALIAS>`
   - لتجربة نسخة debug أنشئ Android client ثانيًا ببصمة SHA-1 الخاصة بالـ debug keystore.
   - (لا تضع Client ID الخاص بـ Android في المشروع، يكفي أن يكون موجودًا في Google Cloud.)

## 2) Supabase Dashboard ← Authentication ← Providers ← Google
- فعّل **Enable Sign in with Google**.
- **Client IDs:** الصق **Web** client ID.
- **Client Secret:** الصق سرّ الـ Web client.
- اترك **Skip nonce checks** مُطفأً (التطبيق يرسل nonce مع كل محاولة).
- تأكد أن تسجيل المستخدمين الجدد مسموح (Allow new users to sign up).
- ملاحظة: إن كان لصاحب الحساب حساب بريد/كلمة مرور بنفس بريد Gmail المؤكَّد، يربطه Supabase تلقائيًا بنفس المستخدم وتبقى بياناته ومزامنته كما هي.

## 3) داخل المشروع (تم: الـ Web client ID موضوع في الملف)
- افتح `app/src/main/res/values/google_signin.xml` والصق **Web client ID** (النص الذي ينتهي بـ `.apps.googleusercontent.com`) داخل `google_web_client_id`. هو معرّف عام وليس سرًّا.
- أعد بناء التطبيق وثبّته.

## 4) اختبار سريع
جرّب على هاتف فيه حساب Google: دخول بحساب جديد ← تسجيل خروج ← دخول بنفس الحساب ← ملاحظة بقاء المزامنة، ثم دخول بحساب بريد/كلمة مرور للتأكد أنه لم يتغيّر.
