بسم الله — رفيق المسلم (app.rafiq.muslim) — حالة السورس: نسخة ١٧ (versionCode 17 / 1.4.5-Oliver5)
آخر نسخة مثبتة عند المستخدم: ١٤ (versionCode 14). ١٥ و١٦ اترفعوا على /dl/ بس المستخدم ركّب ١٤ فقط.

بنية المشروع
- التطبيق أندرويد أصلي (Java) + واجهة WebView كاملة في: app/src/main/assets/www/
  - index.html  (التطبيق الرئيسي، شاشات الأذان/القرآن/الإعدادات/الألعاب)
  - community.js / community.css  (قسم «الختمة»: المجموعات، الشات، الستوري، البروفايل، الإدارة)
  - lb.js / lb.css  (لوحة المتسابقين)
- الـworker على Cloudflare Workers: community-worker/worker.mjs + D1. المسار /v1/bridge هو اللي التطبيق بيكلمه.
- مسار التنزيل /dl/<name> (اللي فيه الأبك والملفات الصوتية) **موجود في الـworker المنشور مش في worker.mjs المحلي** — لو هتعدّل عليه، نزّل السكربت المنشور الأول (wrangler أو API) وضيفه للمشروع.
- بناء: ./gradlew assembleRelease بمفتاح التوقيع بتاع المستخدم (مش موجود في الزيب).

البنود المفتوحة — كل واحد بمكانه واللي اتجرب وفشل

١) خلية الصورة «فوق يمين» في منتقي الصور لا تُختار، وبدل ما تتحدد بيظهر شريط سكرول
   - المكان: app/src/main/java/app/rafiq/muslim/ImagePickerActivity.java
     · grid = new GridView(this) — سطر ٢٤٣، setNumColumns(3) — ٢٤٤، setStretchMode(STRETCH_COLUMN_WIDTH) — ٢٤٨، setPadding(0,px(8),0,px(4)) — ٢٥٠
     · grid.setOnItemClickListener — ٥٢٥
     · cell.setLayoutParams(new GridView.LayoutParams(cellPx, cellPx)) — ٧٦٨
   - اتجرب وفشل: grid.setSelection(-1) + setFocusable(false) + setFocusableInTouchMode(false) (سطر ٥٢٩-٥٣١). المشكلة لسه موجودة على الجهاز.
   - الفرضيات المرتبة: (أ) فيه حاوية/شيت فوق الـGridView بتسحب اللمسة في الحافة (drag-to-dismiss)، (ب) GridView بيبدأ سكرول لمجرد تجاوز touch slop لأن المحتوى مش محتاج سكرول، (ج) مقاس الخلية cellPx مش مطابق لعرض العمود بعد STRETCH_COLUMN_WIDTH فالخلية اليمين جزء منها خارج حدود الـGridView.
   - الحل المقترح (لسه متجربش): setOnTouchListener على grid ينده getParent().requestDisallowInterceptTouchEvent(true) عند ACTION_DOWN؛ grid.setVerticalScrollBarEnabled(false)؛ grid.setOverScrollMode(View.OVER_SCROLL_NEVER)؛ توحيد مقاس الخلية مع عرض العمود الفعلي (onMeasure أو setColumnWidth بعد الحساب).

٢) صوت الستوري مش بيشتغل (توست «مش قادر يشتغل الصوت»)
   - المكان: community.js — saudPlay() (حوالي سطر ١٤٧٣)، saudAbs() (١٤٧٢)، والاختيار saudPick() (١٤٧١).
   - الرابط اللي بيتشغّل: https://rafiq-community.rfyqalmslm60.workers.dev/dl/sa-t-afasy-001 (وكل المقاطع بنفس الشكل /dl/sa-t-*)
   - تشخيص مثبت من السيرفر: HTTP 200 · content-type: audio/mpeg · 252,086 بايت · MP3 سليم (يبدأ ID3/TALB) · **مفيش Accept-Ranges** · فيه content-disposition: attachment.
   - يعني الملف سليم والسيرفر بيرد — الفشل في التشغيل داخل WebView على أندرويد ١١.
   - الحل المقترح (لسه متجربش): إضافة دعم Range + Accept-Ranges: bytes لمسار /dl/ في الـworker، وإرجاع 206 Partial Content لما يجيله Range header.

٣) كبسولة الصوت في محرر الستوري مش بتتسحب ولا بتتكبر
   - المكان: community.js
     · saudViewChip(a) — حوالي سطر ١٤٩٣: بيرسم <div class="co-audiochip co-audiochip-v"> **بدون أي أحداث**.
     · saudBind() — ١٤٩٣+ : بيربط السحب والتكبير على #co-audiochip (شيب شاشة العرض) بس.
   - يعني اللي بيظهر في المحرر عنصر تاني خالص مالوش مستمعين. الحل: نده نفس منطق saudBind على عنصر المحرر (class co-audiochip-v)، وتخزين x/y/scale مع الستوري وحفظهم، وتطبيق نفس النِسَب في العرض النهائي.
   - اتجرب قبل كده على شيب العرض بس (سحب حر + pinch 0.7–2) ونجح في الكود.

٤) غلاف البروفايل لازم يبدأ من y=0 ويمرّ تحت الشريط الطاير
   - المكان: community.css (آخر الملف) — قواعد body.co-prof-page، و community.js — A.after (حوالي سطر ١٥٦٩) بيضيف/يشيل كلاس co-prof-page.
   - اللي اتعمل: body.co-prof-page #view{padding-top:0!important} + margin-top:0 للغلاف. اتقاس في المتصفح: padding-top بقى 0px.
   - لسه محتاج تأكيد على الجهاز: المسافة فوق الغلاف = صفر والأفاتار/الاسم مش متداخلين مع الشريط.

٥) كبسولة الفيديو في الشات (شرايط سوداء/حواف مش مدورة/زرار كبير)
   - المكان: community.css — آخر الملف، بلوك «كبسولة الفيديو»: .co-vd / .co-vd video / .co-vdplay / .co-vdmeta
   - سبب الشريط الأسود اللي كان: قاعدة أقدم كانت بتحدد width:min(240px,64vw) للفيديو جوه حاوية 260px. اتصلحت بـwidth:100%!important.
   - القياس في المتصفح: رأسي 260×340، أفقي 260×140، border-radius 20px، الزرار 44px، شريط المدة جوه الصورة.
   - لسه محتاج تأكيد على الجهاز في الشات الحقيقي (فردي وجروب).

٦) النبذة (bio) مش بتتحفظ في البروفايل
   - المكان: community.js — run(op,args,next) حوالي سطر ١٥٩٣ (فيه إعادة محاولة لـsaveProfile بعد 450ms)، ومعالج saveProfile، وتحديث d.formBio/formName/formUser على حدث input.
   - إصلاح سابق (نسخة ١٤) مكانش كفاية. المطلوب تشخيص: الـpayload الفعلي (op + الحقول + هل formBio فيه القيمة)، رد السيرفر (كود + رسالة)، هل القيمة اتكتبت في D1 (اقرا me بعد الطلب)، وهل الشاشة بتعيد القراءة من السيرفر ولا من الكاش.

قواعد لازم تلتزم بها
- ممنوع أي تغيير في مسار الأذان، ولا في تخزين التوكن (sessionStorage)، ولا في إعدادات prayer/Quran/sync/assistant/FCM، ولا في مشروع Supabase.
- أي نص ديني لازم يكون من ملفات التطبيق نفسها أو مصدر حقيقي مسمّى — ممنوع توليد نص ديني بالـAI.
- ممنوع أي نشر على السيرفر أو GitHub من غير إذن صريح من المستخدم.
- الشكل والأيقونات والألوان: ممنوع أي تغيير من غير أمر صريح منه.
- بيانات لوحة الإدارة (جهاز/نظام/IP/مدينة) تظهر في لوحة الإدارة بس — مش في التطبيق.
