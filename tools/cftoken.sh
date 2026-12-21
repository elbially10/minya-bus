#!/usr/bin/env bash
# بيحفظ مفتاح Cloudflare سرّي (مش بيظهر على الشاشة)
read -r -s -p "Paste Cloudflare token then press Enter: " T; echo
T=$(printf '%s' "$T" | tr -d ' \r\n')
if [ ${#T} -lt 20 ]; then echo "TOKEN_TOO_SHORT"; exit 1; fi
umask 077; printf '%s' "$T" > ~/.cftoken; echo "TOKEN_SAVED"
