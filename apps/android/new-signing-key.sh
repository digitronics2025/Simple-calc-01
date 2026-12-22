#!/usr/bin/env bash
# Writes a new signing key to standard output as a base64 PKCS#12 file, and its
# public fingerprint to release-certificate.sha256. Used once, on 2026-12-22.
# A phone with the app installed refuses updates signed with any other key.
set -euo pipefail
umask 077
here=$(cd "$(dirname "$0")" && pwd)
if [ -e "$here/release-certificate.sha256" ]; then
  echo "A release key already exists. Do not replace it." >&2
  exit 1
fi
work=$(mktemp -d /dev/shm/key.XXXXXX)
trap 'rm -rf "$work"' EXIT
keytool -genkeypair -storetype PKCS12 -keystore "$work/key.p12" -storepass simple-calc -alias release \
  -keyalg EC -groupname secp256r1 -validity 18250 -dname "CN=Dr. BADAWI Abdalsalam, O=Simple Calc" >&2
keytool -exportcert -keystore "$work/key.p12" -storepass simple-calc -alias release 2>/dev/null |
  sha256sum | cut -d' ' -f1 > "$here/release-certificate.sha256"
base64 -w0 "$work/key.p12"
