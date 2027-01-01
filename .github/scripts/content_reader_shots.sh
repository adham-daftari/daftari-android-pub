#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — «محتوى بلا قارئ = مش موجود»: الدليل من الشاشة.
#
# ٥ شاشات: new-muslim ٤٠ · tibb ١٣ · topics ٢٠ · pray-05 ١٨ · pray-16 ٧.
# الحكم لكل شاشة **بمعيارها**، لأن الشاشات مش كلها بترسم عناوين:
#   names = كل مدخل ظاهر بعنوانه أو بأول ٢٠ حرف من متنه (tibb · p05 · p16)
#   count = العدّاد اللي الشاشة بتعرصه (new-muslim · topics) — بيرسم أيام/شبكة مش عناوين
# وفي الحالتين: «المحتوى محتاج مصدر» ظاهرة = FAIL.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/content-readers"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"
: > "$OUT/assets-check.txt"

adb wait-for-device
adb install -r apk/*.apk 2>&1 | tail -2
adb root >/dev/null 2>&1 || true
sleep 2; adb wait-for-device || true
adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true
SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
if [ "$SDK" -ge 33 ] 2>/dev/null; then adb shell pm grant com.daftari.app27 android.permission.POST_NOTIFICATIONS 2>&1 | tail -1; fi
adb shell am force-stop com.android.permissioncontroller >/dev/null 2>&1

cat > /tmp/daftari.xml <<'EOF'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="batteryDialogShown" value="true" />
    <int name="themeMode" value="1" />
    <!-- ٢٠ ديسمبر ٢٠٢٦ — الجهاز كان على الأرقام اللاتينية (ده الافتراضي في Prefs)،
         ففحص «الأرقام عربية» في إشعار نقص الكتاب كان بيفشل والسبب الإعداد مش الكود.
         التطبيق عربي، والفحص بيقيس إن الرقم بيمر على U.digits — فنجهّز الجهاز عربي. -->
    <!-- ٢٣ ديسمبر ٢٠٢٦ — **شيلنا `arabicDigits=true` من هنا.** اللقطات كانت بتفرض
         الأرقام الهندية، فالمراجعة شافت «٢٠ لتر» و«٠٫٠» و«٢٥ تصنيفًا» وحكمت إن التطبيق
         بيستخدم هندي. القاعدة: لاتيني في التطبيق كله، والهندي جوّه المصحف بس
         (`U.ayahNum`). الافتراضي في `Prefs.arabicDigits` = false، فاللقطات لازم تعكس
         الافتراضي ده مش إعداد مفروض. -->
</map>
EOF
adb push /tmp/daftari.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb shell "run-as com.daftari.app27 sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1

# الحزمة اللي على الجهاز بالحرف: بنقرا الـJSON من الـAPK نفسه
for f in new-muslim tibb topics pray-05 pray-16; do
  unzip -p apk/*.apk "assets/library2/$f.json" > "/tmp/$f.json" 2>/dev/null
  echo "$f: $(stat -c%s /tmp/$f.json 2>/dev/null || echo 0) bytes" >> "$OUT/assets-check.txt"
done

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1; }

# يفتح المسار، ويجمع نصوص الشاشة وهو بيسكرول لحد ما النص يبطّل يزيد.
collect() { # $1 route · $2 prefix
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
  adb shell "am start -n com.daftari.app27/com.daftari.app.MainActivity --es route '$1'" >/dev/null 2>&1
  sleep 9
  local acc="$OUT/$2-texts.txt"; : > "$acc"
  local prev=0 n=0
  while [ "$n" -lt 14 ]; do
    dump "$OUT/$2-$n.xml"
    python3 - "$OUT/$2-$n.xml" "$acc" <<'PY'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='replace').read()
texts = [t for t in re.findall(r'text="([^"]*)"', xml) if t.strip()]
try:
    seen = set(open(sys.argv[2], encoding='utf-8').read().splitlines())
except Exception:
    seen = set()
with open(sys.argv[2], 'a', encoding='utf-8') as fh:
    for t in texts:
        if t not in seen:
            fh.write(t.replace('\n', ' ') + '\n'); seen.add(t)
PY
    cur=$(wc -l < "$acc")
    if [ "$n" = "0" ]; then cp "$OUT/$2-0.xml" "$OUT/$2.xml"; adb exec-out screencap -p > "$OUT/$2.png"; fi
    [ "$cur" = "$prev" ] && break
    prev=$cur
    adb shell input swipe 360 1900 360 700 300 >/dev/null 2>&1
    sleep 2
    n=$((n+1))
  done
  echo "collected $2: lines=$cur dumps=$((n+1))"
}

collect PrayNewMuslim new-muslim
collect DhikrTibb tibb
collect PrayTopics topics
collect P05AdhanTrainer p05
collect P16Istikhara p16
# ٢٠ ديسمبر ٢٠٢٦ — PrayWater: ٤ إصلاحات من fcd3cbe محتاجة إثبات بصري (نص البخاري ٢٠١ ·
# زرار «−» كامل · تباين السطور ١٠٫٤:١ · الرسمين مش فاضيين).
collect PrayWater praywater
# وDuaScreen: عدّاد «٧ آية» ← «٧ آيات» (٣–١٠ جمع).
collect DuaScreen dua

# ٢٠ ديسمبر ٢٠٢٦ — عيّنة تحويل لوحة B4: ٣ شاشات من العائلات الكبيرة (مال · نظام · قرآن).
# الغرض مقارنة قبل/بعد، مش حكم آلي — اللقطات بتروح في الـartifact.
for pair in "Money04:money04" "Sys28:sys28" "Quran01:quran01"; do
  R="${pair%%:*}"; N="${pair##*:}"
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
  adb shell "am start -n com.daftari.app27/com.daftari.app.MainActivity --es route '$R'" >/dev/null 2>&1
  sleep 7
  adb exec-out screencap -p > "$OUT/$N.png"
  dump "$OUT/$N-0.xml"
  python3 - "$OUT/$N-0.xml" > "$OUT/$N-texts.txt" <<'PYTXT'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='replace').read()
for t in re.findall(r'text="([^"]*)"', xml):
    if t.strip(): print(t.replace('\n', ' '))
PYTXT
  echo "sample $N: lines=$(wc -l < "$OUT/$N-texts.txt")"
done

# ٢٠ ديسمبر ٢٠٢٦ — «البخاري ومسلم ناقصين بصمت»: الكتاب الناقص لازم يقول إنه ناقص،
# والأرقام جوه الإشعار عربية. الفهرس بيعرض «صحيح البخاري (٧٥٨٠ · ناقص)»،
# والنقر عليه بيعرض `book_status.notice` من flags.json.
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb shell "am start -n com.daftari.app27/com.daftari.app.MainActivity --es route 'HadithIndexScreen'" >/dev/null 2>&1
sleep 9
dump "$OUT/hadith-index-0.xml"
adb exec-out screencap -p > "$OUT/hadith-index.png"
python3 - "$OUT/hadith-index-0.xml" > "$OUT/hadith-index-texts.txt" <<'PYTXT'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='replace').read()
for t in re.findall(r'text="([^"]*)"', xml):
    if t.strip(): print(t.replace('\n', ' '))
PYTXT
# النقر من الـdump نفسه — مش بإحداثيات ثابتة ممكن تتزح.
TAP=$(python3 - "$OUT/hadith-index-0.xml" <<'PYTAP'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='replace').read()
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
    if 'البخاري' in m.group(1):
        x1, y1, x2, y2 = (int(m.group(i)) for i in (2, 3, 4, 5))
        print('%d %d' % ((x1 + x2) // 2, (y1 + y2) // 2)); break
PYTAP
)
if [ -n "$TAP" ]; then
  adb shell input tap $TAP >/dev/null 2>&1; sleep 5
  dump "$OUT/hadith-book-0.xml"
  adb exec-out screencap -p > "$OUT/hadith-book.png"
  python3 - "$OUT/hadith-book-0.xml" > "$OUT/hadith-book-texts.txt" <<'PYTXT'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='replace').read()
for t in re.findall(r'text="([^"]*)"', xml):
    if t.strip(): print(t.replace('\n', ' '))
PYTXT
  echo "hadith-book: tap=$TAP lines=$(wc -l < "$OUT/hadith-book-texts.txt")"
  # وجوه الأبواب: ننقر أول «كتاب …» جوّه البخاري ونصوّر قايمة الأبواب بأسمائها.
  TAP2=$(python3 - "$OUT/hadith-book-0.xml" <<'PYTAP'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='replace').read()
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
    if m.group(1).strip().startswith('كتاب '):
        x1, y1, x2, y2 = (int(m.group(i)) for i in (2, 3, 4, 5))
        print('%d %d' % ((x1 + x2) // 2, (y1 + y2) // 2)); break
PYTAP
)
  if [ -n "$TAP2" ]; then
    adb shell input tap $TAP2 >/dev/null 2>&1; sleep 5
    dump "$OUT/hadith-babs-0.xml"
    adb exec-out screencap -p > "$OUT/hadith-babs.png"
    python3 - "$OUT/hadith-babs-0.xml" > "$OUT/hadith-babs-texts.txt" <<'PYTXT'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='replace').read()
for t in re.findall(r'text="([^"]*)"', xml):
    if t.strip(): print(t.replace('\n', ' '))
PYTXT
    echo "hadith-babs: tap=$TAP2 lines=$(wc -l < "$OUT/hadith-babs-texts.txt")"
  else
    echo "hadith-babs: TAP-NOT-FOUND"
    : > "$OUT/hadith-babs-texts.txt"
  fi
else
  echo "hadith-book: TAP-NOT-FOUND"
  : > "$OUT/hadith-book-texts.txt"
  : > "$OUT/hadith-babs-texts.txt"
fi

python3 - "$OUT" >> "$OUT/VERDICT.txt" <<'PY'
import json, os, re, sys
out = sys.argv[1]


def norm(s):
    return re.sub(r'[\u064B-\u065F\u0670\u06D6-\u06ED\u0640\u200f\u200e]', '', s).strip()


# اسم اللقطة · ملف المحتوى · طريقة الحكم
SCREENS = [
    ('new-muslim', 'new-muslim', 'count'),
    ('tibb', 'tibb', 'names'),
    ('topics', 'topics', 'count'),
    ('p05', 'pray-05', 'names'),
    ('p16', 'pray-16', 'names'),
    ('praywater', 'praywater', 'ui'),
    ('dua', 'dua', 'ui'),
    ('hadith-index', 'flags', 'ui'),
    ('hadith-book', 'flags', 'ui'),
    ('hadith-babs', 'flags', 'ui'),
]


def load(asset):
    path = '/tmp/%s.json' % asset
    try:
        raw = open(path, encoding='utf-8').read()
    except Exception as e:
        return [], 'OPEN-FAILED %s (%s)' % (path, e)
    try:
        return json.loads(raw)['items'], None
    except Exception as e:
        return [], 'PARSE-FAILED %s bytes=%d head=%r (%s)' % (path, len(raw), raw[:60], e)


all_items, load_err = {}, {}
for _, asset, _ in SCREENS:
    items, err = load(asset)
    all_items[asset] = items
    if err:
        load_err[asset] = err


def visible(text, lineset):
    if not text:
        return False
    for l in lineset:
        if l == text:
            return True
        short = min(len(l), len(text))
        if short >= 12 and (l.startswith(text[:short]) or text.startswith(l[:short])):
            return True
    return False


def ar(n):
    return str(n).translate(str.maketrans('0123456789', '٠١٢٣٤٥٦٧٨٩'))


fails = []
for prefix, asset, mode in SCREENS:
    path = os.path.join(out, '%s-texts.txt' % prefix)
    try:
        lines = [norm(l) for l in open(path, encoding='utf-8').read().splitlines() if l.strip()]
    except Exception as e:
        print('%s: NO-COLLECT (%s)' % (asset, e))
        fails.append('%s NO-COLLECT' % asset)
        continue
    if mode == 'ui':
        pass  # بيتحكم تحت بالاسم، مفيش ملف محتوى
    elif asset in load_err:
        print('%s: ASSET-UNREADABLE — %s' % (asset, load_err[asset]))
        fails.append('%s ASSET-UNREADABLE' % asset)
        continue
    items = all_items.get(asset) or []
    if mode != 'ui' and not items:
        print('%s: ASSET-EMPTY (الملف في الـAPK مفيهوش مداخل)' % asset)
        fails.append('%s ASSET-EMPTY' % asset)
        continue
    lineset = set(lines)
    empty = 'المحتوى محتاج مصدر' in ' '.join(lines)

    if mode == 'ui':
        pass
    elif mode == 'names':
        missing = []
        for it in items:
            t = norm(it.get('title', ''))
            b = norm(it.get('body', ''))[:20]
            if visible(t, lineset) or (len(b) >= 12 and visible(b, lineset)):
                continue
            missing.append(it.get('id', '?'))
        print('%s: mode=names total=%d missing=%d empty=%s'
              % (asset, len(items), len(missing), 'YES' if empty else 'NO'))
        if missing:
            print('%s: MISSING_IDS=%s' % (asset, ','.join(missing)))
            fails.append('%s ناقص %d: %s' % (asset, len(missing), ','.join(missing[:5])))
    else:
        n_ar = ar(len(items))
        n_en = str(len(items))
        shown = any((n_ar in l) or (n_en in l) for l in lines)
        n = n_ar
        print('%s: mode=count total=%d expected=%s shown=%s empty=%s'
              % (asset, len(items), n, 'YES' if shown else 'NO', 'YES' if empty else 'NO'))
        if not shown:
            fails.append('%s العدّاد %s مش ظاهر' % (asset, n))

    if empty:
        fails.append('%s شاشة «محتاج مصدر» والملف فيه %d' % (asset, len(items)))
    if prefix == 'praywater':
        joined = ' '.join(lines)
        checks = {
            # النص على الشاشة بيتطبع بالتشكيل، و`joined` مطبَّع (شيلنا التشكيل) — فالبحث بالنص المطبَّع.
            'hadith_verbatim': ('كان النبي' in joined) or ('يغسل' in joined and 'بالصاع' in joined),
            'bukhari_201': '٢٠١' in joined or '201' in joined,
            'no_unverified_line': 'مش موثّق بالحرف' not in joined,
            'minus_button': any('− وضوء' in l or '- وضوء' in l for l in lines),
        }
        print('praywater: ' + ' '.join('%s=%s' % (k, 'YES' if v else 'NO') for k, v in checks.items()))
        if not checks['hadith_verbatim'] or not checks['no_unverified_line']:
            fails.append('praywater نص الحديث')
        if not checks['minus_button']:
            fails.append('praywater زرار «− وضوء» مش ظاهر')
    if prefix == 'dua':
        joined = ' '.join(lines)
        bad = re.findall(r'[٣-٩] آية\b', joined)
        print('dua: plural_bad=%d' % len(bad))
        if bad:
            fails.append('dua «آية» بعد ٣–٩: %s' % ','.join(bad[:3]))
    if prefix == 'hadith-index':
        joined = ' '.join(lines)
        ok = 'ناقص' in joined
        print('hadith-index: incomplete_mark=%s' % ('YES' if ok else 'NO'))
        if not ok:
            fails.append('hadith-index مفيش علامة «ناقص» على الكتاب')
    if prefix == 'hadith-book':
        joined = ' '.join(lines)
        # ٢٣ ديسمبر ٢٠٢٦ — **التوقع كان مقلوب.** القاعدة: أرقام لاتينية 1234 في كل الشجرة،
        # والهندي في علامات الآية جوّه المصحف بس. الهارنس كان بيطلب هندي في صفحات الحديث
        # ويفشل على اللاتيني — يعني كان بيطلب كسر القاعدة. التوقع بقى: لاتيني مطلوب، هندي فشل.
        checks = {
            'notice_visible': 'الكتاب ناقص' in joined,
            'latin_digits': ('7589' in joined) or ('7563' in joined) or ('203' in joined),
            'no_hindi_digits': not re.search(r'[٠-٩]', joined),
        }
        print('hadith-book: ' + ' '.join('%s=%s' % (k, 'YES' if v else 'NO') for k, v in checks.items()))
        if not all(checks.values()):
            fails.append('hadith-book ' + ','.join(k for k, v in checks.items() if not v))
    if prefix in ('hadith-babs', 'hadith-book'):
        # ٢١ ديسمبر ٢٠٢٦ — الحكم كان بيقول arabic_digits=YES على إشعار واحد بس، والباقي
        # مش مفحوص. الشاشة كلها لازم تكون بأرقام عربية: أي رقم لاتيني = FAIL.
        joined = ' '.join(lines)
        # ٢٣ ديسمبر ٢٠٢٦ — القاعدة: لاتيني في الشجرة كلها، هندي في المصحف بس. الحكم اتقلب.
        hindi = re.findall(r'[٠-٩]', joined)
        latin = re.findall(r'[0-9]', joined)
        print('%s: latin_digits=%d hindi_digits=%d' % (prefix, len(latin), len(hindi)))
        if hindi:
            fails.append('%s أرقام هندية على الشاشة (%d) — القاعدة لاتيني' % (prefix, len(hindi)))
    if prefix == 'hadith-babs':
        # الدليل: أسماء أبواب حقيقية بترتيبها، مش «بلا باب».
        named = [l for l in lines if l.startswith('باب')]
        nobab = any('بلا باب' in l for l in lines)
        print('hadith-babs: named_babs=%d no_bab_label=%s' % (len(named), 'YES' if nobab else 'NO'))
        # الحد ١ مش ٣: أول كتاب بابي في البخاري («بدء الوحى») فيه بابين بس،
        # والحكم الحقيقي هو إن الأسماء ظاهرة و«بلا باب» مش موجود.
        if len(named) < 1:
            fails.append('hadith-babs أسماء الأبواب مش ظاهرة (%d)' % len(named))
        if nobab:
            fails.append('hadith-babs «بلا باب» لسه ظاهر')
    if asset == 'tibb':
        joined = ' '.join(lines)
        warn = 'تنبيه طبي' in joined
        body = 'الطب النبوي مش بديل عن الطبيب' in joined
        disc = 'ليس وصفة علاجية' in joined
        print('tibb: warning_title=%s warning_body=%s data_disclaimer_visible=%s'
              % ('YES' if warn else 'NO', 'YES' if body else 'NO', 'YES' if disc else 'NO'))
        if not (warn and body):
            fails.append('tibb سطر التحفّظ مش على الشاشة')

print('CONTENT_READERS=' + ('FAIL: ' + ' · '.join(fails) if fails else 'OK'))
PY

echo "--- VERDICT ---"; cat "$OUT/VERDICT.txt"
