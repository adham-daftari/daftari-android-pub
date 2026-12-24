#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس تصنيف التخزين: كل ملف تفضيلات (SharedPreferences) في الكود لازم يكون له تصنيف في SyncPolicy.

ليه سكربت في `tools/` مش اختبار في الكوتلن:
    السكربت بيفحص **قبل** ما الكود يتبني. اختبار في الكوتلن بيفحص وقت التشغيل، يعني بعد ما
    الغلطة تكون دخلت الشجرة واتشحنت.

ليه على مستوى الملف مش المفتاح:
    استخراج المفاتيح من الكود ساكنًا مش موثوق: فيه مفاتيح بتتبنى بالتركيب (`"off_" + name`)
    وفيه مفاتيح بتتقرا من ثوابت (`ToolBase.STORE_KEYS`)، وفيه متغيرات `sp` بتتشارك بين ملفات.
    حارس بيرصد بعض المفاتيح وساكت عن الباقي **بيكدب**. اللي بنفحصه هنا حاجة واحدة دقيقة:
    **هل فيه ملف تفضيلات في الكود مش مذكور في `SyncPolicy`؟**

⚠ الدرس اللي خلّى الشكل ده: النسخة الأولى كانت بتقرا النص الحرفي بس
  (`getSharedPreferences("x")`)، وفيه ملفات بتكتب `getSharedPreferences(SP)` و`SP` ثابت في
  نفس الملف — فخمس ملفات (**daftari_occasions · error_reports · daftari_tilawa · daftari_nav ·
  daftari_scroll**) كانت **مستخبية عن الحارس** ومتحجبة عن النسخة الاحتياطية. الحارس بقى
  بيحل الثوابت من نفس الملف، **ولو مش قادر يحل الاسم بيفشل** — مش يعدّي بصمت.

الاستثناءات:
    `UNRESOLVED_OK` تحت: الاسم اللي بيتحدد وقت التشغيل بقصد (زي `PrefsDump` اللي بيدوّر على
    كل الملفات). كل استثناء لازم يكون له سبب مكتوب.
    `PENDING` تحت: ملفات موجودة ومش مصنَّفة. **مش «تمام»** — دَين مكتوب.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app", "src", "main", "java")
POLICY = os.path.join(SRC, "com", "daftari", "sync", "SyncPolicy.kt")

PENDING = {
    # فاضي: كل الملفات اتصنّفت (batch196 + batch199).
}

UNRESOLVED_OK = {
    "app/src/main/java/com/daftari/app/ui/misc/PrefsDump.kt":
        "بيدوّر على كل ملفات التفضيلات وقت التشغيل بقصد — اسم الملف مش ثابت",
    # ٢٤ ديسمبر ٢٠٢٦ — **المرآة كانت بتفشل على الملفين دول والحارس في Gradle بيعدّيهم**،
    # لأن الاستثناءين مكتوبين في `sync-classification-guard.gradle` بس. مرآة بتقول أحمر
    # وحارس بيقول أخضر = المرآة مش مرآة. الاستثناءين هنا بنفس السبب المكتوب هناك.
    "app/src/main/java/com/daftari/app/build/sys/Sys37.kt":
        "اسم معرّف محليًا (متغيّر حلقة) — الحارس مش بيقرا النطاق؛ وبيلف على FILES كلها بقصد (نسخ احتياطي)",
    "app/src/main/java/com/daftari/app/build/sys/Sys84.kt":
        'اسم معرّف محليًا (val p = spec.split("|")) — الحارس مش بيقرا النطاق؛ وبيقرا مفتاح بصيغة "ملف|مفتاح" بقصد (استعادة إعدادات)',
}

SP_ANY = re.compile(r'getSharedPreferences\(\s*([A-Za-z_][A-Za-z0-9_]*|"[^"]*")')
CONST = r'(?:private\s+)?(?:const\s+)?val\s+%s\s*(?::\s*String\s*)?=\s*"([^"]+)"'


def scan():
    names, unresolved = {}, {}
    for base, _, files in os.walk(SRC):
        for f in files:
            if not f.endswith(".kt"):
                continue
            path = os.path.join(base, f)
            rel = os.path.relpath(path, ROOT)
            try:
                text = open(path, encoding="utf-8").read()
            except OSError:
                continue
            for m in SP_ANY.finditer(text):
                raw = m.group(1)
                if raw.startswith('"'):
                    name = raw.strip('"')
                else:
                    d = re.search(CONST % re.escape(raw), text)
                    if not d:
                        unresolved.setdefault(rel, set()).add(raw)
                        continue
                    name = d.group(1)
                names.setdefault(name, set()).add(rel)
    return names, unresolved


def main():
    if not os.path.isfile(POLICY):
        print("FAIL: مش لاقي %s" % POLICY)
        return 1
    policy = open(POLICY, encoding="utf-8").read()
    names, unresolved = scan()
    if not names:
        print("FAIL: مفيش أي ملف تفضيلات في الكود — الفحص مش بيقرا حاجة")
        return 1

    stores = re.findall(r'store\s*=\s*"([^"]*)"', policy)
    tokens = set()
    for st in stores:
        tokens.update(t for t in re.split(r"[^A-Za-z0-9_]+", st) if t)
    for grp in re.findall(r'files\s*=\s*listOf\(([^)]*)\)', policy):
        tokens.update(re.findall(r'"([^"]+)"', grp))

    covered = sorted(n for n in names if n in tokens)
    missing = sorted(n for n in names if n not in covered)
    stale = sorted(n for n in PENDING if n in covered)
    unknown = [n for n in missing if n not in PENDING]
    bad_unresolved = {f: ids for f, ids in unresolved.items() if f not in UNRESOLVED_OK}

    print("ملفات التفضيلات في app/src/main/java: %d" % len(names))
    print("  مصنَّفة في SyncPolicy: %d" % len(covered))
    print("  دَين مكتوب في PENDING: %d" % (len(missing) - len(unknown)))
    print("  غير معروفة: %d" % len(unknown))
    print("  أسماء مش قادر أحلها: %d" % len(bad_unresolved))

    failed = False
    if stale:
        failed = True
        print("\nFAIL: الملفات دي بقت مصنَّفة ولازم تتشال من PENDING:")
        for n in stale:
            print("  - %s" % n)
    if bad_unresolved:
        failed = True
        print("\nFAIL: أسماء ملفات مش قادر أحلها من الكود (متغير مش ثابت معروف):")
        for f, ids in sorted(bad_unresolved.items()):
            print("  - %s: %s" % (f, ", ".join(sorted(ids))))
        print("\nحوّلها لثابت نصي في نفس الملف، أو ضيف الملف في UNRESOLVED_OK بسبب مكتوب.")
    if unknown:
        failed = True
        print("\nFAIL: ملفات تفضيلات جديدة مش في SyncPolicy ولا في PENDING:")
        for n in unknown:
            print("  - %s  (%s)" % (n, ", ".join(sorted(names[n]))))
        print("\nصلّحها بواحدة من اتنين: صنّفها في SyncPolicy.dataTypes، أو ضيفها في PENDING بسبب مكتوب.")
    if missing:
        print("\n⚠ دَين مفتوح (مش فشل، بس مبيتصدّرش في النسخة الاحتياطية):")
        for n in missing:
            print("  - %s: %s" % (n, PENDING.get(n, "—")))
    if failed:
        return 1
    print("\nOK: كل ملف تفضيلات في الكود إما مصنَّف أو دَين مكتوب بسبب.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
