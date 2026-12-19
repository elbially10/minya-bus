#!/bin/bash
# فحص سريع للبيانات (قراءة بس): bash dbcheck.sh
T=$(gcloud auth print-access-token)
B="https://firestore.googleapis.com/v1/projects/menyet-elnasr/databases/(default)/documents"
for c in schedules trips users drivers points settings; do
  echo "== $c"
  curl -s -H "Authorization: Bearer $T" "$B/$c?pageSize=40" | python3 -c '
import json,sys
def v(x):
  k,val=list(x.items())[0]
  if k=="mapValue": return {a:v(b) for a,b in val.get("fields",{}).items()}
  if k=="arrayValue": return [v(b) for b in val.get("values",[])]
  return val
for d in json.load(sys.stdin).get("documents",[]):
  f={k:v(x) for k,x in d.get("fields",{}).items()}
  f.pop("logo",None); f.pop("seatNames",None)
  print(d["name"].split("/")[-1], json.dumps(f,ensure_ascii=False)[:300])'
done
