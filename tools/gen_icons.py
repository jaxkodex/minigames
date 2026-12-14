#!/usr/bin/env python3
"""Renders launcher and Play Store icons (pure stdlib). Geometry matches
app/src/main/res/drawable/ic_launcher_foreground.xml (108-unit viewport)."""
import zlib, struct, os, sys

BG = (0xDF, 0xF4, 0xF1)
# (x, y, size, radius, rgba)
TILES = [
    (30, 30, 22, 5, (0xFF, 0x5A, 0x4E, 1)),
    (56, 30, 22, 5, (0xFF, 0xD2, 0x3F, 1)),
    (30, 56, 22, 5, (0x16, 0x32, 0x3A, 1)),
    (56, 56, 22, 5, (0x16, 0x32, 0x3A, 0.10)),
]
SS = 4

def inside(px, py, x, y, s, r):
    if not (x <= px <= x + s and y <= py <= y + s):
        return False
    cx = min(max(px, x + r), x + s - r)
    cy = min(max(py, y + r), y + s - r)
    return (px - cx) ** 2 + (py - cy) ** 2 <= r * r

def render(size, shape):
    """shape: 'square' (store), 'round', 'legacy' (rounded square)."""
    k = (108 / size) * (0.66 if shape == "square" else 1)
    o = 54 * (1 - (0.66 if shape == "square" else 1))
    rows = []
    for j in range(size):
        row = bytearray([0])
        for i in range(size):
            acc = [0.0, 0.0, 0.0, 0.0]
            for sj in range(SS):
                for si in range(SS):
                    px = (i + (si + .5) / SS) * k + o
                    py = (j + (sj + .5) / SS) * k + o
                    a = 1.0
                    if shape == 'round':
                        a = 1.0 if (px - 54) ** 2 + (py - 54) ** 2 <= 54 ** 2 else 0.0
                    elif shape == 'legacy':
                        a = 1.0 if inside(px, py, 3, 3, 102, 20) else 0.0
                    if a == 0:
                        continue
                    c = BG
                    for (x, y, s, r, (R, G, B, A)) in TILES:
                        if inside(px, py, x, y, s, r):
                            c = tuple(c[n] * (1 - A) + (R, G, B)[n] * A for n in range(3))
                    acc[0] += c[0]; acc[1] += c[1]; acc[2] += c[2]; acc[3] += 1
            n = SS * SS
            if acc[3]:
                row += bytes([round(acc[0] / acc[3]), round(acc[1] / acc[3]),
                              round(acc[2] / acc[3]), round(255 * acc[3] / n)])
            else:
                row += bytes(4)
        rows.append(bytes(row))
    return size, b''.join(rows)

def png(path, size, shape):
    size, raw = render(size, shape)
    def chunk(t, d):
        c = struct.pack('>I', len(d)) + t + d
        return c + struct.pack('>I', zlib.crc32(t + d))
    data = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', size, size, 8, 6, 0, 0, 0)) \
        + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'wb').write(data)

if __name__ == '__main__':
    png('app/src/main/play/listings/en-US/graphics/icon/icon.png', 512, 'square')
