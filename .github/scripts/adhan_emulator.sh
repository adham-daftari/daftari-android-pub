#!/bin/bash
# ٢٢ ديسمبر ٢٠٢٦ — **الخطوة كانت بتقع قبل ما تنفّذ أي سكربت.**
# اللوج الحرفي: `/usr/bin/sh: 1: Syntax error: end of file unexpected (expecting "}")`.
# السبب مش التعليقات: `reactivecircus/android-emulator-runner` بينفّذ الـ`script`
# **سطر سطر** بـ`sh -c` (اللوج: `[command]/usr/bin/sh -c set -u` بعده
# `[command]/usr/bin/sh -c step() {`). فأي دالة أو `if` أو حلقة على أكتر من سطر
# بتتكسر: `{` بيتفتح في عملية وبيقفل في عملية تانية. الحل: السكربت كله في ملف
# والـworkflow بينادي سطر واحد — `bash .github/scripts/adhan_emulator.sh`،
# زي ما route-shots بيعمل بالظبط.
set -u

step() {
  echo "--- STEP $1 (timeout $2s) ---"
  timeout --signal=KILL "$2" bash ".github/scripts/$1.sh"
  code=$?
  if [ "$code" = "124" ] || [ "$code" = "137" ]; then
    echo "STEP-TIMEOUT name=$1 seconds=$2"
    exit 1
  elif [ "$code" != "0" ]; then
    echo "STEP-FAILED name=$1 code=$code"
    exit "$code"
  fi
  echo "--- STEP $1 OK ---"
}

# ٢٣ ديسمبر ٢٠٢٣ — **الفيديو آخر خطوة.** في الجولة اللي فاتت `adhan_screen` وقع لأن
# `screenrecord` ماقالش ملف (`adb: error: failed to stat remote object '/sdcard/adhan.mp4'`)،
# والجوب وقف قبل `adhan_audio_check` و`adhkar_sound_check` — فضاع الدليل المقيس بسبب
# دليل مساعد. القياس الأول، والفيديو في الآخر.
step adhan_audio_check 420
step mushaf_selector_shots 300
# ٢٣ ديسمبر ٢٠٢٦ — ضربت السقف: `STEP-TIMEOUT name=adhkar_source_shots seconds=300` وهي بتلف
# ١٣٣ باب (وقفت عند `group 6/133`). المهلة ٦٠٠ — السبب وقت مش فشل.
# ٢٣ ديسمبر ٢٠٢٦ — **الترتيب:** خطوة الصوت الأول. في الجولة اللي فاتت `adhkar_source_shots`
# ضربت السقف فالجوب وقف قبل `adhkar_sound_check`، فضاع الدليل المهم بسبب خطوة تانية.
step adhkar_sound_check 240
# ٢٣ ديسمبر ٢٠٢٦ — ١٢ باب ≈ ١٠ دقايق، والسقف ٤٢٠ ثانية. ٦ أبواب ≈ ٥ دقايق: تخلص.
export ADHKAR_GROUPS_LIMIT=6
step adhkar_source_shots 420
step adhan_screen 300
