"""Pink variant of the logo for the Pink theme: navy -> plum, red -> pink, cream -> blush.

    python3 tools/pink_logo.py            # regenerates every *_pink image from its original

Makes drawable-nodpi/logo_emblem_pink.png and mipmap-*/ic_launcher_pink*.png. White and
transparency stay. Needs Pillow and numpy.
"""
from PIL import Image
import numpy as np

SRC = {  # logo palette
    'navy': (0x1B, 0x2A, 0x48), 'red': (0xD1, 0x27, 0x32), 'cream': (0xF3, 0xE9, 0xD2), 'white': (0xFF, 0xFF, 0xFF),
}
DST = {
    'navy': (0x7A, 0x1A, 0x4A), 'red': (0xE8, 0x4A, 0x8A), 'cream': (0xFC, 0xE1, 0xEC), 'white': (0xFF, 0xFF, 0xFF),
}

def recolor(path_in, path_out):
    im = Image.open(path_in).convert('RGBA')
    a = np.asarray(im).astype(np.float64)
    rgb = a[..., :3]
    keys = list(SRC)
    src = np.array([SRC[k] for k in keys], dtype=np.float64)
    dst = np.array([DST[k] for k in keys], dtype=np.float64)
    # Inverse-distance weights to the palette colours keep anti-aliased edges smooth.
    d = np.linalg.norm(rgb[..., None, :] - src[None, None, :, :], axis=-1) + 1e-3
    w = 1.0 / d ** 4
    w /= w.sum(axis=-1, keepdims=True)
    out = np.einsum('hwk,kc->hwc', w, dst)
    res = np.concatenate([out, a[..., 3:]], axis=-1).clip(0, 255).astype(np.uint8)
    Image.fromarray(res, 'RGBA').save(path_out, optimize=True)

if __name__ == '__main__':
    from pathlib import Path
    res = Path(__file__).resolve().parent.parent / 'app/src/main/res'
    recolor(res / 'drawable-nodpi/logo_emblem.png', res / 'drawable-nodpi/logo_emblem_pink.png')
    for density in ['mdpi', 'hdpi', 'xhdpi', 'xxhdpi', 'xxxhdpi']:
        for name in ['ic_launcher', 'ic_launcher_round', 'ic_launcher_foreground']:
            out = name.replace('ic_launcher', 'ic_launcher_pink')
            recolor(res / f'mipmap-{density}/{name}.png', res / f'mipmap-{density}/{out}.png')
