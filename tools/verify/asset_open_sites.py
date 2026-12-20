import os, re, json

ROOT = 'app/src/main/java'
AR = re.compile(r'"([^"]*[\u0600-\u06FF][^"]*)"')

def enclosing_fun(lines, idx):
    """Return (start, name) of the nearest preceding 'fun ' declaration."""
    for i in range(idx, -1, -1):
        m = re.search(r'\bfun\s+([A-Za-z_][A-Za-z0-9_]*)', lines[i])
        if m:
            return i, m.group(1)
    return 0, '?'

def fun_body(lines, start):
    """Body from start until the next 'fun ' at the same or lower indent, capped 120 lines."""
    base = len(lines[start]) - len(lines[start].lstrip())
    end = min(len(lines), start + 120)
    for j in range(start + 1, end):
        l = lines[j]
        if not l.strip():
            continue
        ind = len(l) - len(l.lstrip())
        if ind <= base and re.match(r'\s*(private |internal |public )?(override )?fun ', l):
            return j
    return end

sites = []
for dp, _, fs in os.walk(ROOT):
    for f in sorted(fs):
        if not f.endswith('.kt'):
            continue
        p = os.path.join(dp, f)
        lines = open(p, encoding='utf-8', errors='replace').read().split('\n')
        for i, l in enumerate(lines):
            if 'assets.open(' not in l:
                continue
            fs_, name = enclosing_fun(lines, i)
            body = '\n'.join(lines[fs_:fun_body(lines, fs_)])
            has_catch = 'catch' in body
            ar = AR.findall(body)
            # sentences that look like user messages (>= 12 chars, contains a space)
            msgs = [a for a in ar if len(a) >= 12 and ' ' in a]
            sites.append({
                'file': p.replace(ROOT + '/', ''),
                'line': i + 1,
                'fun': name,
                'catch': has_catch,
                'msgs': msgs[:2],
                'call': l.strip()[:100],
            })

print(json.dumps(sites, ensure_ascii=False, indent=1))
