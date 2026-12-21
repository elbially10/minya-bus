#!/usr/bin/env bash
# مسح حساب نهائي بالرقم: bash tools/deluser.sh 01xxxxxxxxx
set -e
PH="$1"; [ -n "$PH" ] || { echo "اكتب الرقم"; exit 1; }
T=$(gcloud auth print-access-token)
B="https://firestore.googleapis.com/v1/projects/menyet-elnasr/databases/(default)/documents"
U=$(curl -s -H "Authorization: Bearer $T" "$B/users?pageSize=300" | python3 -c '
import json,sys
ph=sys.argv[1];m=[d["name"].split("/")[-1] for d in json.load(sys.stdin).get("documents",[]) if d["fields"].get("phone",{}).get("stringValue")==ph]
print(m[0] if len(m)==1 else "")' "$PH")
[ -n "$U" ] || { echo "NOT_FOUND_OR_MULTI"; exit 1; }
R=$(curl -s -H "Authorization: Bearer $T" "$B/users/$U" | python3 -c 'import json,sys;print(json.load(sys.stdin)["fields"].get("role",{}).get("stringValue",""))')
[ "$R" = "super" ] && { echo "REFUSE_SUPER"; exit 1; }
for c in users avatars photos pushSubs; do
  code=$(curl -s -o /dev/null -w "%{http_code}" -X DELETE -H "Authorization: Bearer $T" "$B/$c/$U"); echo "$c ${U:0:8} $code"
done
