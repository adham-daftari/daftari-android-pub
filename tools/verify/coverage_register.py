#!/usr/bin/env python3
"""سجل التغطية: كل مسار في `Routes.open` → لقطة؟ حكم؟ ملف؟

٢٣ ديسمبر ٢٠٢٦ — المطلوب مش تقرير تاني، ده **نفس مخرجات جولة الشاشات بجدول**:
`route_id · file · in_routes(1/0) · shot(ok/fail/missing) · verdict(new/old/unknown) · notes`

قواعد الحكم:
- **`shot=fail`** = الشجرة مفيش فيها نص (شاشة فاضية) أو المسار مالوش لقطة → **`verdict=unknown`**،
  وما بيتحسبش `new` ولا `old`. المسار اللي لقطته فشلت مش «متحقق».
- **`verdict`** بيتحدد من **الكود** مش من الصورة: الملف اللي بيرسم الشاشة لو بيستخدم `B4.` أو
  `DesignTokens` → `new`؛ لو بيستخدم `Tokens.`/`AppColors`/ألوان مكتوبة → `old`؛ غير كده `unknown`.
  ده تصنيف آلي ومكتوب في `notes` إنه من الكود.
"""
import csv, os, re, sys


def routes_map(path='app/src/main/java/com/daftari/app/ui/doors/Routes.kt'):
    src = open(path, encoding='utf-8').read()
    body = src.split('fun open', 1)[1] if 'fun open' in src else src
    out = {}
    for m in re.finditer(r'"([A-Za-z0-9_]+)"\s*->\s*([A-Za-z0-9_.]+)\s*\(', body):
        out[m.group(1)] = m.group(2)
    return out


def file_of(fqn):
    # com.daftari.app.library.BookReaderFragment → app/src/main/java/com/daftari/app/library/BookReaderFragment.kt
    p = 'app/src/main/java/' + fqn.replace('.', '/') + '.kt'
    return p if os.path.isfile(p) else ''


def verdict_of(path):
    if not path:
        return 'unknown', 'مفيش ملف'
    s = open(path, encoding='utf-8').read()
    new = s.count('B4.') + s.count('DesignTokens')
    old = s.count('Tokens.') + s.count('AppColors') + len(re.findall(r'0x[0-9A-Fa-f]{8}', s))
    if new and new >= old:
        return 'new', 'من الكود: B4/DesignTokens=%d · Tokens/AppColors/hex=%d' % (new, old)
    if old:
        return 'old', 'من الكود: Tokens/AppColors/hex=%d · B4/DesignTokens=%d' % (old, new)
    return 'unknown', 'من الكود: مفيش ألوان'


def main(argv):
    out_dir = argv[0] if argv else 'route-shots'
    csv_path = os.path.join(out_dir, 'coverage-register.csv')
    verdicts = {}
    vpath = os.path.join(out_dir, 'VERDICT.txt')
    if os.path.isfile(vpath):
        for line in open(vpath, encoding='utf-8'):
            m = re.match(r'VERDICT (\S+) (.*)', line.strip())
            if not m:
                continue
            route, rest = m.group(1), m.group(2)
            verdicts[route] = ('fail' if rest.startswith('EMPTY') else 'ok', rest[:160])
    failed = {}
    fpath = os.path.join(out_dir, 'failed.txt')
    if os.path.isfile(fpath):
        for line in open(fpath, encoding='utf-8'):
            line = line.strip()
            if not line:
                continue
            name, _, why = line.partition('  ')
            failed[name] = why

    rm = routes_map()
    shots = {f for f in os.listdir(out_dir) if f.endswith('.png')} if os.path.isdir(out_dir) else set()
    n_ok = n_fail = n_missing = n_new = n_old = n_unknown = 0
    rows = []
    for rid, fqn in sorted(rm.items()):
        f = file_of(fqn)
        v, why = verdict_of(f)
        safe = rid.replace(':', '-')
        has_shot = any(s.endswith('-' + safe + '.png') for s in shots)
        if rid in verdicts:
            shot, note = verdicts[rid]
        elif has_shot:
            shot, note = 'ok', ''
        elif any(s.endswith('-' + safe + '.png') for s in failed):
            shot, note = 'fail', failed.get(safe, '')
        else:
            shot, note = 'missing', 'مفيش لقطة ولا VERDICT'
        if shot != 'ok':
            v = 'unknown'
            note = (note + ' · ' if note else '') + 'لقطة %s ⇒ مش متحقق' % shot
        rows.append([rid, f, 1, shot, v, note])
        if shot == 'ok': n_ok += 1
        elif shot == 'fail': n_fail += 1
        else: n_missing += 1
        if v == 'new': n_new += 1
        elif v == 'old': n_old += 1
        else: n_unknown += 1

    with open(csv_path, 'w', encoding='utf-8', newline='') as fh:
        w = csv.writer(fh)
        w.writerow(['route_id', 'file', 'in_routes', 'shot', 'verdict', 'notes'])
        w.writerows(rows)
    print('COVERAGE routes=%d shots_ok=%d shots_fail=%d missing=%d new=%d old=%d unknown=%d'
          % (len(rows), n_ok, n_fail, n_missing, n_new, n_old, n_unknown))
    print('COVERAGE_CSV=%s' % csv_path)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
