#!/bin/bash
# فحص حساب في تسجيل الدخول (قراءة بس): bash authcheck.sh 01xxxxxxxxx
T=$(gcloud auth print-access-token)
curl -s -X POST -H "Authorization: Bearer $T" -H "x-goog-user-project: menyet-elnasr" -H "Content-Type: application/json" \
  "https://identitytoolkit.googleapis.com/v1/projects/menyet-elnasr/accounts:lookup" \
  -d "{\"email\":[\"$1@minyabus.app\"]}" | python3 -c '
import json,sys,datetime
d=json.load(sys.stdin)
if "users" not in d: print("NOT FOUND", d); sys.exit()
for u in d["users"]:
  f=lambda k: datetime.datetime.fromtimestamp(int(u.get(k,0))/1000).isoformat() if u.get(k) else "-"
  print("uid",u["localId"],"disabled",u.get("disabled",False),"created",f("createdAt"),"lastLogin",f("lastLoginAt"),"pwUpdated",u.get("passwordUpdatedAt"))'
