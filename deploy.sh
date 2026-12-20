#!/bin/bash
# النشر من Cloud Shell: bash deploy.sh  (المفتاح محفوظ في ~/.mbkey مش في الكود)
set -e
cd "$(dirname "$0")"
git checkout -q public/index.html
K=$(cat ~/.mbkey)
sed -i "s/apiKey:\"\"/apiKey:\"$K\"/;s/authDomain:\"\"/authDomain:\"menyet-elnasr.firebaseapp.com\"/;s/projectId:\"\"/projectId:\"menyet-elnasr\"/;s/appId:\"\"/appId:\"1:333766173626:web:9d856032d485f797abf383\"/" public/index.html
grep -q "$K" public/index.html
sed -i "s/APP_VER='__BUILD__'/APP_VER='$(date +%s)'/" public/index.html
mkdir -p public/img; cp public/icons/icon-192.png public/img/am3-192.png; cp public/icons/icon-512.png public/img/am3-512.png; cp public/icons/maskable-512.png public/img/am3-mask.png; cp public/icons/apple-180.png public/img/am3-180.png
command -v rsvg-convert >/dev/null || sudo apt-get install -y -qq librsvg2-bin >/dev/null 2>&1; python3 -c 'import qrcode' 2>/dev/null || pip3 install --user -q qrcode 2>/dev/null; python3 tools/mkqr.py >/dev/null && rsvg-convert -w 1080 public/qr.svg -o public/qr.png || echo 'QR skipped'
firebase deploy --only hosting,firestore:rules --project menyet-elnasr --non-interactive
git checkout -q public/index.html
