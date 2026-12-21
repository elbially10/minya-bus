#!/usr/bin/env bash
# بيبني تطبيق أندرويد (APK) للموقع ويحطه في public/abu-elbanat.apk
# مفتاح التوقيع بيتعمل مرة واحدة ويتحفظ في ~/.mbapk (متتمسحوش، من غيره مينفعش تعمل تحديث للتطبيق)
set -e
cd "$(dirname "$0")/.."
ROOT=$(pwd); K=~/.mbapk; mkdir -p $K; chmod 700 $K
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64; export PATH=$JAVA_HOME/bin:$PATH
SDK=~/android-sdk; export ANDROID_HOME=$SDK ANDROID_SDK_ROOT=$SDK
if [ ! -x $SDK/cmdline-tools/latest/bin/sdkmanager ]; then
  echo ">> بنزّل أدوات أندرويد (مرة واحدة)…"; mkdir -p $SDK/cmdline-tools; cd /tmp
  curl -sSLo clt.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
  rm -rf cmdline-tools && unzip -q clt.zip && rm -rf $SDK/cmdline-tools/latest && mv cmdline-tools $SDK/cmdline-tools/latest; cd "$ROOT"
fi
yes | $SDK/cmdline-tools/latest/bin/sdkmanager --licenses >/dev/null 2>&1 || true
$SDK/cmdline-tools/latest/bin/sdkmanager "platforms;android-34" "build-tools;34.0.0" >/dev/null
# مفتاح التوقيع
if [ ! -f $K/key.jks ]; then
  head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' > $K/pass; chmod 600 $K/pass
  keytool -genkeypair -keystore $K/key.jks -alias abuelbanat -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$(cat $K/pass)" -keypass "$(cat $K/pass)" -dname "CN=Abu Elbanat Trips, O=Mahmoud Elbialy, C=EG" >/dev/null 2>&1
  echo ">> اتعمل مفتاح توقيع جديد في $K (خد منه نسخة احتياطي)"
fi
FP=$(keytool -list -v -keystore $K/key.jks -alias abuelbanat -storepass "$(cat $K/pass)" | grep 'SHA256:' | head -1 | sed 's/.*SHA256: *//')
mkdir -p public/.well-known
cat > public/.well-known/assetlinks.json <<J
[{"relation":["delegate_permission/common.handle_all_urls"],"target":{"namespace":"android_app","package_name":"com.abuelbanat.trips","sha256_cert_fingerprints":["$FP"]}}]
J
# الأيقونات من لوجو التطبيق
command -v rsvg-convert >/dev/null || sudo apt-get install -y -qq librsvg2-bin >/dev/null 2>&1
L=$ROOT/public/icons/icon-512.png; R=android/app/src/main/res
mk(){ printf '<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="512" height="512"><image width="512" height="512" xlink:href="data:image/png;base64,%s"/></svg>' "$(base64 -w0 "$1")" > /tmp/ic.svg; rsvg-convert -w $2 -h $2 /tmp/ic.svg -o "$3"; }
for d in mdpi:48 hdpi:72 xhdpi:96 xxhdpi:144 xxxhdpi:192; do mkdir -p $R/mipmap-${d%%:*}; mk $L ${d##*:} $R/mipmap-${d%%:*}/ic_launcher.png; done
mk $L 288 $R/drawable/splash.png
# ربط التطبيق بمشروع فايربيز (مرة واحدة) عشان إشعارات جوجل
G=android/app/google-services.json
if [ ! -s $G ]; then
  AID=$(firebase apps:list ANDROID --project menyet-elnasr 2>/dev/null | grep -o '1:[0-9]*:android:[0-9a-f]*' | head -1)
  if [ -z "$AID" ]; then firebase apps:create ANDROID "Abu Elbanat App" --package-name com.abuelbanat.trips --project menyet-elnasr --non-interactive >/dev/null
    AID=$(firebase apps:list ANDROID --project menyet-elnasr | grep -o '1:[0-9]*:android:[0-9a-f]*' | head -1); fi
  firebase apps:sdkconfig ANDROID "$AID" --project menyet-elnasr --out $G >/dev/null 2>&1 || firebase apps:sdkconfig ANDROID "$AID" --project menyet-elnasr | sed -n '/^{/,/^}/p' > $G
  echo ">> التطبيق اتربط بفايربيز: $AID"
fi
VC=$(date +%s); VC=$(( (VC - 1790000000) / 60 ))
cd android
MB_KS=$K/key.jks MB_KP="$(cat $K/pass)" MB_VC=$VC MB_VN="1.$VC" gradle -q assembleRelease --no-daemon
rm -f "$ROOT/public/abu-elbanat.apk"; cp app/build/outputs/apk/release/app-release.apk ~/abu-elbanat.apk
cd "$ROOT"; ls -la ~/abu-elbanat.apk; echo "SHA256 $FP"
# نرفع النسخة الجديدة على سيرفر Cloudflare: التطبيقات المتثبتة هتلاقيها وتحدّث نفسها، ولينك التنزيل يجيب الجديد
mkdir -p push-cf/public; cp ~/abu-elbanat.apk push-cf/public/abu-elbanat.apk
printf '{"vc":%s,"vn":"1.%s","note":"%s"}\n' "$VC" "$VC" "${MB_NOTE:-}" > push-cf/public/app.json
if [ -s ~/.cftoken ]; then
  (cd push-cf && CLOUDFLARE_API_TOKEN="$(tr -d ' \n\r' < ~/.cftoken)" npx -y wrangler@3 deploy 2>&1 | grep -iE "deployed|error|uploaded" | head -4)
  curl -s "https://minya-bus.melbialy10911.workers.dev/app.json?t=$VC"; echo
  curl -s -o /dev/null -w "apk online %{http_code} %{size_download} bytes\n" "https://minya-bus.melbialy10911.workers.dev/abu-elbanat.apk?t=$VC"
else echo "NO_CFTOKEN: النسخة متنزلتش على السيرفر"; fi
