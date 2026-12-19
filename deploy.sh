#!/bin/bash
# النشر من Cloud Shell: bash deploy.sh  (المفتاح محفوظ في ~/.mbkey مش في الكود)
set -e
cd "$(dirname "$0")"
git checkout -q public/index.html
K=$(cat ~/.mbkey)
sed -i "s/apiKey:\"\"/apiKey:\"$K\"/;s/authDomain:\"\"/authDomain:\"menyet-elnasr.firebaseapp.com\"/;s/projectId:\"\"/projectId:\"menyet-elnasr\"/;s/appId:\"\"/appId:\"1:333766173626:web:9d856032d485f797abf383\"/" public/index.html
grep -q "$K" public/index.html
firebase deploy --only hosting,firestore:rules --project menyet-elnasr --non-interactive
git checkout -q public/index.html
