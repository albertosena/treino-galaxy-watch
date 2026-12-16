#!/usr/bin/env python3
"""v141: recorta as 4 folhas de contato (5x2) para phone/assets/img/.
Mapeamento visual conferido tile a tile (pessoa treinando):
 folha1: 01 02 03 04 05 / 06 07 08 09 11
 folha2: 12 13 14 15 16 / 18 19 20 22 23   (sem tile p/ 17 e 21)
 folha3: 24 25 26 27 28 / 30 31 32 33 34
 folha4: 35 36 37 38 40 / 43 44 45 halteres esteira
17 = tile do 15 espelhado; 21 = tile do 20 espelhado (precedente v136:
15/17 e 19/20 já eram duplicados). Saída 480x600 WebP q72.
"""
from PIL import Image, ImageFilter
import os

BASE = os.path.expanduser("~/workspace")
OUT = os.path.join(BASE, "galaxy-watch-treino/phone/assets/img")
SHEETS = [
    "imagine_media/media-generation-create-a-clean-contact-sheet-g-0-24ad9947-b9d2-433a-92fc-53368681d464.webp",
    "imagine_media/media-generation-create-a-clean-contact-sheet-g-0-e065345b-0ab6-4ae6-a087-552d3035c098.webp",
    "imagine_media/media-generation-create-a-clean-contact-sheet-g-0-152d8b13-3a92-4a24-8a4f-935a597f2129.webp",
    "imagine_media/media-generation-create-a-clean-contact-sheet-g-0-88e00086-eec0-45cb-8046-870a6142dbf6.webp",
]
# (nome_saida, folha, tile 0-9, fracao_y_do_recorte, espelhar)
# fracao_y: 0=topo do tile, 1=base (posicao da janela 4:5 dentro do tile)
JOBS = [
    ("maquina-01",0,0,.18,0),("maquina-02",0,1,.04,0),("maquina-03",0,2,.16,0),
    ("maquina-04",0,3,.08,0),("maquina-05",0,4,.12,0),("maquina-06",0,5,.06,0),
    ("maquina-07",0,6,.14,0),("maquina-08",0,7,.16,0),("maquina-09",0,8,.16,0),
    ("maquina-11",0,9,.30,0),
    ("maquina-12",1,0,.18,0),("maquina-13",1,1,.30,0),("maquina-14",1,2,.12,0),
    ("maquina-15",1,3,.12,0),("maquina-16",1,4,.06,0),("maquina-18",1,5,.14,0),
    ("maquina-19",1,6,.38,0),("maquina-20",1,7,.34,0),("maquina-22",1,8,.55,0),
    ("maquina-23",1,9,.04,0),
    ("maquina-24",2,0,.10,0),("maquina-25",2,1,.06,0),("maquina-26",2,2,.06,0),
    ("maquina-27",2,3,.14,0),("maquina-28",2,4,.10,0),("maquina-30",2,5,.12,0),
    ("maquina-31",2,6,.12,0),("maquina-32",2,7,.14,0),("maquina-33",2,8,.16,0),
    ("maquina-34",2,9,.18,0),
    ("maquina-35",3,0,.12,0),("maquina-36",3,1,.14,0),("maquina-37",3,2,.14,0),
    ("maquina-38",3,3,.12,0),("maquina-40",3,4,.08,0),("maquina-43",3,5,.20,0),
    ("maquina-44",3,6,.14,0),("maquina-45",3,7,.14,0),("halteres",3,8,.10,0),
    ("esteira",3,9,.10,0),
    # sem tile proprio nas folhas: espelho do equivalente mais proximo
    ("maquina-17",1,3,.20,1),("maquina-21",1,7,.44,1),
]

sheets = [Image.open(os.path.join(BASE, s)).convert("RGB") for s in SHEETS]
for i, im in enumerate(sheets):
    print("folha", i + 1, im.size)

total = 0
for name, sheet_i, tile, yfrac, flip in JOBS:
    im = sheets[sheet_i]
    tw, th = im.size[0] // 5, im.size[1] // 2
    col, row = tile % 5, tile // 5
    x0, y0 = col * tw, row * th
    inset = 3  # evita a linha da grade
    crop_w = tw - 2 * inset
    crop_h = int(crop_w * 1.25)  # 4:5
    max_y = th - crop_h
    cy = y0 + int(max_y * yfrac)
    tile_img = im.crop((x0 + inset, cy, x0 + inset + crop_w, cy + crop_h))
    if flip:
        tile_img = tile_img.transpose(Image.FLIP_LEFT_RIGHT)
    tile_img = tile_img.resize((480, 600), Image.LANCZOS)
    tile_img = tile_img.filter(ImageFilter.UnsharpMask(radius=2, percent=60, threshold=2))
    path = os.path.join(OUT, name + ".webp")
    tile_img.save(path, "WEBP", quality=72, method=6)
    size = os.path.getsize(path)
    total += size
    print(name, "folha", sheet_i + 1, "tile", tile, "flip" if flip else "", size)
print("jobs", len(JOBS), "total bytes", total)
