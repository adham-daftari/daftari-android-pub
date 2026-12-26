#!/usr/bin/env python3
"""حكم مسار واحد من دليلين: شجرة الواجهة (xml) ولوج الشاشة.

٢٣ ديسمبر ٢٠٢٦ — **السبب: الهارنس حكم `EMPTY` على `MoslayHomeFragment` وهي مليانة
٨ نصوص ظاهرة، لأن ملف الـ`.xml` مش موجود أصلًا والـ`dump` فشل.** يعني غياب الدليل
اتقري كدليل على الفراغ — وأي مسار الـdump بتاعه يفشل كان هيتكتب `empty` في الـCSV
اللي بيروح للمستخدم على إنه «الشاشة دي فاضية».

القاعدة (قرار الوالد):
- **مفيش دليل → `error` + السبب.** غياب الـ`xml` = `error`، مش `empty`.
- **`empty`** لما الـ`xml` موجود وفيه **صفر عُقد نص**، **أو** لما اللقطة > ٩٠٪ لون واحد
  ونصوصها ≤ ٣ (شاشة بعنوان وفراغ — دي مش «مليانة»).
- **لوج ٠ سطر مش دليل** على إن الشاشة فاضية → `error`.

الاستخدام: `route_verdict.py <xml> <log>` → سطر واحد: `STATUS<TAB>NOTE`
"""
import os, re, sys


def texts(xml_path):
    s = open(xml_path, encoding='utf-8', errors='replace').read()
    return [t.strip() for t in re.findall(r'text="([^"]*)"', s) if t.strip()]


def _png_rows(png_path):
    """فكّ PNG بلا أي مكتبة خارجية: zlib + فلاتر PNG. بيرجّع (عرض، ارتفاع، قنوات، صفوف).

    ٢٤ ديسمبر ٢٠٢٦ — **`PIL` مش موجود في الـrunner، والغياب ده كان بيخلي الحكم يعدّي.**
    `single_color_share` كانت بترجّع `None` لما `import PIL` يفشل، والحكم بيرجع للنصوص
    وحدها → `ok`. يعني ٨ شاشات ٩٨٪ لون واحد عدّت لأن مكتبة مش متسطّبة.
    فكّ الـPNG هنا بسيط: `adb screencap -p` بيطلع ٨-بت RGBA، و`zlib` في المكتبة القياسية.
    """
    import struct, zlib
    data = open(png_path, 'rb').read()
    if not data.startswith(b'\x89PNG\r\n\x1a\n'):
        return None
    pos, idat, w = 8, bytearray(), 0
    h = 0
    ctype = 0
    bit = 0
    interlace = 0
    while pos + 8 <= len(data):
        ln = struct.unpack('>I', data[pos:pos + 4])[0]
        typ = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + ln]
        pos += 12 + ln
        if typ == b'IHDR':
            w, h, bit, ctype, _comp, _filt, interlace = struct.unpack('>IIBBBBB', body[:13])
        elif typ == b'IDAT':
            idat += body
        elif typ == b'IEND':
            break
    if w <= 0 or h <= 0 or bit != 8 or interlace != 0:
        return None
    ch = {0: 1, 2: 3, 4: 2, 6: 4}.get(ctype)
    if ch is None:
        return None
    raw = zlib.decompress(bytes(idat))
    stride = w * ch
    prev = bytearray(stride)
    rows = []
    i = 0
    for _y in range(h):
        if i >= len(raw):
            break
        ft = raw[i]; i += 1
        line = bytearray(raw[i:i + stride]); i += stride
        if len(line) < stride:
            break
        if ft == 1:
            for x in range(ch, stride):
                line[x] = (line[x] + line[x - ch]) & 0xFF
        elif ft == 2:
            for x in range(stride):
                line[x] = (line[x] + prev[x]) & 0xFF
        elif ft == 3:
            for x in range(stride):
                left = line[x - ch] if x >= ch else 0
                line[x] = (line[x] + ((left + prev[x]) >> 1)) & 0xFF
        elif ft == 4:
            for x in range(stride):
                a = line[x - ch] if x >= ch else 0
                b = prev[x]
                c = prev[x - ch] if x >= ch else 0
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[x] = (line[x] + pr) & 0xFF
        elif ft != 0:
            return None
        rows.append(line)
        prev = line
    return w, h, ch, rows


def single_color_share(png_path):
    """نسبة أكتر لون في اللقطة — الحكم على «شاشة فاضية» بالبكسل مش بعدد النصوص.

    ٢٤ ديسمبر ٢٠٢٦ — المراجع لقى ٨ مسارات بتعرض عنوان وفاصل وفراغ، والعداد قال `ok`
    لأن فيه نص. الشاشة الفاضية فيها عنوان — فعدّ النصوص مش مقياس.

    بيرجّع `None` بس لو الملف مش PNG سليم — و`sources` بتفرّق بين «مفيش صورة»
    و«الصورة مش مقروءة»، والاتنين `error` مش `ok`.
    """
    try:
        got = _png_rows(png_path)
    except Exception:
        return None
    if not got:
        return None
    w, h, ch, rows = got
    if not rows:
        return None
    step_y = max(1, h // 156)
    step_x = max(1, w // 72)
    hist = {}
    total = 0
    for y in range(0, len(rows), step_y):
        line = rows[y]
        for x in range(0, w, step_x):
            o = x * ch
            if o + 2 >= len(line):
                break
            key = (line[o], line[o + 1], line[o + 2])
            hist[key] = hist.get(key, 0) + 1
            total += 1
    if total <= 0:
        return None
    return max(hist.values()) / float(total)


def foreign_window(xml_path):
    """اسم الحزمة اللي الشجرة بتاعتها، أو None لو الشجرة مش مقروءة.

    ٢٦ ديسمبر ٢٠٢٦ — **الحكم قال `ok` على مشغّل أندرويد.** لقطة `Itm0209` في r618k
    كانت `com.android.launcher3` (ليستة تطبيقات النظام: Gallery · Phone · Messaging)،
    والحكم عدّاها لأنها «فيها نصوص». شاشة التطبيق اللي ما اتفتحتش لازم تكون `error`.
    """
    try:
        s = open(xml_path, encoding='utf-8', errors='replace').read(4000)
    except Exception:
        return None
    m = re.search(r'package="([^"]+)"', s)
    return m.group(1) if m else None


def verdict(xml_path, log_path, png_path=None):
    if not os.path.isfile(xml_path) or os.path.getsize(xml_path) == 0:
        return 'error', 'DUMP_FAIL — ملف شجرة الواجهة مش موجود (مفيش دليل)'
    pkg = foreign_window(xml_path)
    if pkg and not pkg.startswith('com.daftari.app'):
        return 'error', 'FOREIGN_WINDOW — الشجرة بتاعة %s مش التطبيق (المسار ما اتفتحش)' % pkg
    log_lines = 0
    if os.path.isfile(log_path):
        log_lines = sum(1 for _ in open(log_path, encoding='utf-8', errors='replace'))
    ts = texts(xml_path)
    # ٢٤ ديسمبر ٢٠٢٦ — **شاشة فاضية بعنوان مش «ok».** القاعدة: لون واحد > ٩٠٪ من الشاشة
    # ونصوص ≤ ٣ = `empty`، حتى لو فيه عنوان. القياس على البكسل، ولو مفيش صورة بنكمّل
    # على النصوص بس (ونقول إن القياس ناقص في الملاحظة).
    # ٢٤ ديسمبر ٢٠٢٦ — **القياس الغائب مش نجاح.** لقطة مش موجودة أو مش مقروءة = `error`،
    # لأن الحكم بعدها بيرجع لعدّ النصوص، وعدّ النصوص هو اللي خلّى الشاشات الفاضية تعدّي.
    if not png_path or not os.path.isfile(png_path):
        return 'error', 'NO_PNG — مفيش لقطة، والحكم على الفراغ بيتقاس بالبكسل'
    share = single_color_share(png_path)
    if share is None:
        return 'error', 'UNREADABLE_PNG — اللقطة موجودة ومش مقروءة (فكّ الـPNG فشل)'
    if share > 0.90 and len(ts) <= 3:
        return 'empty', 'EMPTY_SCREEN single_color=%.1f%% texts=%d %s' % (share * 100, len(ts), ' | '.join(ts[:3]))
    # ٢٤ ديسمبر ٢٠٢٦ — **لقطة شاشة «القسم مش معروف» مش دليل.** بعتت مسار غلط
    # (`Lib-wb_secq=wabil&a=0` بدل `Lib:wb_sec?q=wabil&a=0`)، والتطبيق عرض شاشة
    # «مش لاقيين القسم ده» — والحارس قال `ok` لأن فيها ٨ نصوص. يعني مسار غلط في
    # أي جولة بيعدّي كأنه شاشة سليمة، وحارس التشكيل بيرجع `violations=0` على شاشة
    # مفيها ولا آية. المسار اللي ما اتفتحش = `error`، مش `ok`.
    if any('مش لاقيين القسم ده' in t for t in ts):
        return 'error', 'ROUTE_NOT_FOUND — المسار ما اتفتحش؛ اللقطة بتاعة شاشة «القسم مش معروف» مش دليل'
    if ts:
        return 'ok', 'TEXTS=[' + ' | '.join(ts[:10]) + ']'
    if log_lines == 0:
        return 'error', 'EMPTY_NOEVIDENCE — الشجرة بصفر نصوص واللوج ٠ سطر (مفيش دليل كافي)'
    return 'empty', 'EMPTY — الشجرة موجودة وصفر عُقد نص · log_lines=%d' % log_lines


if __name__ == '__main__':
    if len(sys.argv) < 2:
        print('error\tNO_ARGS — لازم مسار الـxml')
        sys.exit(2)
    st, note = verdict(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else '',
                       sys.argv[3] if len(sys.argv) > 3 else None)
    print(st + '\t' + note)
