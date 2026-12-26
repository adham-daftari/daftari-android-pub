#!/usr/bin/env python3
"""يضغط صور الحزمة في مكانها قبل التغليف — **نفس الملفات، نفس الأسماء، نفس الصيغة**.

٢٦ ديسمبر ٢٠٢٦ — القياس: أغلفة الكتب ١٤ صورة بمقاس **١٨٠٠×٢٤٠٠** = **١٠٫٣٦ ميجا**
في حزمة `app27`. الشاشة اللي بتعرضها بعرض ١٠٨٠ بكسل كأقصى حد. إعادة الترميز إلى
١٠٨٠px · JPEG q82 بتوصلهم لـ**١٫٦٦ ميجا** — توفير **٨٫٧٠ ميجا** من غير تغيير صورة
ولا اسم ولا مسار.

**ليه في البناء مش في الريبو:** `assets/` مستثنى من git ومصدره ريبو المحتوى، وجسر
الأصول قاعدته «المحتوى بيكسب» — فمفيش مكان في الريبو ده يقدر يكتب فوقهم. الخطوة دي
بتشتغل بعد الجسر وبتعيد الترميز في مكانه.

**مفيش صمت:** كل ملف بيتطبع بالحجم قبل/بعد، والمجموع بيتطبع في الآخر. لو Pillow مش
موجودة، السكربت **يفشل بصوت عالي** بدل ما يعدّي كأنه عمل حاجة.
"""
import os
import sys

MAX_DIM = 1080
QUALITY = 82
ROOTS = ['app/src/main/assets/covers', 'app/src/main/res']
EXTS = ('.jpg', '.jpeg', '.png')

try:
    from PIL import Image
except ImportError:
    print('SHRINK_IMAGES=FAIL reason=no_pillow — مفيش Pillow، ومش هعتبر الغياب نجاح.')
    sys.exit(2)


def target(path):
    """الصورة تستاهل لو أكبر من ٣٠٠ ك.ب **و** أكبر من ١٠٨٠px في بعد منها.

    شرط البُعد هو اللي بيخلّي الخطوة **idempotent**: بعد الترميز أول مرة الملف بيبقى
    ماكس ١٠٨٠px، فتشغيل تاني للجسر أو للبناء ما بيعملش حاجة. و«حتمي»: نفس المدخل
    + نفس إعدادات الترميز = نفس البايتات (Pillow بلا تواريخ ولا عشوائية).
    """
    try:
        if os.path.getsize(path) <= 300 * 1024:
            return False
        im = Image.open(path)
        return max(im.size) > MAX_DIM
    except Exception:                                      # noqa: BLE001
        return False


AUDIO_EXTS = ('.ogg', '.mp3', '.m4a', '.wav')
AUDIO_MIN = 1024 * 1024      # ١ ميجا: أقل من كده مش مستاهل، وفوق كده بيتضغط مرة واحدة
AUDIO_BITRATE = '96k'


def shrink_audio():
    """صوت الأذان: إعادة ترميز بمعدل أقل. **idempotent بالحجم**: بعد الترميز الملف
    بيبقى أقل من ١ ميجا، فتشغيل تاني مش بيعمل حاجة. لو ffmpeg مش موجود → فشل صريح."""
    import shutil
    import subprocess
    if not shutil.which('ffmpeg'):
        print('SHRINK_AUDIO=FAIL reason=no_ffmpeg — الصوت ما اتضغطش، ومش هعتبر ده نجاح.')
        return 0, 0, 0
    before = after = n = 0
    for root in ['app/src/main/assets/adhan', 'app/src/main/res']:
        for dirpath, _d, files in os.walk(root):
            for f in sorted(files):
                if not f.lower().endswith(AUDIO_EXTS):
                    continue
                p = os.path.join(dirpath, f)
                b = os.path.getsize(p)
                if b <= AUDIO_MIN:
                    continue
                tmp = p + '.shrink' + os.path.splitext(p)[1]
                codec = ['-c:a', 'libmp3lame'] if p.lower().endswith('.mp3') else ['-c:a', 'libvorbis']
                cmd = ['ffmpeg', '-y', '-loglevel', 'error', '-i', p, '-vn'] + codec + \
                      ['-b:a', AUDIO_BITRATE, tmp]
                if subprocess.call(cmd) != 0:
                    print('SHRINK_AUDIO_SKIP %s (ffmpeg rc!=0)' % p)
                    if os.path.exists(tmp):
                        os.remove(tmp)
                    continue
                a = os.path.getsize(tmp)
                if a >= b:
                    os.remove(tmp)
                    print('SHRINK_AUDIO_KEEP %s (%d already small)' % (p, b))
                    continue
                os.replace(tmp, p)
                before += b
                after += a
                n += 1
                print('SHRINK_AUDIO %-38s %8d -> %8d' % (f, b, a))
    return before, after, n


def main():
    before = after = 0
    n = 0
    for root in ROOTS:
        for dirpath, _dirs, files in os.walk(root):
            for f in sorted(files):
                if not f.lower().endswith(EXTS):
                    continue
                p = os.path.join(dirpath, f)
                if not target(p):
                    continue
                b = os.path.getsize(p)
                try:
                    im = Image.open(p)
                    im.load()
                except Exception as e:                     # noqa: BLE001
                    print('SHRINK_SKIP %s (%s)' % (p, e))
                    continue
                w, h = im.size
                scale = min(1.0, MAX_DIM / float(max(w, h)))
                if scale < 1.0:
                    im = im.resize((max(1, int(w * scale)), max(1, int(h * scale))), Image.LANCZOS)
                fmt = 'JPEG' if f.lower().endswith(('.jpg', '.jpeg')) else 'PNG'
                if fmt == 'JPEG':
                    im = im.convert('RGB')
                    im.save(p, 'JPEG', quality=QUALITY, optimize=True, progressive=True)
                else:
                    im.save(p, 'PNG', optimize=True)
                a = os.path.getsize(p)
                before += b
                after += a
                n += 1
                print('SHRINK %-42s %dx%d %8d -> %8d' % (p.split('/')[-1], w, h, b, a))
    print('SHRINK_IMAGES files=%d before=%d after=%d saved=%d saved_mb=%.2f'
          % (n, before, after, before - after, (before - after) / 1048576.0))
    ab, aa, an = shrink_audio()
    print('SHRINK_AUDIO files=%d before=%d after=%d saved_mb=%.2f'
          % (an, ab, aa, (ab - aa) / 1048576.0))
    if n == 0:
        print('SHRINK_IMAGES=NOTHING — مفيش صورة فوق ٣٠٠ ك.ب، وده مش نفس إن الخطوة اشتغلت.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
