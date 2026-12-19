#!/bin/bash
# تغيير باسورد أي حساب: bash resetpw.sh 01xxxxxxxxx
# الباسورد الجديد بيتكتب هنا ومش بيظهر على الشاشة
set -e
P="$1"; [ -z "$P" ] && { echo "اكتب رقم الموبايل: bash resetpw.sh 01xxxxxxxxx"; exit 1; }
T=$(gcloud auth print-access-token)
H=(-H "Authorization: Bearer $T" -H "x-goog-user-project: menyet-elnasr" -H "Content-Type: application/json")
U="https://identitytoolkit.googleapis.com/v1/projects/menyet-elnasr/accounts"
ID=$(curl -s -X POST "${H[@]}" "$U:lookup" -d "{\"email\":[\"$P@minyabus.app\"]}" | python3 -c 'import json,sys;d=json.load(sys.stdin);print(d["users"][0]["localId"] if d.get("users") else "")')
[ -z "$ID" ] && { echo "الرقم ده مش متسجل"; exit 1; }
read -s -p "الباسورد الجديد (6 حروف أو أكتر): " A; echo
read -s -p "اكتبه تاني: " B; echo
[ "$A" != "$B" ] && { echo "الاتنين مش زي بعض، جرب تاني"; exit 1; }
[ ${#A} -lt 6 ] && { echo "قصير، لازم 6 على الأقل"; exit 1; }
J=$(python3 -c 'import json,sys;print(json.dumps({"localId":sys.argv[1],"password":sys.argv[2]}))' "$ID" "$A")
R=$(curl -s -X POST "${H[@]}" "$U:update" -d "$J")
echo "$R" | grep -q '"localId"' && echo "✔ الباسورد اتغير. ادخل بيه دلوقتي" || echo "مشكلة: $R"
