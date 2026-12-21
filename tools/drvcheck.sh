#!/usr/bin/env bash
# فحص ربط السواقين بالعربيات والرحلات (قراءة بس)
T=$(gcloud auth print-access-token)
B="https://firestore.googleapis.com/v1/projects/menyet-elnasr/databases/(default)/documents"
get(){ curl -s -H "Authorization: Bearer $T" "$B/$1?pageSize=300"; }
python3 - "$(get drivers)" "$(get users)" "$(get trips)" "$(get schedules)" <<'P'
import json,sys
def v(x):
  k,val=list(x.items())[0]
  if k=="mapValue": return {a:v(b) for a,b in val.get("fields",{}).items()}
  if k=="arrayValue": return [v(b) for b in val.get("values",[])]
  return val
def docs(s): return [(d["name"].split("/")[-1],{k:v(x) for k,x in d.get("fields",{}).items()}) for d in json.loads(s).get("documents",[])]
dr,us,tr,sc=[docs(a) for a in sys.argv[1:5]]
print("== DRIVERS"); [print(i,"|",f.get("name"),"| uid",f.get("uid","-"),"| active",f.get("active")) for i,f in dr]
print("== STAFF USERS"); [print(i[:8],"|",f.get("name"),"|",f.get("role"),"| drv",f.get("driverId","-"),"|",f.get("status")) for i,f in us if f.get("role")!="passenger"]
print("== TRIPS"); [print(i[:22],"|",f.get("date"),f.get("time"),"| drv",f.get("driverId","-"),"| hidden",f.get("hidden",False)) for i,f in sorted(tr,key=lambda x:x[1].get("date",""))[-15:]]
print("== SCHEDULES"); [print(i[:12],"|",f.get("time"),f.get("dir"),"| drv",f.get("driverId","-"),"| days",f.get("days"),"| active",f.get("active")) for i,f in sc]
P
