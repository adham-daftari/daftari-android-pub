#!/usr/bin/env bash
set -euo pipefail
if (( $# != 2 )); then
    printf 'Usage: %s input.apk output.apk\n' "$0" >&2
    exit 2
fi
: "${ANDROID_HOME:?Set the Android SDK path}"
: "${DAFTARI_KS_PASS:?Set the signing store password in the environment}"
sdk_tools="$ANDROID_HOME/build-tools/33.0.2"
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
python3 - "$1" "$work/repacked.apk" <<'PY'
import sys
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED
with ZipFile(sys.argv[1]) as src, ZipFile(sys.argv[2], 'w', ZIP_DEFLATED, compresslevel=9) as dst:
    for entry in src.infolist():
        name = entry.filename
        upper = name.upper()
        if upper.startswith('META-INF/') and (upper.endswith(('.SF', '.RSA', '.DSA', '.EC')) or upper == 'META-INF/MANIFEST.MF'):
            continue
        # Android requires resources.arsc to be stored and aligned; preserve native loadability too.
        method = ZIP_STORED if name == 'resources.arsc' or (name.startswith('lib/') and name.endswith('.so')) else ZIP_DEFLATED
        dst.writestr(name, src.read(entry), compress_type=method, compresslevel=9)
PY
"$sdk_tools/zipalign" -p 4 "$work/repacked.apk" "$work/aligned.apk"
# بوابة الأصول: لا توقيع لحزمة فيها مادة ممنوعة أو غير مسجَّلة.
"$here/verify-release-assets.sh" "$work/aligned.apk"
"$sdk_tools/apksigner" sign --ks "${DAFTARI_KEYSTORE:-$HOME/daftari.keystore}" --ks-key-alias daftari --ks-pass env:DAFTARI_KS_PASS --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --out "$2" "$work/aligned.apk"
"$sdk_tools/zipalign" -c -p 4 "$2"
"$sdk_tools/apksigner" verify --verbose "$2"
