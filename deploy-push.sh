#!/bin/bash
# تشغيل الإشعارات (مرة واحدة بعد التحويل لخطة Blaze، وكل ما كود الإشعارات يتغير): bash deploy-push.sh
set -e
cd "$(dirname "$0")"
if [ ! -s ~/.mbvapid.json ]; then (cd functions && npm install --silent --no-audit --no-fund) && node -e "console.log(JSON.stringify(require('./functions/node_modules/web-push').generateVAPIDKeys()))" > ~/.mbvapid.json; chmod 600 ~/.mbvapid.json; fi
J=~/.mbvapid.json
PUB=$(python3 -c "import json;print(json.load(open('$J'))['publicKey'])")
PRIV=$(python3 -c "import json;print(json.load(open('$J'))['privateKey'])")
LOC=$(gcloud firestore databases describe --database='(default)' --project menyet-elnasr --format='value(locationId)' 2>/dev/null || echo nam5)
case "$LOC" in nam5|"") R=us-central1;; eur3) R=europe-west1;; *) R=$LOC;; esac
echo "قاعدة البيانات في: $LOC ← الإشعارات هتشتغل في: $R"
printf 'VAPID_PUB=%s\nVAPID_PRIV=%s\nFN_REGION=%s\n' "$PUB" "$PRIV" "$R" > functions/.env
chmod 600 functions/.env
(cd functions && npm install --silent --no-audit --no-fund)
firebase deploy --only functions --project menyet-elnasr --non-interactive --force
bash deploy.sh
echo "✔ الإشعارات اشتغلت"
