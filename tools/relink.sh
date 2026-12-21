#!/usr/bin/env bash
# تصليح ربط: حساب "سواق جديد" ← عربية MvkpC5LSOWcHKcuaPZd6، وحساب "راكب جديد" يرجع راكب
set -e
T=$(gcloud auth print-access-token)
B="https://firestore.googleapis.com/v1/projects/menyet-elnasr/databases/(default)/documents"
CAR=MvkpC5LSOWcHKcuaPZd6
uids=$(curl -s -H "Authorization: Bearer $T" "$B/users?pageSize=300" | python3 -c '
import json,sys
for d in json.load(sys.stdin).get("documents",[]):
  i=d["name"].split("/")[-1]
  if i.startswith("Pl0oMb09"): print("DRV="+i)
  if i.startswith("ecueppGV"): print("PAS="+i)')
eval "$uids"; [ -n "$DRV" ] && [ -n "$PAS" ] || { echo "MISSING"; exit 1; }
patch(){ curl -s -X PATCH -H "Authorization: Bearer $T" -H "content-type: application/json" "$B/$1" -d "$2" | python3 -c 'import json,sys;d=json.load(sys.stdin);print("ERR",d["error"]["message"]) if "error" in d else print("OK",d["name"].split("/")[-1][:10])'; }
patch "users/$DRV?updateMask.fieldPaths=driverId" "{\"fields\":{\"driverId\":{\"stringValue\":\"$CAR\"}}}"
patch "users/$PAS?updateMask.fieldPaths=role&updateMask.fieldPaths=driverId&updateMask.fieldPaths=perms" '{"fields":{"role":{"stringValue":"passenger"},"perms":{"mapValue":{}}}}'
patch "drivers/$CAR?updateMask.fieldPaths=uid" "{\"fields\":{\"uid\":{\"stringValue\":\"$DRV\"}}}"
