#!/bin/bash
# يعمل أيقونات التطبيق من tools/logo.svg: bash tools/mklogo.sh "أبو البنات" "رحلات" "أمان • راحة • في الوعد"
set -e
cd "$(dirname "$0")"
N="${1:-أبو ملك}"; S="${2:-للرحلات}"; T="${3:-أمان • راحة • في الموعد}"; V="${4:-أبو البنات}"
mkdir -p ~/.fonts
[ -s ~/.fonts/Lalezar-Regular.ttf ] || curl -sL -o ~/.fonts/Lalezar-Regular.ttf "https://github.com/google/fonts/raw/main/ofl/lalezar/Lalezar-Regular.ttf"
fc-cache -f >/dev/null 2>&1 || true
mk(){ sed "s/{NAME}/$N/g;s/{SUB}/$S/g;s/{TAG}/$T/g;s/{VAN}/$V/g;s/{R}/$1/" logo.svg > _l.svg; }
O=../public/icons
mk 225; rsvg-convert -w 512 -h 512 _l.svg -o $O/icon-512.png; rsvg-convert -w 192 -h 192 _l.svg -o $O/icon-192.png; rsvg-convert -w 1024 -h 1024 _l.svg -o $O/logo-1024.png
mk 0;   rsvg-convert -w 180 -h 180 _l.svg -o $O/apple-180.png
# maskable: نفس اللوجو بس أصغر شوية جوة خلفية كاملة
sed 's#<g clip-path="url(\#sq)">#<rect width="1024" height="1024" fill="\#061419"/><g transform="translate(512 512) scale(.8) translate(-512 -512)" clip-path="url(\#sq)">#' _l.svg > _m.svg
rsvg-convert -w 512 -h 512 _m.svg -o $O/maskable-512.png
rm -f _l.svg _m.svg; ls -la $O
