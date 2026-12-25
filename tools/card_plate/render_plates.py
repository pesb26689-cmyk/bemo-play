"""Render the Bemo Play card plates.

His reference card is a rendered piece: a glass note emblem on a deep navy field, glowing cyan and
magenta rims, flowing ribbon waves and a faint equalizer. The emblem is lifted from his own image;
the field, rims and ribbons are rendered here, at twice the size the card is ever drawn at, so the
app shows a real picture instead of flat vector paths.

Two plates come out of it: the card the player draws (1140x644, his picture's shape) and a wider one
for the notification, where the height is fixed by the shade.
"""
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import distance_transform_edt, median_filter, label, binary_fill_holes, \
    binary_dilation, binary_closing

SS = 2
RADIUS_FRAC = 40 / 1140
REF = '/downloads/1000202198-7308e4d8-923bde30.jpg'
rng = np.random.default_rng(11)


def smoothstep(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def emblem():
    """Lift the glass note out of his picture: a local-background matte, then the note's own shape."""
    ref = Image.open(REF).convert('RGB')
    crop = ref.crop((86, 12, 390, 358))
    rgb = np.asarray(crop, dtype=np.float32)
    lum = rgb[..., 0] * 0.30 + rgb[..., 1] * 0.55 + rgb[..., 2] * 0.15
    bg = median_filter(lum, size=41)
    alpha = np.clip((lum - bg - 6.0) / 55.0, 0, 1) ** 0.85
    alpha = np.maximum(alpha, np.clip((lum - 150.0) / 70.0, 0, 1))
    blob = alpha > 0.30
    lab, _ = label(blob)
    sizes = np.bincount(lab.ravel())
    sizes[0] = 0
    keep = binary_fill_holes(binary_closing(lab == sizes.argmax(), np.ones((9, 9))))
    keep = binary_dilation(keep, np.ones((5, 5)))
    region = np.asarray(Image.fromarray((keep * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(3)),
                        dtype=np.float32) / 255.0
    alpha = alpha * region
    alpha = np.asarray(Image.fromarray((alpha * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.6)),
                       dtype=np.float32) / 255.0
    return rgb, alpha


NOTE_RGB, NOTE_ALPHA = emblem()


def render(out_w, out_h, note_h_frac, note_y_frac, path):
    W, H = out_w * SS, out_h * SS
    radius = int(RADIUS_FRAC * W)
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    u, v = xx / (W - 1), yy / (H - 1)

    stops_u = [0.0, 0.18, 0.45, 0.75, 1.0]
    stops = np.array([[3, 16, 58], [7, 12, 44], [9, 5, 30], [22, 3, 44], [38, 4, 60]], dtype=np.float32)
    img = np.zeros((H, W, 3), dtype=np.float32)
    for c in range(3):
        img[..., c] = np.interp(u, stops_u, stops[:, c])

    def pool(cx, cy, rx, ry, color, strength):
        g = np.exp(-(((u - cx) / rx) ** 2 + ((v - cy) / ry) ** 2))
        return g[..., None] * np.array(color, dtype=np.float32) * strength

    img += pool(0.02, 0.42, 0.26, 0.50, (0, 120, 220), 0.42)
    img += pool(0.99, 0.50, 0.26, 0.55, (150, 0, 170), 0.26)
    img += pool(0.50, -0.06, 0.55, 0.34, (58, 40, 160), 0.30)
    img += pool(0.42, 0.02, 0.26, 0.20, (96, 60, 200), 0.20)

    mask = Image.new('L', (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, W - 1, H - 1], radius=radius, fill=255)
    inside = np.asarray(mask, dtype=np.float32) / 255.0
    dist = distance_transform_edt(inside > 0.5)
    line = np.exp(-(dist / (2.2 * SS)) ** 2) * inside
    halo = np.exp(-(dist / (14 * SS)) ** 2) * inside
    wide = np.exp(-(dist / (52 * SS)) ** 2) * inside
    cyan = np.array([70, 225, 255], dtype=np.float32)
    violet = np.array([130, 110, 255], dtype=np.float32)
    magenta = np.array([255, 90, 225], dtype=np.float32)
    edge = np.zeros((H, W, 3), dtype=np.float32)
    for c in range(3):
        edge[..., c] = np.where(
            u < 0.42, np.interp(u, [0, 0.42], [cyan[c], violet[c]]),
            np.interp(u, [0.42, 1], [violet[c], magenta[c]]))
    img += (line[..., None] * 1.15 + halo[..., None] * 0.55 + wide[..., None] * 0.22) * edge

    def layer(draw_fn, blur):
        lay = Image.new('RGB', (W, H), (0, 0, 0))
        draw_fn(ImageDraw.Draw(lay))
        if blur:
            lay = lay.filter(ImageFilter.GaussianBlur(blur))
        return np.asarray(lay, dtype=np.float32)

    def ribbon(cy, amp, freq, phase, width, color, alpha, blur=1.4, glow=1.2, wobble=0.12):
        xs = np.linspace(0.0, 1.0, 420)
        ys = (cy + amp * np.sin(xs * freq * 2 * np.pi + phase)
              + wobble * amp * np.sin(xs * 2.2 * 2 * np.pi + phase * 1.6))
        pts = [(float(x * W), float(y * H)) for x, y in zip(xs, ys)]

        def draw(d):
            d.line(pts, fill=tuple(int(c) for c in color), width=int(width * SS), joint='curve')
            r = width * SS / 2
            for (px, py) in (pts[0], pts[-1]):
                d.ellipse([px - r, py - r, px + r, py + r], fill=tuple(int(c) for c in color))

        canvas_add = layer(draw, blur * SS) * alpha
        canvas_add += layer(draw, 12 * SS) * alpha * glow * 0.7
        return canvas_add

    def bars(d):
        n = 84
        for i in range(n):
            f = i / (n - 1)
            if f < 0.34:
                continue
            bx = (0.02 + 0.96 * f) * W
            env = 0.28 + 0.72 * abs(np.sin(i * 0.41 + 0.6)) * (0.55 + 0.45 * np.sin(i * 1.27))
            hgt = (0.020 + 0.062 * env) * H
            col = (96, 62, 226) if i % 3 else (72, 140, 250)
            d.line([(bx, 0.215 * H - hgt), (bx, 0.215 * H + hgt)], fill=col, width=int(1.7 * SS))

    img += layer(bars, 1.0 * SS) * 0.22
    img += layer(bars, 9 * SS) * 0.16

    img += ribbon(0.300, 0.115, 0.62, 0.30, 26.0, (86, 96, 240), 0.22, 3.0, 1.4, 0.10)
    img += ribbon(0.285, 0.100, 0.70, 0.55, 10.0, (112, 126, 255), 0.40, 1.8, 1.2)
    img += ribbon(0.315, 0.130, 0.52, 2.35, 6.0, (150, 132, 255), 0.34, 1.4, 1.0, 0.14)
    img += ribbon(0.245, 0.075, 1.05, 3.95, 3.2, (66, 186, 255), 0.30, 1.1, 1.2)
    img += ribbon(0.330, 0.055, 1.45, 1.15, 2.2, (196, 108, 255), 0.22, 0.9, 0.8)
    img += ribbon(0.470, 0.045, 0.72, 3.30, 5.0, (78, 118, 245), 0.14, 2.4, 1.0, 0.10)
    img = np.clip(img, 0, 255)

    nh, nw = NOTE_ALPHA.shape
    th = int(note_h_frac * H)
    tw = int(th * nw / nh)
    rgb_big = np.asarray(Image.fromarray(NOTE_RGB.astype(np.uint8)).resize((tw, th), Image.LANCZOS),
                         dtype=np.float32)
    a_big = np.asarray(Image.fromarray((NOTE_ALPHA * 255).astype(np.uint8)).resize((tw, th), Image.LANCZOS),
                       dtype=np.float32) / 255.0
    ox = int(0.048 * W)
    oy = int(note_y_frac * H)
    canvas_a = np.zeros((H, W), dtype=np.float32)
    canvas_rgb = np.zeros((H, W, 3), dtype=np.float32)
    canvas_a[oy:oy + th, ox:ox + tw] = a_big
    canvas_rgb[oy:oy + th, ox:ox + tw] = rgb_big
    glow_a = np.asarray(Image.fromarray((canvas_a * 255).astype(np.uint8)).filter(
        ImageFilter.GaussianBlur(13 * SS)), dtype=np.float32) / 255.0
    img += glow_a[..., None] * np.array([56, 118, 240], dtype=np.float32) * 0.85
    img = img * (1 - canvas_a[..., None]) + canvas_rgb * canvas_a[..., None]

    scrim = np.exp(-(((u - 0.58) / 0.52) ** 2 + ((v - 0.80) / 0.34) ** 2))
    img *= (1 - 0.30 * scrim[..., None])
    # a soft shadow behind the title block keeps white type off the brightest ribbons
    title_scrim = np.exp(-(((u - 0.72) / 0.30) ** 2 + ((v - 0.36) / 0.30) ** 2))
    img *= (1 - 0.34 * title_scrim[..., None])
    vig = 1 - 0.30 * smoothstep(0.55, 1.30, np.sqrt(((u - 0.5) * 1.30) ** 2 + ((v - 0.45) * 1.10) ** 2))
    img *= vig[..., None]
    img += rng.normal(0, 1.8, (H, W, 1)).astype(np.float32)

    plate = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize((out_w, out_h), Image.LANCZOS)
    plate.save(path, quality=93, optimize=True)
    plate.resize((760, int(760 * out_h / out_w)), Image.LANCZOS).save(path.replace('.jpg', '_preview.png'))
    print('wrote', path, plate.size)


if __name__ == '__main__':
    render(1710, 966, 0.46, 0.07, '/tmp/card/plate_card.jpg')
    render(1710, 705, 0.74, 0.08, '/tmp/card/plate_wide.jpg')
