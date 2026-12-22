#!/usr/bin/env bash
# Signs a release APK: sign.sh <unsigned.apk> <signed.apk>
#
# The key arrives on standard input as a base64 PKCS#12 file and only ever
# exists in memory-backed storage. Every release must use the same key, or
# phones refuse the update, so the result is checked against the certificate
# recorded in release-certificate.sha256.
set -euo pipefail
umask 077
here=$(cd "$(dirname "$0")" && pwd)
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
work=$(mktemp -d /dev/shm/sign.XXXXXX)
trap 'rm -rf "$work"' EXIT

base64 -d > "$work/key.p12"
"$tools/zipalign" -P 16 -f 4 "$1" "$work/app.apk"
# The key file is protected by MyVault; this fixed word only satisfies the format.
"$tools/apksigner" sign --ks "$work/key.p12" --ks-type PKCS12 --ks-key-alias release \
  --ks-pass pass:simple-calc --out "$work/signed.apk" "$work/app.apk"
actual=$("$tools/apksigner" verify --print-certs "$work/signed.apk" 2>/dev/null |
  sed -n 's/.*certificate SHA-256 digest: //p' | sort -u)
expected=$(cat "$here/release-certificate.sha256")
if [ "$actual" != "$expected" ]; then
  echo "Wrong signing key: expected $expected, got $actual" >&2
  exit 1
fi
cp "$work/signed.apk" "$2"
echo "Signed $2"
