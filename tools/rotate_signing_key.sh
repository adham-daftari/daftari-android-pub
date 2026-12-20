#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — تغيير مفتاح توقيع التطبيق بعد تسريب المفتاح القديم.
#
# **مش بينفّذ أي حاجة لوحده.** كل أمر هنا بيتشغّل بإيد صاحب التطبيق، لأن فيه:
#   · كتابة أسرار في GitHub (محتاجة تشفير sealed-box بمفتاح الريبو)
#   · بصمة OAuth على جوجل
#   · وإمكانية إن نسخة قديمة ترفض التحديث فوقها
#
# السبب: `keystore/daftari.jks` و`keystore/signing.properties` كانوا في ريبو **عام**
# (كوميت 4dd0255، ٢٠ ديسمبر ٢٠٢٦ ١٠:١٤ ص). الريبو بقى private والملفات اتشالت من
# التتبّع — **بس ده مش إصلاح**: أي حد حمّلهم عنده الهوية الكاملة.
set -euo pipefail

cat <<'NOTE'
== قبل ما تبدأ ==
١) لو مفيش نسخة موزّعة للمستخدمين: التغيير رخيص، والنسخة الجديدة تتحمّل من الأول.
٢) لو فيه نسخ موزّعة: **المستخدمين لازم يسطّبوا النسخة الجديدة من الصفر** — أندرويد
   بيرفض تحديث موقّع بمفتاح مختلف (INSTALL_FAILED_UPDATE_INCOMPATIBLE).
٣) المفتاح القديم يفضل مسرّب للأبد، حتى لو الريبو اتقفل أو التاريخ اتنضّف.
NOTE

echo
echo "== ١) مفتاح جديد =="
cat <<'CMD'
keytool -genkeypair -v \
  -keystore daftari-release.jks -alias daftari \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=Daftari, OU=Personal, O=Daftari, L=Cairo, C=EG"
# الباسورد هيتطلب منك — متحفظوش في أي ملف متعقّب.
CMD

echo
echo "== ٢) الأربع قيم في GitHub Secrets =="
cat <<'CMD'
# في Settings → Secrets and variables → Actions:
#   DAFTARI_STORE_FILE      = مسار الملف على الرانر (أو base64 لو هتفكّه في خطوة)
#   DAFTARI_STORE_PASSWORD  = باسورد الـkeystore
#   DAFTARI_KEY_ALIAS       = daftari
#   DAFTARI_KEY_PASSWORD    = باسورد المفتاح
# الكود بيقراها من البيئة بس (app/build.gradle) — مفيش ملف في الريبو.
CMD

echo
echo "== ٣) البصمة الجديدة =="
cat <<'CMD'
keytool -list -v -keystore daftari-release.jks -alias daftari | grep -E 'SHA1|SHA256'
# حدّث EXPECTED_SHA1 في gradle.properties
# وحدّث بصمة عميل OAuth على جوجل (عميل أندرويد مقيّد بالبصمة) وإلا الدخول بيكسر.
CMD

echo
echo "== ٤) تنضيف التاريخ (اختياري — بعد ما الريبو بقى private) =="
cat <<'CMD'
# مش لازم لو الريبو private ومفيش نسخ موزّعة. لو قررت:
git clone --mirror git@github.com:adham-daftari/daftari-android-pub.git repo.git
cd repo.git
git filter-repo --invert-paths --path keystore/ --force
git reflog expire --expire=now --all && git gc --prune=now --aggressive
git push --force --all && git push --force --tags
# وبعدها: أي clone قديم عنده المفتاح لازم يتمسح.
CMD

echo
echo "== ٥) تحقّق بعد التغيير =="
cat <<'CMD'
gradle :app:assembleRelease   # لازم يفشل لو الأسرار مش موجودة (SIGNING_MISSING)
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
# البصمة لازم تساوي اللي في gradle.properties ومسجّلة على جوجل
CMD
