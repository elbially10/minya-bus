#!/usr/bin/env bash
# قايمة الحسابات: الرقم والدور والعربية (قراءة بس)
T=$(gcloud auth print-access-token)
curl -s -H "Authorization: Bearer $T" "https://firestore.googleapis.com/v1/projects/menyet-elnasr/databases/(default)/documents/users?pageSize=300" | python3 -c '
import json,sys
for d in json.load(sys.stdin).get("documents",[]):
  f=d["fields"];g=lambda k:list(f.get(k,{"x":"-"}).values())[0]
  print(d["name"].split("/")[-1][:8],g("phone"),g("role"),g("status"),g("driverId"),g("name"))'
