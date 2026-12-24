#!/usr/bin/env bash
# تجهيز إشعارات تطبيق الأندرويد (مرة واحدة):
# حساب خدمة صلاحيته "بعت إشعارات" بس، ومفتاحه بيتحفظ سرّي في سيرفر الإشعارات على Cloudflare
set -e
cd "$(dirname "$0")/.."
P=menyet-elnasr; SA=fcm-sender@$P.iam.gserviceaccount.com
gcloud services enable fcm.googleapis.com iam.googleapis.com --project $P -q >/dev/null 2>&1 || true
gcloud iam service-accounts describe $SA --project $P >/dev/null 2>&1 || gcloud iam service-accounts create fcm-sender --display-name "Push sender (FCM only)" --project $P -q
gcloud projects add-iam-policy-binding $P --member serviceAccount:$SA --role roles/firebasecloudmessaging.admin --condition=None -q >/dev/null && echo ROLEOK
[ -s ~/.mbfcm.json ] || gcloud iam service-accounts keys create ~/.mbfcm.json --iam-account $SA --project $P -q
chmod 600 ~/.mbfcm.json
python3 -c "import json,os;print('KEYOK',json.load(open(os.path.expanduser('~/.mbfcm.json')))['client_email'])"
if [ -s ~/.cftoken ]; then
  export CLOUDFLARE_API_TOKEN="$(tr -d ' \n\r' < ~/.cftoken)"
  cd push-cf
  npx -y wrangler@4 deploy 2>&1 | grep -iE "deployed|error|https://" | head -5
  python3 -c "import json,os;print(json.dumps(json.load(open(os.path.expanduser('~/.mbfcm.json')))))" | npx -y wrangler@4 secret put FCM_SA 2>&1 | grep -iE "success|error" | head -3
  curl -s https://minya-bus.melbialy10911.workers.dev/; echo
else
  echo "CFTOKEN_NO"
fi
