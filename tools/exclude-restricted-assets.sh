#!/usr/bin/env bash
# يستبعد من البناء الأصول الممنوعة في tools/release-assets-allowlist.txt، ويُرجعها كما هي.
# الاستخدام: tools/exclude-restricted-assets.sh start|stop
# لا يحذف شيئًا: ينقل إلى $DAFTARI_HOLD (افتراضيًا ~/daftari-assets-hold) ويعيده بنفس المسار.
set -euo pipefail
mode="${1:?usage: exclude-restricted-assets.sh start|stop}"
root=$(cd "$(dirname "$0")/.." && pwd)
hold="${DAFTARI_HOLD:-$HOME/daftari-assets-hold}"
assets="$root/app/src/main/assets"
paths=(adhkar.json anaslim library)
case "$mode" in
  start)
    mkdir -p "$hold"
    for p in "${paths[@]}"; do
      if [ -e "$assets/$p" ]; then
        mkdir -p "$hold/$(dirname "$p")"
        mv "$assets/$p" "$hold/$p"
        echo "held: $p"
      fi
    done
    ;;
  stop)
    for p in "${paths[@]}"; do
      if [ -e "$hold/$p" ]; then
        mkdir -p "$assets/$(dirname "$p")"
        mv "$hold/$p" "$assets/$p"
        echo "restored: $p"
      fi
    done
    ;;
  *) echo "unknown mode: $mode" >&2; exit 2 ;;
esac
