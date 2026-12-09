"""Generates the iOS PNG icon (1024 px) with the same curves as design/logo.svg.
Usage: python3 tools/ios_icon.py iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/icon-1024.png"""
import sys
from PIL import Image, ImageDraw

S, K = 1024, 4                      # drawn at 4x and downscaled (antialiasing)
f = S * K / 108

def cubic(p0, p1, p2, p3, n=80):
    return [tuple(((1-t)**3*a + 3*(1-t)**2*t*b + 3*(1-t)*t**2*c + t**3*d) * f
                  for a, b, c, d in zip(p0, p1, p2, p3)) for t in (i / n for i in range(n + 1))]

img = Image.new("RGB", (S * K, S * K), "#0E7C7B")
d = ImageDraw.Draw(img)
band = [(46*f, 72*f)] + cubic((46, 41), (49, 35.5), (51, 34), (54, 34)) + cubic((54, 34), (57, 34), (59, 35.5), (62, 41)) + [(62*f, 72*f)]
d.polygon(band, fill="#FF8A80")
curve = cubic((22, 72), (38, 72), (42, 34), (54, 34)) + cubic((54, 34), (66, 34), (70, 72), (86, 72))
w = int(4.5 * f)
d.line(curve, fill="white", width=w, joint="curve")
for x, y in (curve[0], curve[-1]):
    d.ellipse((x - w/2, y - w/2, x + w/2, y + w/2), fill="white")
d.line([(20*f, 73.5*f), (88*f, 73.5*f)], fill="white", width=int(3 * f))
img.resize((S, S), Image.LANCZOS).save(sys.argv[1])
