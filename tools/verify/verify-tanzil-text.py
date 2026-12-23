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
    # ٢٣ ديسمبر ٢٠٢٦ — **سطر قصّ البسملة اتشال.** الفاحص كان بيشيل البسملة من المرجع
    # قبل المقارنة، يعني كان مستحيل يقول إن القاعدة ناقصة بسملتها — بيتخطى السؤال اللي
    # اتبنى عشانه. المرجع بقى نفس طبعة القاعدة بالحرف، والمقارنة على النص كامل.
    #
    # وفروق علامات الوقف (ۛ ۖ ۗ …) بتتطبع كبلاغ (`WAQF_DIFFS`) وبتتفصل عن فروق
    # الحروف والكلمات، لأن الطبعة ممكن تختلف في العلامات وده مش تحريف نص.
    WAQF = set('ۛۖۗۘۙۚۜ۝۞ۣ۟۠ۡۢۤۥۦۧۨ۩۪ۭ۫۬')
    def bare(t):
        return ''.join(ch for ch in t if ch not in WAQF).strip()
    ref=[(s_,a_,t_) for s_,a_,t_ in ref]
    if len(got)!=len(ref):
        print('COUNT MISMATCH', len(got),'vs',len(ref)); return 1
    diffs=0; waqf=0
    for (s1,a1,t1),(s2,a2,t2) in zip(got,ref):
        if (s1,a1)!=(s2,a2):
            print('KEY MISMATCH',(s1,a1),(s2,a2)); diffs+=1
        elif t1!=t2:
            if bare(t1)==bare(t2):
                waqf+=1
                continue
            diffs+=1
            if diffs<=8:
                print('DIFF %d:%d'%(s1,a1))
                print('  db :',t1[:120])
                print('  ref:',t2[:120])
    print('WAQF_DIFFS n=%d (بلاغ — علامات وقف بس)'%waqf)
    print('QURAN_DIFF n=%d (حروف وكلمات)'%diffs)
    print('QURAN_2_1_FIRST=' + ' '.join((dict(((s_,a_),t_) for s_,a_,t_ in got).get((2,1),'') or '').split()[:6]))
    print('QURAN_2_1_MATCH=' + ('YES' if dict(((s_,a_),t_) for s_,a_,t_ in got).get((2,1)) == dict(((s_,a_),t_) for s_,a_,t_ in ref).get((2,1)) else 'NO'))
    return 0 if diffs==0 else 1

if __name__=='__main__':
    sys.exit(main())
