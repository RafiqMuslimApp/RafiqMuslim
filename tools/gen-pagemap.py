#!/usr/bin/env python3
"""يولّد خريطة صفحات المصحف الحقيقية (604 صفحة) ويدمجها داخل index.html ليعمل الترقيم بدون إنترنت.

الاستخدام (في Termux: pkg install python):
    python3 tools/gen-pagemap.py                    # يحمّل من api.alquran.cloud ويدمجها
    python3 tools/gen-pagemap.py --from-file q.json # من ملف محمّل مسبقًا (نفس صيغة quran-uthmani)

يتحقق السكربت من: 604 صفحة، ترتيب تصاعدي صارم، وصفحات بدايات السور المعروفة، قبل أن يكتب أي شيء.
"""
import json, re, sys, urllib.request, os

HTML = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "www", "index.html")
URL = "https://api.alquran.cloud/v1/quran/quran-uthmani"
# صفحة بداية كل سورة في مصحف المدينة (حفص) — للتحقق فقط
SURAH_START_PAGE = [1,2,50,77,106,128,151,177,187,208,221,235,249,255,262,267,282,293,305,312,322,332,342,350,359,367,377,385,396,404,411,415,418,428,434,440,446,453,458,467,477,483,489,496,499,502,507,511,515,518,520,523,526,528,531,534,537,542,545,549,551,553,554,556,558,560,562,564,566,568,570,572,574,575,577,578,580,582,583,585,586,587,587,589,590,591,591,592,593,594,595,595,596,596,597,597,598,598,599,599,600,600,601,601,601,602,602,602,603,603,603,604,604,604]

def load():
    if len(sys.argv) > 2 and sys.argv[1] == "--from-file":
        return json.load(open(sys.argv[2], encoding="utf-8"))
    print("تحميل البيانات من", URL)
    with urllib.request.urlopen(URL, timeout=60) as r:
        return json.loads(r.read().decode("utf-8"))

def build(j):
    st = [None] * 604
    for su in j["data"]["surahs"]:
        for ay in su["ayahs"]:
            q = ay["page"] - 1
            c = st[q]
            if c is None or su["number"] < c[0] or (su["number"] == c[0] and ay["numberInSurah"] < c[1]):
                st[q] = [su["number"], ay["numberInSurah"]]
    return st

def validate(st):
    errs = []
    if len(st) != 604 or any(x is None for x in st):
        errs.append("عدد الصفحات ليس 604 أو توجد صفحة فارغة")
        return errs
    for i in range(1, 604):
        a, b = st[i - 1], st[i]
        if not (b[0] > a[0] or (b[0] == a[0] and b[1] > a[1])):
            errs.append("ترتيب غير صحيح عند الصفحة %d" % (i + 1))
    if st[0] != [1, 1]:
        errs.append("الصفحة 1 يجب أن تبدأ من 1:1")
    if st[1] != [2, 1]:
        errs.append("الصفحة 2 يجب أن تبدأ من 2:1 (بداية البقرة)")
    for s in range(1, 115):
        p = SURAH_START_PAGE[s - 1]
        # السورة يجب أن تبدأ في هذه الصفحة: إما بداية الصفحة نفسها أو بين بداية هذه الصفحة وبداية التي بعدها
        a = st[p - 1]
        nxt = st[p] if p < 604 else [115, 1]
        ok = (a[0] < s or (a[0] == s and a[1] == 1)) and (nxt[0] > s or (nxt[0] == s))
        if not ok:
            errs.append("سورة %d لا تبدأ في الصفحة %d" % (s, p))
    return errs

def main():
    st = build(load())
    errs = validate(st)
    if errs:
        print("فشل التحقق، لم يُعدَّل أي ملف:")
        for e in errs[:20]:
            print(" -", e)
        sys.exit(1)
    tag = '<script type="application/json" id="data-pagemap">' + json.dumps(st, separators=(",", ":")) + "</script>\n"
    t = open(HTML, encoding="utf-8").read()
    if 'id="data-pagemap"' in t:
        t = re.sub(r'<script type="application/json" id="data-pagemap">.*?</script>\n?', lambda m: tag, t, count=1, flags=re.S)
    else:
        k = t.index('<script type="application/json" id="data-adhkar">')  # بيانات المصحف صارت في www/data/quran.json
        t = t[:k] + tag + t[k:]
    open(HTML, "w", encoding="utf-8").write(t)
    print("تم: دُمجت خريطة 604 صفحة داخل index.html (البقرة تبدأ من الصفحة 2).")

main()
