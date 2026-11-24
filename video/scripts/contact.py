import sys
from PIL import Image, ImageDraw
files = sys.argv[2:]
w, h = 360, 640
c = Image.new('RGB', (w * len(files), h + 30), 'white')
d = ImageDraw.Draw(c)
for i, f in enumerate(files):
    c.paste(Image.open(f).convert('RGB').resize((w, h)), (i * w, 30))
    d.text((i * w + 8, 8), f.split('/')[-1], fill='black')
    for y in (150, 1770):
        d.line([(i * w, 30 + y / 3), (i * w + w, 30 + y / 3)], fill=(255, 0, 0))
c.save(sys.argv[1])
