#!/usr/bin/env python3
"""بوابة ٢١: ممنوع نداء Room «حاجز» (blocking) من الخيط الرئيسي في مسار رسم شاشة.

الشجرة مفيهاش allowMainThreadQueries. Room بيرمي
IllegalStateException: Cannot access database on the main thread
على الدوال **غير suspend** بس — أما دوال `suspend fun` فRoom بيحوّلها بنفسه على
queryExecutor، فنداؤها من Main آمن. الحالة اللي وقعت: `RoomOpStore.lastSyncAt()`
و`pendingCount()` و`trash()` في شاشة «الحساب والمزامنة» — كلها blocking.

الفحص:
  1. يتجمع من الشجرة كل دوال @Dao غير suspend + كل دوال OpStore = «مجموعة الحاجز».
  2. أي نداء لمethod من المجموعة دي في مسار شاشة (app/ui/ · app/tools/ · sync/SyncScreen.kt ·
     sync/SyncUi.kt) لازم يكون جوّه سياق IO:
     withContext(Dispatchers.IO) · launch(Dispatchers.IO) · flowOn(Dispatchers.IO) ·
     Thread { } · Executor · @WorkerThread · أو نطاق X = CoroutineScope(...Dispatchers.IO...)
     وبعدين X.launch { }.
  3. أي موضع بره مسار الشاشة = INFO (طبقة بيانات، بتتنادى من نطاق IO) — مش FAIL.

الاستخدام: check_mainthread_db.py <source-root>
كود الخروج 1 لو فيه مخالفة في مسار شاشة.
"""
import os
import re
import sys

SCREEN_MARKERS = ('/ui/', '/tools/', '/sync/SyncScreen.kt', '/sync/SyncUi.kt')
IO_MARK = re.compile(
    r'Dispatchers\.IO|Dispatchers\.Default|withContext\s*\(|launch\s*\(\s*IO|flowOn|'
    r'Thread\s*\{|Executors\.|@WorkerThread')


def strip_code(src):
    out = list(src)
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if src.startswith('"""', i):
            j = src.find('"""', i + 3)
            j = n if j < 0 else j + 3
            for k in range(i, j):
                if out[k] != '\n':
                    out[k] = ' '
            i = j
            continue
        if c in '"\'':
            j = i + 1
            while j < n and src[j] != c:
                j += 2 if src[j] == '\\' else 1
            j = min(j + 1, n)
            for k in range(i, j):
                if out[k] != '\n':
                    out[k] = ' '
            i = j
            continue
        if src.startswith('//', i):
            j = src.find('\n', i)
            j = n if j < 0 else j
            for k in range(i, j):
                out[k] = ' '
            i = j
            continue
        if src.startswith('/*', i):
            j = src.find('*/', i + 2)
            j = n if j < 0 else j + 2
            for k in range(i, j):
                if out[k] != '\n':
                    out[k] = ' '
            i = j
            continue
        i += 1
    return ''.join(out)


def type_body(code, m):
    """نص جسم النوع اللي بيبدأ عند قوس الفتح اللي في m."""
    i = m.end() - 1
    depth = 0
    start = i
    while i < len(code):
        if code[i] == '{':
            depth += 1
        elif code[i] == '}':
            depth -= 1
            if depth == 0:
                return code[start:i]
        i += 1
    return code[start:]


def body_after(code, brace):
    """نص الجسم من قوس الفتح عند brace لحد القوس اللي بيقفله."""
    depth = 0
    i = brace
    while i < len(code):
        if code[i] == '{':
            depth += 1
        elif code[i] == '}':
            depth -= 1
            if depth == 0:
                return code[brace:i]
        i += 1
    return code[brace:]


def collect_blocking(roots):
    """يرجّع (set أسماء الدوال الحاجزة, تقرير نصي)."""
    blocking = set()
    report = []
    for root in roots:
      for dirpath, _, files in os.walk(root):
        for fn in files:
            if not fn.endswith('.kt'):
                continue
            path = os.path.join(dirpath, fn)
            src = open(path, encoding='utf-8', errors='replace').read()
            code = strip_code(src)
            for m in re.finditer(r'\b(?:interface|abstract class|class)\s+(\w+)', code):
                name = m.group(1)
                if not (name.endswith('Dao') or name == 'OpStore'):
                    continue
                brace = code.find('{', m.end())
                if brace < 0:
                    continue
                body = body_after(code, brace)
                names = re.findall(r'(?<!suspend )\bfun\s+(\w+)\s*\(', body)
                if names:
                    blocking.update(names)
                    report.append('  %s: %s -> %d' % (path, name, len(names)))
    return blocking, report


def block_openers(code):
    out = []
    for m in re.finditer(r'\{', code):
        pos = m.start()
        ls = code.rfind('\n', 0, pos) + 1
        out.append((pos, code[ls:pos + 1]))
    return out


def io_scope_vars(code):
    names = set()
    for m in re.finditer(r'(?:val|var)\s+(\w+)\s*=\s*CoroutineScope\s*\(([^)]*)\)', code):
        if 'Dispatchers.IO' in m.group(2) or 'Dispatchers.Default' in m.group(2):
            names.add(m.group(1))
    return names


def in_io(code, pos, openers, ios):
    ls = code.rfind('\n', 0, pos) + 1
    le = code.find('\n', pos)
    le = len(code) if le < 0 else le
    if IO_MARK.search(code[ls:le]):
        return True
    for opos, text in openers:
        if opos >= pos:
            continue
        seg = code[opos:pos]
        if seg.count('}') > seg.count('{') - 1:
            continue
        if IO_MARK.search(text):
            return True
        for v in ios:
            if re.search(r'\b' + re.escape(v) + r'\.(launch|async)\s*\{', text):
                return True
    return False


def main(argv):
    roots = argv[1:] or ['.']
    blocking, report = collect_blocking(roots)
    print('=== دوال قاعدة البيانات الحاجزة (غير suspend) ===')
    for line in report:
        print(line)
    print('  المجموع: %d اسم' % len(blocking))
    # نداء لازم يكون على مستقبِل قاعدة بيانات معروف، والدالة لازم تكون في مجموعة الحاجز.
    call_re = re.compile(r'(?:\.\s*dao\(\)\s*\.\s*|(?:\bdao|\bstore|\bsyncDao|\bopStore|\broomStore)\s*\.\s*)(\w+)\s*\(')
    fails, infos, scanned = [], [], 0
    for root in roots:
      for dirpath, _, files in os.walk(root):
        for fn in files:
            if not fn.endswith('.kt'):
                continue
            path = os.path.join(dirpath, fn)
            scanned += 1
            src = open(path, encoding='utf-8', errors='replace').read()
            code = strip_code(src)
            openers = block_openers(code)
            ios = io_scope_vars(code)
            is_screen = any(mk in path.replace(os.sep, '/') for mk in SCREEN_MARKERS)
            for m in call_re.finditer(code):
                if m.group(1) not in blocking:
                    continue
                pos = m.start()
                if in_io(code, pos, openers, ios):
                    continue
                line = src.count('\n', 0, pos) + 1
                rec = (path, line, src.splitlines()[line - 1].strip()[:110])
                (fails if is_screen else infos).append(rec)
    for path, line, txt in fails:
        print('FAIL %s:%d — نداء DB حاجز بره سياق IO في مسار شاشة\n     %s' % (path, line, txt))
    for path, line, txt in infos:
        print('INFO %s:%d — طبقة بيانات (مش مسار شاشة)\n     %s' % (path, line, txt))
    print('SCANNED_FILES=%d  SCREEN_VIOLATIONS=%d  INFO=%d' % (scanned, len(fails), len(infos)))
    return 1 if fails else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
