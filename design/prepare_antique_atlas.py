"""Export the Android assets from a TNote_Antique_Atlas_Starter_Kit (requires Pillow)."""

import argparse
from pathlib import Path

from PIL import Image, ImageChops, ImageOps


def engraving(image, edge=5):
    # Keep only sepia ink, not the cream background baked into the concept crops.
    density = ImageOps.grayscale(image).point(lambda value: max(0, min(255, (210 - value) * 2)))
    width, height = image.size
    feather = Image.new("L", image.size)
    feather.putdata([
        min(255, round(255 * min(x, y, width - x - 1, height - y - 1) / edge))
        for y in range(height) for x in range(width)
    ])
    ink = Image.new("RGBA", image.size, (91, 54, 25))
    ink.putalpha(ImageChops.multiply(density, feather))
    return ink


def wax_seal(image):
    image = image.crop((5, 35, 129, 158))
    width, height = image.size
    pixels = []
    for y in range(height):
        for x in range(width):
            r, g, b = image.getpixel((x, y))
            # The wax is much darker/redder than the paper. Keep its silhouette.
            opacity = min(255, max(0, (173 - g) * 16), max(0, (r - g - 15) * 16))
            distance = ((x - 61) ** 2 + (y - 60) ** 2) ** 0.5
            # The next seal intrudes into the bottom-right of the source crop.
            if distance > 63:
                opacity = 0
            # Suppress the embossed compass in the center so the Compose plus is legible.
            blend = min(1, max(0, (37 - distance) / 7))
            grain = min(8, max(-8, (g - 58) // 3))
            rgb = tuple(round(v * (1 - blend) + (base + grain) * blend)
                        for v, base in zip((r, g, b), (124, 48, 34)))
            pixels.append((*rgb, opacity))
    result = Image.new("RGBA", image.size)
    result.putdata(pixels)
    return result


def widget_paper(chart, compass):
    # Keep the agenda area quiet, with more map detail towards both edges.
    width, height = 432, 432
    chart = ImageOps.fit(chart, (width, height), Image.Resampling.BICUBIC)
    paper = Image.new("RGB", chart.size, (255, 237, 205))
    mask = Image.new("L", chart.size)
    mask.putdata([
        round(255 * (0.17 + 0.39 * abs(2 * x / (width - 1) - 1) ** 2))
        for _ in range(height) for x in range(width)
    ])
    paper.paste(chart, mask=mask)
    compass = compass.resize((75, 75), Image.Resampling.LANCZOS)
    paper.paste(compass, (width - 91, 13), compass.getchannel("A").point(lambda value: round(value * 0.30)))
    return paper


def export(source, output):
    output.mkdir(parents=True, exist_ok=True)

    def open_image(name):
        with Image.open(source / name) as image:
            return image.convert("RGB")

    def save(name, image):
        image.save(output / f"antique_atlas_{name}.webp", quality=87, method=6)

    chart = open_image("textures/cartographic_texture.jpg").crop((3, 3, 241, 371))
    save("map", chart)
    save("paper", open_image("textures/parchment_texture.jpg").crop((10, 10, 233, 364)).rotate(90, expand=True))
    for name in ("mountains", "lighthouse", "ship"):
        save(name, engraving(open_image(f"engravings/{name}.jpg")))
    save("seagull", engraving(open_image("engravings/seagull.jpg").crop((0, 10, 136, 95))))
    sheet = open_image("Antique_Atlas_Contact_Sheet.webp")
    compass = engraving(sheet.crop((1119, 56, 1326, 258)))
    save("compass", compass)
    save("seal", wax_seal(open_image("ui/wax_seals.jpg")))
    save("widget_paper", widget_paper(chart, compass))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("starter_kit", type=Path)
    args = parser.parse_args()
    export(args.starter_kit, Path(__file__).resolve().parents[1] / "app/src/main/res/drawable-nodpi")
