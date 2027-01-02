#!/usr/bin/env python3
"""Build high-resolution transparent Rem atlases; room art is never read or changed."""
from __future__ import annotations

import base64
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
RAW = ROOT / "app" / "src" / "main" / "res" / "raw"
ASSETS = ROOT / "build-assets"
GENERATED = ASSETS / "generated"
BASE = ASSETS / "rem_character_sheet.png"
WALK = ASSETS / "rem_walk_sheet.png"
DETAIL = ASSETS / "rem_detail_sheet.png"
CELL_W, CELL_H = 256, 768
COLS = ROWS = 4


def clean_alpha(image: Image.Image) -> Image.Image:
    rgba = np.asarray(image.convert("RGBA")).copy()
    rgba[rgba[:, :, 3] < 8, 3] = 0
    return Image.fromarray(rgba, "RGBA")


def full_frame(sheet: Image.Image, index: int) -> Image.Image:
    col, row = index % 4, index // 4
    return clean_alpha(sheet.crop((col * 256, row * 768, (col + 1) * 256, (row + 1) * 768)))


def remove_detached_specks(image: Image.Image, min_area: int = 256) -> Image.Image:
    """Keep connected character/prop pieces and discard tiny stray alpha islands."""
    rgba = np.asarray(image.convert("RGBA")).copy()
    mask = rgba[:, :, 3] > 12
    height, width = mask.shape
    visited = np.zeros(mask.shape, dtype=bool)
    keep = np.zeros(mask.shape, dtype=bool)
    for start_y, start_x in zip(*np.where(mask)):
        if visited[start_y, start_x]:
            continue
        stack = [(int(start_y), int(start_x))]
        visited[start_y, start_x] = True
        component = []
        while stack:
            y, x = stack.pop()
            component.append((y, x))
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    if dx == 0 and dy == 0:
                        continue
                    ny, nx = y + dy, x + dx
                    if 0 <= ny < height and 0 <= nx < width and mask[ny, nx] and not visited[ny, nx]:
                        visited[ny, nx] = True
                        stack.append((ny, nx))
        if len(component) >= min_area:
            ys, xs = zip(*component)
            keep[np.asarray(ys), np.asarray(xs)] = True
    rgba[~keep, 3] = 0
    return Image.fromarray(rgba, "RGBA")


def cutout(sheet: Image.Image, box: tuple[int, int, int, int]) -> Image.Image:
    x, y, w, h = box
    image = clean_alpha(sheet.crop((x, y, x + w, y + h)))
    image = remove_detached_specks(image)
    array = np.asarray(image)
    ys, xs = np.where(array[:, :, 3] > 12)
    if len(xs) == 0:
        raise ValueError(f"Empty Rem cutout: {box}")
    image = image.crop((int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1))
    image.thumbnail((236, 736), Image.Resampling.LANCZOS)
    cell = Image.new("RGBA", (CELL_W, CELL_H), (0, 0, 0, 0))
    left = (CELL_W - image.width) // 2
    top = CELL_H - image.height - 8
    cell.alpha_composite(image, (left, max(0, top)))
    return cell


def atlas(frames: list[Image.Image]) -> Image.Image:
    if len(frames) != 8:
        raise ValueError("Each atlas must contain exactly eight frames")
    result = Image.new("RGBA", (CELL_W * COLS, CELL_H * 2), (0, 0, 0, 0))
    for index, frame in enumerate(frames):
        if frame.size == (256, 768):
            frame = frame.resize((CELL_W, CELL_H), Image.Resampling.LANCZOS)
        if frame.size != (CELL_W, CELL_H):
            raise ValueError(f"Frame {index} has invalid dimensions {frame.size}")
        result.alpha_composite(frame, ((index % COLS) * CELL_W, (index // COLS) * CELL_H))
    return result


def write(image: Image.Image, png_name: str, text_name: str) -> None:
    GENERATED.mkdir(parents=True, exist_ok=True)
    png = GENERATED / png_name
    image.save(png, "PNG", optimize=True)
    (RAW / text_name).write_text(base64.b64encode(png.read_bytes()).decode("ascii"), encoding="ascii")


def main() -> None:
    for path in (BASE, WALK, DETAIL):
        if not path.is_file():
            raise FileNotFoundError(f"Missing generated character art: {path.name}")
    base = Image.open(BASE).convert("RGBA")
    walk = Image.open(WALK).convert("RGBA")
    detail = Image.open(DETAIL).convert("RGBA")
    if base.size != (1024, 1536):
        raise ValueError(f"Unexpected base sheet size: {base.size}")
    if walk.size != (692, 420):
        raise ValueError(f"Unexpected walk sheet size: {walk.size}")
    if detail.size != (1672, 941):
        raise ValueError(f"Unexpected detail sheet size: {detail.size}")

    # Standing, waving, seated, curled-up, desk seat, sleep, book, window.
    main_frames = [
        full_frame(base, 0),
        full_frame(base, 1),
        cutout(detail, (183, 699, 153, 220)),
        cutout(detail, (575, 768, 181, 160)),
        cutout(detail, (200, 700, 140, 225)),
        full_frame(base, 5),
        full_frame(base, 6),
        full_frame(base, 7),
    ]

    # Four walking phases, stretch, yawn, tea sip, side-window smoke.
    walk_boxes = [
        (46, 30, 102, 360),
        (179, 32, 106, 357),
        (290, 33, 98, 342),
        (395, 33, 89, 333),
    ]
    walk_a, walk_b, _, _ = [cutout(walk, box) for box in walk_boxes]
    # The source contains four different facing angles, not a four-step cycle.
    # Reuse two matching side-profile strides so Rem never spins around.
    # Alternate the two matching left-facing stride cutouts. The facing stays
    # stable while the feet change phase; no repeated four-character strip is drawn.
    motion_frames = [walk_a, walk_b, walk_a, walk_b]
    motion_frames.extend([
        full_frame(base, 1),
        full_frame(base, 2),
        cutout(detail, (1052, 431, 131, 253)),
        cutout(detail, (947, 729, 155, 190)),
    ])

    write(atlas(main_frames), "rem_sprite_atlas.png", "rem_sprite_atlas.txt")
    write(atlas(motion_frames), "rem_motion_atlas.png", "rem_motion_atlas.txt")
    print("Built transparent high-resolution Rem atlases.")


if __name__ == "__main__":
    main()
