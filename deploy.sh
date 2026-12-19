#!/bin/bash
# النشر من Cloud Shell: bash deploy.sh  (المفتاح محفوظ في ~/.mbkey مش في الكود)
set -e
cd "$(dirname "$0")"
git checkout -q public/index.html
K=$(cat ~/.mbkey)
sed -i "s/apiKey:\"\"/apiKey:\"$K\"/;s/authDomain:\"\"/authDomain:\"menyet-elnasr.firebaseapp.com\"/;s/projectId:\"\"/projectId:\"menyet-elnasr\"/;s/appId:\"\"/appId:\"1:333766173626:web:9d856032d485f797abf383\"/" public/index.html
grep -q "$K" public/index.html
if [ -s ~/.mbvapid.json ]; then V=$(python3 -c "import json,os;print(json.load(open(os.path.expanduser('~/.mbvapid.json')))['publicKey'])"); sed -i "s/const VAPID=\"\";/const VAPID=\"$V\";/" public/index.html; grep -q "$V" public/index.html; fi
firebase deploy --only hosting,firestore:rules --project menyet-elnasr --non-interactive
git checkout -q public/index.html
