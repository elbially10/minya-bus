#!/usr/bin/env python3
"""QR الكود بتاع التطبيق (بوستر جاهز للطباعة والمشاركة).
التشغيل في Cloud Shell:  python3 tools/mkqr.py && rsvg-convert -w 1080 public/qr.svg -o public/qr.png
اسم المصمم مكتوب جوه نص الكود نفسه (مستوى تصحيح H) وتحته كمان، فلو حد قص الاسم من النص الكود مش هيشتغل.
"""
import base64, os, sys

URL = os.environ.get("QR_URL", "https://menyet-elnasr.web.app/?src=qr")
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)


def matrix(data):
    try:
        import qrcode
        q = qrcode.QRCode(error_correction=qrcode.constants.ERROR_CORRECT_H, border=0, version=int(os.environ.get('QR_VER', '7')))
        q.add_data(data); q.make(fit=False)
        return [list(r) for r in q.get_matrix()]
    except ImportError:
        pass
    from reportlab.graphics.barcode import qrencoder as qe
    q = qe.QRCode(int(os.environ.get('QR_VER', '7')), qe.QRErrorCorrectLevel.H)
    q.addData(data); q.make()
    n = q.getModuleCount()
    return [[bool(q.isDark(r, c)) for c in range(n)] for r in range(n)]


def b64(path, mime):
    with open(path, "rb") as f:
        return "data:%s;base64,%s" % (mime, base64.b64encode(f.read()).decode())


def main():
    M = matrix(URL)
    n = len(M)
    W, H = 1080, 1440
    qs = 720                      # مقاس الكود
    qx, qy = (W - qs) // 2, 400
    m = qs / n                     # مقاس كل مربع
    logo = os.path.join(ROOT, "public", "icons", "logo-1024.png")
    logo_uri = b64(logo, "image/png") if os.path.exists(logo) else ""

    def finder(r, c):
        return (r < 7 and c < 7) or (r < 7 and c >= n - 7) or (r >= n - 7 and c < 7)

    # منطقة نص الكود (البادج): لازم تفضل أقل من ~10% من مساحة الكود
    bw, bh = int(qs * 0.32), int(qs * 0.22)
    bx, by = qx + (qs - bw) / 2, qy + (qs - bh) / 2
    out = []
    for r in range(n):
        for c in range(n):
            if not M[r][c] or finder(r, c):
                continue
            x, y = qx + c * m, qy + r * m
            if bx - m < x < bx + bw and by - m < y < by + bh:
                continue
            out.append('<rect x="%.2f" y="%.2f" width="%.2f" height="%.2f" rx="%.2f"/>' % (x - .01, y - .01, m + .02, m + .02, m * .12))
    fin = []
    for (r, c) in [(0, 0), (0, n - 7), (n - 7, 0)]:
        x, y = qx + c * m, qy + r * m
        fin.append('<rect x="%.2f" y="%.2f" width="%.2f" height="%.2f" rx="%.2f" fill="none" stroke="#071b21" stroke-width="%.2f"/>' % (x + m / 2, y + m / 2, 6 * m, 6 * m, m * .8, m))
        fin.append('<rect x="%.2f" y="%.2f" width="%.2f" height="%.2f" rx="%.2f" fill="#071b21"/>' % (x + 2 * m, y + 2 * m, 3 * m, 3 * m, m * .4))

    lz = "Lalezar, 'Noto Kufi Arabic', 'DejaVu Sans', sans-serif"
    en = "'Poppins', 'DejaVu Sans', Arial, sans-serif"
    av = int(bh * 0.50)
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="{W}" height="{H}" viewBox="0 0 {W} {H}">
<defs>
 <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#08242c"/><stop offset=".55" stop-color="#0d3640"/><stop offset="1" stop-color="#2a1a16"/></linearGradient>
 <linearGradient id="gold" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#ffe6a8"/><stop offset=".5" stop-color="#f5cf7a"/><stop offset="1" stop-color="#c8913a"/></linearGradient>
 <radialGradient id="glow" cx=".5" cy=".42" r=".6"><stop offset="0" stop-color="#ff7a45" stop-opacity=".28"/><stop offset="1" stop-color="#ff7a45" stop-opacity="0"/></radialGradient>
 <clipPath id="avc"><circle cx="{W/2}" cy="{by + bh*0.36}" r="{av/2}"/></clipPath>
</defs>
<rect width="{W}" height="{H}" fill="url(#bg)"/><rect width="{W}" height="{H}" fill="url(#glow)"/>
<rect x="22" y="22" width="{W-44}" height="{H-44}" rx="46" fill="none" stroke="url(#gold)" stroke-width="5"/>
<text x="{W/2}" y="150" text-anchor="middle" font-family="{lz}" font-size="104" fill="url(#gold)" stroke="#071b21" stroke-width="3" paint-order="stroke">أبو البنات للرحلات</text>
<text x="{W/2}" y="238" text-anchor="middle" font-family="{lz}" font-size="50" fill="#ffffff">امسح الكود وافتح التطبيق على طول</text>
<text x="{W/2}" y="292" text-anchor="middle" font-family="{lz}" font-size="34" fill="#9fc3c6">منية النصر ⇄ موقف السلام</text>
<rect x="{qx-4*m:.1f}" y="{qy-4*m:.1f}" width="{qs+8*m:.1f}" height="{qs+8*m:.1f}" rx="40" fill="#ffffff"/>
<g fill="#071b21">{''.join(out)}</g>
{''.join(fin)}
<rect x="{bx}" y="{by}" width="{bw}" height="{bh}" rx="26" fill="#ffffff" stroke="#f5cf7a" stroke-width="5"/>
{f'<image x="{W/2-av/2}" y="{by + bh*0.36 - av/2}" width="{av}" height="{av}" preserveAspectRatio="xMidYMid slice" xlink:href="{logo_uri}" clip-path="url(#avc)"/>' if logo_uri else ''}
<circle cx="{W/2}" cy="{by + bh*0.36}" r="{av/2}" fill="none" stroke="#f5cf7a" stroke-width="4"/>
<text x="{W/2}" y="{by + bh*0.80}" text-anchor="middle" font-family="{en}" font-size="{bh*0.115:.1f}" font-weight="500" fill="#071b21">Designed By</text>
<text x="{W/2}" y="{by + bh*0.95}" text-anchor="middle" font-family="{en}" font-size="{bh*0.125:.1f}" font-weight="700" fill="#c8572f">Mahmoud Elbialy</text>
<text x="{W/2}" y="{qy+qs+4*m+70:.0f}" text-anchor="middle" font-family="{lz}" font-size="40" fill="#ffffff">بعد ما يفتح دوس «ثبّت التطبيق» وهيتحط على الشاشة</text>
<text x="{W/2}" y="{H-92}" text-anchor="middle" font-family="{en}" font-size="40" font-weight="700" fill="url(#gold)">Designed By Mahmoud Elbialy</text>
<text x="{W/2}" y="{H-48}" text-anchor="middle" font-family="{en}" font-size="30" fill="#9fc3c6">01063468432 · menyet-elnasr.web.app</text>
</svg>'''
    dst = os.path.join(ROOT, "public", "qr.svg")
    with open(dst, "w", encoding="utf-8") as f:
        f.write(svg)
    print("ok", n, "modules ->", dst)


if __name__ == "__main__":
    main()
