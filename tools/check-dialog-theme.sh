#!/bin/bash
# حارس ثيم الحوارات: يتأكد إن كل حوار في التطبيق لسه بياخد لوحة التطبيق من الثيم.
#
# ليه مش بنمنع AlertDialog.Builder(c) العريان: بعد baa089c الشكل العريان ده هو
# الشكل الصحيح — الثيم (Theme.Daftari → alertDialogTheme) هو اللي بيدّي الورقة
# واللون والخط والأزرار. منع الاستدعاء العريان كان هيفشل ٩٥ موضع سليم.
# اللي بنمنعه هو الحوار اللي بيعمل opt-out: ثيم صريح، أو ContextThemeWrapper،
# أو ستايل حوار فاتح/غامق مكتوب بالإيد. وأي كسر في توجيه الثيم نفسه.
#
# الاستخدام: tools/check-dialog-theme.sh
set -u
ROOT=$(cd "$(dirname "$0")/.." && pwd)
SRC="$ROOT/app/src/main/java"
RES="$ROOT/app/src/main/res"
FAIL=0

chk() { # chk "وصف" "عدد مطلوب" "الأمر"
  local label="$1" want="$2"; shift 2
  local hits; hits=$("$@" 2>/dev/null | wc -l | tr -d ' ')
  if [ "$hits" != "$want" ]; then
    echo "GUARD FAIL: $label — لقيت $hits والمتوقع $want"
    "$@" 2>/dev/null | head -5
    FAIL=1
  else
    echo "OK: $label ($hits)"
  fi
}

# ١) مفيش ثيم صريح على أي AlertDialog.Builder (الوسيط التاني هو ستايل الحوار)
chk "AlertDialog.Builder بثيم صريح" 0 \
  grep -rnE 'AlertDialog\.Builder\([^)]*,' --include=*.kt "$SRC"

# ٢) مفيش ContextThemeWrapper — بيلفّ الكونtekست بثيم تاني، فالحوار بيخرج عن ثيم التطبيق
chk "ContextThemeWrapper" 0 \
  grep -rn 'ContextThemeWrapper' --include=*.kt "$SRC"

# ٣) مفيش ستايل حوار Material/AppCompat مكتوب بالإيد
chk "ستايل حوار مكتوب بالإيد" 0 \
  grep -rnE 'Theme\.MaterialComponents\.(Light|Dark)?\.?Dialog|Theme\.AppCompat\.(Light|Dark)?\.?Dialog|android\.R\.style\.Theme[_.].*Dialog' --include=*.kt "$SRC"

# ٤) الثيم لسه بيوجّه الحوارات للـoverlay بتاعنا (فحص إيجابي: تعديل themes.xml ما يشيلهوش بصمت)
chk "توجيه alertDialogTheme" 1 \
  grep -c 'name="alertDialogTheme">@style/ThemeOverlay.Daftari.Dialog' "$RES/values/themes.xml"
chk "توجيه materialAlertDialogTheme" 1 \
  grep -c 'name="materialAlertDialogTheme">@style/ThemeOverlay.Daftari.Dialog' "$RES/values/themes.xml"
chk "الـoverlay نفسه موجود" 1 \
  grep -c 'name="ThemeOverlay.Daftari.Dialog"' "$RES/values/themes.xml"

# ٥) مفيش values-night بيعيد تعريف الحوار (الألوان مقصودة ثابتة)
if [ -f "$RES/values-night/themes.xml" ] && grep -q 'Dialog' "$RES/values-night/themes.xml"; then
  echo "GUARD FAIL: values-night/themes.xml بيعيد تعريف حوار — الألوان مقصودة ثابتة مش DayNight"
  FAIL=1
fi

[ "$FAIL" = 0 ] && echo "GUARD OK: كل الحوارات على ثيم التطبيق" || echo "GUARD FAILED"
exit $FAIL
