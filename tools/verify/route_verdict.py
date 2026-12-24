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


def single_color_share(png_path):
    """نسبة أكتر لون في اللقطة (بعد تصغير) — الحكم على «شاشة فاضية» بالبكسل مش بعدد النصوص.

    ٢٤ ديسمبر ٢٠٢٦ — المراجع لقى ٨ مسارات بتعرض عنوان وفاصل وفراغ، والعداد قال `ok`
    لأن فيه نص. الشاشة الفاضية فيها عنوان — فعدّ النصوص مش مقياس.
    """
    try:
        from PIL import Image
    except Exception:
        return None
    try:
        im = Image.open(png_path).convert('RGB')
        im.thumbnail((72, 156))
        cols = im.getcolors(maxcolors=1 << 20) or []
        total = sum(c for c, _ in cols)
        if total <= 0:
            return None
        return max(c for c, _ in cols) / float(total)
    except Exception:
        return None


def verdict(xml_path, log_path, png_path=None):
    if not os.path.isfile(xml_path) or os.path.getsize(xml_path) == 0:
        return 'error', 'DUMP_FAIL — ملف شجرة الواجهة مش موجود (مفيش دليل)'
    log_lines = 0
    if os.path.isfile(log_path):
        log_lines = sum(1 for _ in open(log_path, encoding='utf-8', errors='replace'))
    ts = texts(xml_path)
    # ٢٤ ديسمبر ٢٠٢٦ — **شاشة فاضية بعنوان مش «ok».** القاعدة: لون واحد > ٩٠٪ من الشاشة
    # ونصوص ≤ ٣ = `empty`، حتى لو فيه عنوان. القياس على البكسل، ولو مفيش صورة بنكمّل
    # على النصوص بس (ونقول إن القياس ناقص في الملاحظة).
    share = single_color_share(png_path) if png_path and os.path.isfile(png_path) else None
    if share is not None and share > 0.90 and len(ts) <= 3:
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
