#!/usr/bin/env python3
"""يقارن النص المخزَّن في قاعدة المصحف بملف تنزيل v1.1 حرفًا بحرف.
الاستخدام:
  python3 verify-tanzil-text.py <quran.db> [--table ayahs] [--col text_uthmani] [--ref tanzil-uthmani-v1.1.txt]
  python3 verify-tanzil-text.py --dump dump.txt --ref ...
الخروج: 0 = صفر فرق، 1 = فيه فرق، 2 = تعذّر الفحص.
"""
import sys, sqlite3, hashlib, argparse, unicodedata

def load_ref(path):
    out=[]
    for line in open(path,encoding='utf-8'):
        line=line.rstrip('\n')
        if not line or line.startswith('#'): continue
        parts=line.split('|',2)
        if len(parts)!=3: continue
        out.append((int(parts[0]),int(parts[1]),parts[2]))
    return out

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('db',nargs='?')
    ap.add_argument('--dump')
    ap.add_argument('--table',default=None)
    ap.add_argument('--col',default=None)
    ap.add_argument('--ref',default='/downloads/tanzil-uthmani-v1.1.txt')
    a=ap.parse_args()
    ref=load_ref(a.ref)
    print('ref ayahs:',len(ref),'sha256(file):',hashlib.sha256(open(a.ref,'rb').read()).hexdigest())
    if a.dump:
        got=[]
        for line in open(a.dump,encoding='utf-8'):
            line=line.rstrip('\n')
            if not line or line.startswith('#'): continue
            p=line.split('|',2)
            if len(p)==3: got.append((int(p[0]),int(p[1]),p[2]))
    elif a.db:
        con=sqlite3.connect(a.db)
        cur=con.cursor()
        tabs=[r[0] for r in cur.execute("SELECT name FROM sqlite_master WHERE type='table'")]
        print('tables:',tabs)
        tbl=a.table
        if not tbl:
            for t in tabs:
                cols=[r[1] for r in cur.execute('PRAGMA table_info("%s")'%t)]
                if any('text' in c.lower() or 'aya' in c.lower() for c in cols) and len(cols)>=2:
                    tbl=t; break
        if not tbl:
            print('FAIL: مفيش جدول نص'); return 2
        cols=[r[1] for r in cur.execute('PRAGMA table_info("%s")'%tbl)]
        print('using table',tbl,'cols',cols)
        col=a.col
        if not col:
            cand=[c for c in cols if c.lower() in ('text','text_uthmani','uthmani','aya_text','content')]
            col=cand[0] if cand else None
        if not col:
            print('FAIL: حدّد العمود بـ --col'); return 2
        scol=[c for c in cols if c.lower() in ('sura','surah','sura_index','chapter')]
        acol=[c for c in cols if c.lower() in ('aya','ayah','aya_index','verse')]
        if not scol or not acol:
            print('FAIL: مش لاقي أعمدة السورة/الآية. الأعمدة:',cols); return 2
        q='SELECT "%s","%s","%s" FROM "%s" ORDER BY 1,2'%(scol[0],acol[0],col,tbl)
        got=[(int(r[0]),int(r[1]),r[2]) for r in cur.execute(q)]
        extra=[r for r in cur.execute("SELECT name FROM sqlite_master WHERE sql LIKE '%search_loose%'")]
        if extra: print('WARN: search_loose لسه موجود في:',extra)
        if not [r for r in cur.execute("SELECT name FROM sqlite_master WHERE name='meta'")]:
            print('WARN: مفيش جدول meta')
    else:
        print('FAIL: اكتب مسار القاعدة أو --dump'); return 2
    print('db ayahs:',len(got))
    # ملف تنزيل يدمج البسملة في أول آية من كل سورة (ما عدا ١ و٩). القاعدة بتفصلها.
    BAS=ref[0][2]
    VAR={BAS, '\u0628'+'\u0651'+BAS[1:]}
    stripped=0
    fixed=[]
    for s_,a_,t_ in got:
        fixed.append((s_,a_,t_))
    norm=[]
    for s_,a_,t_ in ref:
        r=t_
        if a_==1 and s_ not in (1,9):
            for B in VAR:
                if r.startswith(B):
                    r=r[len(B):].lstrip(); stripped+=1; break
        norm.append((s_,a_,r))
    print('basmala prefixes stripped from ref:',stripped)
    ref=norm
    if len(got)!=len(ref):
        print('COUNT MISMATCH', len(got),'vs',len(ref)); return 1
    diffs=0
    for (s1,a1,t1),(s2,a2,t2) in zip(got,ref):
        if (s1,a1)!=(s2,a2):
            print('KEY MISMATCH',(s1,a1),(s2,a2)); diffs+=1
        elif t1!=t2:
            diffs+=1
            if diffs<=5:
                print('DIFF %d:%d'%(s1,a1))
                print('  db :',t1[:120])
                print('  ref:',t2[:120])
    print('total diffs:',diffs)
    return 0 if diffs==0 else 1

if __name__=='__main__':
    sys.exit(main())
