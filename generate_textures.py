"""Erzeugt alle PNG-Texturen. Braucht nur Python, keine Zusatzpakete."""
import os, random, struct, zlib

BASE = "src/main/resources/assets/sandwelt/textures"
CLEAR = (0, 0, 0, 0)


def enhance(img):
    """Dunkler Rand unten/rechts, Glanzlicht oben/links."""
    h, w = len(img), len(img[0])

    def empty(x, y):
        return not (0 <= x < w and 0 <= y < h) or img[y][x][3] == 0

    out = [list(row) for row in img]
    for y in range(h):
        for x in range(w):
            r, g, b, a = img[y][x]
            if a == 0:
                continue
            f = 0
            if empty(x + 1, y) or empty(x, y + 1):
                f = -35
            elif empty(x - 1, y) or empty(x, y - 1):
                f = 38
            elif (x + y) % 3 == 0:
                f = 10
            out[y][x] = tuple(max(0, min(255, v + f)) for v in (r, g, b)) + (a,)
    return out


def save(path, img):
    if path.startswith("item/"):
        img = enhance(img)
    h, w = len(img), len(img[0])
    raw = b"".join(b"\x00" + bytes(v for px in row for v in px) for row in img)

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    full = os.path.join(BASE, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "wb") as f:
        f.write(png)


def col(c, noise=0):
    d = random.randint(-noise, noise)
    return tuple(max(0, min(255, v + d)) for v in c) + (255,)


def new(w, h):
    return [[CLEAR] * w for _ in range(h)]


def rect(img, x, y, w, h, c, noise=6):
    for j in range(y, y + h):
        for i in range(x, x + w):
            img[j][i] = col(c, noise)


def pattern(rows, colors):
    return [[col(colors[ch]) if ch in colors else CLEAR for ch in row.ljust(16, ".")] for row in rows]


random.seed(7)

# Bloecke
for name, c, line in [("sand_concrete", (201, 176, 128), (178, 153, 108)),
                      ("palace_stone", (170, 134, 94), (125, 96, 66)),
                      ("dark_metal", (52, 54, 60), (90, 94, 104))]:
    img = new(16, 16)
    rect(img, 0, 0, 16, 16, c)
    save(f"block/{name}.png", img)

for name, c in [("thumper_side", (70, 72, 80)), ("thumper_top", (110, 112, 120))]:
    img = new(16, 16)
    rect(img, 0, 0, 16, 16, c)
    rect(img, 3, 3, 10, 2, (210, 130, 40))
    rect(img, 6, 7, 4, 7, (35, 36, 40))
    save(f"block/{name}.png", img)

# Gegenstaende
blade = [".............##.", "............###.", "...........###..", "..........###...",
         ".........###....", "........###.....", ".......###......", "......###.......",
         ".....###........", "..g.###.........", "...g##..........", "...hg...........",
         "..hh.g..........", ".hh.............", "hh..............", "h..............."]
save("item/black_longsword.png", pattern(blade, {"#": (40, 40, 48), "g": (110, 110, 125), "h": (70, 45, 30)}))

dagger = ["................", "................", "..........####..", ".........#####..",
          "........####.#..", ".......####.....", "......####......", ".....####.......",
          ".....###........", "...g###.........", "....gg..........", "...hhg..........",
          "..hhh...........", ".hhh............", ".hh.............", "................"]
save("item/bone_dagger.png", pattern(dagger, {"#": (232, 228, 212), "g": (50, 50, 50), "h": (22, 22, 22)}))

tooth = ["................", ".......##.......", ".......##.......", "......###.......",
         "......####......", ".....#####......", ".....######.....", "....#######.....",
         "....########....", "...#########....", "...##########...", "..ddddddddddd...",
         "..ddddddddddd...", "...ddddddddd....", "................", "................"]
save("item/worm_tooth.png", pattern(tooth, {"#": (235, 230, 214), "d": (170, 130, 90)}))

hook = ["................", "....########....", "..###......##...", ".##.........##..",
        ".#.........gg#..", "..........ggg.#.", ".........ggg..#.", "........hh......",
        ".......hh.......", "......hh........", ".....hh.........", "....hh..........",
        "...hh...........", "..hh............", ".hh.............", "................"]
save("item/worm_hook.png", pattern(hook, {"#": (232, 228, 212), "g": (110, 110, 125), "h": (120, 80, 45)}))

img = new(16, 16)
for y in range(6, 15):
    half = y - 5
    for x in range(max(0, 8 - half), min(16, 8 + half)):
        img[y][x] = col(random.choice([(255, 140, 20), (255, 180, 60), (40, 160, 255)]), 10)
save("item/energy_dust.png", img)

img = new(16, 16)
for y in range(16):
    for x in range(16):
        d = (x - 7.5) ** 2 + (y - 7.5) ** 2
        if d < 49:
            img[y][x] = col((200, 160, 70) if d > 30 else (30, 30, 60))
rect(img, 7, 3, 2, 5, (255, 150, 40))
rect(img, 7, 8, 2, 5, (60, 170, 255))
save("item/star_compass.png", img)

shapes = {
    "helmet": [(3, 4, 10, 4), (3, 8, 2, 5), (11, 8, 2, 5)],
    "chestplate": [(2, 2, 4, 4), (10, 2, 4, 4), (4, 4, 8, 11)],
    "leggings": [(4, 2, 8, 4), (4, 6, 3, 9), (9, 6, 3, 9)],
    "boots": [(2, 8, 4, 6), (10, 8, 4, 6), (1, 12, 1, 2), (14, 12, 1, 2)],
}
for prefix, main, accent in [("black", (30, 30, 36), (95, 98, 115)), ("suit", (68, 70, 76), (190, 193, 198))]:
    for part, rects in shapes.items():
        img = new(16, 16)
        for r in rects:
            rect(img, *r, main)
        x, y, w, _ = rects[0]
        rect(img, x, y, w, 1, accent)
        save(f"item/{prefix}_{part}.png", img)



def shade(c, d):
    return tuple(max(0, min(255, v + d)) for v in c)


def panel(img, k, x, y, w, h, c):
    """Platte mit Kanten, Koordinaten im 64er-Raster, k = Vergroesserung."""
    X, Y, W, H = int(x * k), int(y * k), int(w * k), int(h * k)
    rect(img, X, Y, W, H, c, 5)
    rect(img, X, Y, W, 1, shade(c, 40), 3)
    rect(img, X, Y, 1, H, shade(c, 22), 3)
    rect(img, X, Y + H - 1, W, 1, shade(c, -30), 3)
    rect(img, X + W - 1, Y, 1, H, shade(c, -22), 3)


def dot(img, k, x, y, c, w=0.5, h=0.5):
    rect(img, int(x * k), int(y * k), max(1, int(w * k)), max(1, int(h * k)), c, 3)


def box(img, k, u, v, w, h, d, c):
    """Alle sechs Seiten eines Wuerfels bemalen."""
    for args in [(u + d, v, w, d), (u + d + w, v, w, d), (u, v + d, d, h), (u + d, v + d, w, h),
                 (u + d + w, v + d, d, h), (u + d + w + d, v + d, w, h)]:
        panel(img, k, *args, c)


# Getragene Ruestungen (4-fache Aufloesung)
for prefix, main, accent, glow in [("black", (30, 30, 38), (110, 115, 138), (190, 40, 40)),
                                   ("suit", (68, 70, 78), (192, 196, 202), (20, 20, 24))]:
    k = 4
    l1 = new(64 * k, 32 * k)
    box(l1, k, 0, 0, 8, 8, 8, main)          # Helm
    box(l1, k, 16, 16, 8, 12, 4, main)       # Brust
    box(l1, k, 40, 16, 4, 12, 4, main)       # Arme
    for x in (0, 4, 8, 12):                  # Stiefel
        panel(l1, k, x, 26, 4, 6, main)
        panel(l1, k, x, 30, 4, 2, shade(main, -12))
        dot(l1, k, x + 0.5, 27, accent, 3, 0.5)
    panel(l1, k, 20, 20, 8, 5, shade(main, 14))           # Brustplatte
    for y in (25.3, 26.8):
        panel(l1, k, 21, y, 6, 1.3, shade(main, 8))       # Bauchsegmente
    panel(l1, k, 33, 21, 6, 8, shade(main, 10))           # Rueckenteil
    for x, y in [(20.5, 20.5), (27, 20.5), (20.5, 24), (27, 24), (34, 22), (37.5, 22)]:
        dot(l1, k, x, y, accent)
    for x in (40, 44, 48, 52):
        panel(l1, k, x, 20, 4, 3, shade(main, 16))        # Schulterplatten
        panel(l1, k, x, 27, 4, 2.5, shade(main, 12))      # Unterarm
    panel(l1, k, 8, 8, 8, 2, shade(main, 16))             # Stirn
    if prefix == "suit":
        # Runder geschlossener Helm mit schmalem Sehschlitz und Rillen
        panel(l1, k, 8, 8, 8, 8, shade(main, 8))
        panel(l1, k, 9, 11.3, 6, 0.9, (10, 10, 12))
        dot(l1, k, 9.5, 11.5, (90, 92, 100), 1.5, 0.3)
        for x in (10, 12, 14):
            dot(l1, k, x, 0.5, shade(main, -30), 0.5, 7)      # Rillen oben
        for y in (10, 12, 14):
            dot(l1, k, 1, y, shade(main, -30), 6, 0.4)        # Rillen seitlich
            dot(l1, k, 17, y, shade(main, -30), 6, 0.4)
        for x, y in [(8, 8), (15, 8), (8, 15), (15, 15)]:
            dot(l1, k, x, y, shade(main, -34), 1, 1)          # abgerundete Ecken
        for x in (21.5, 26):
            for y in range(20, 31):
                dot(l1, k, x, y, accent if y % 2 else shade(accent, -45), 0.7, 1)
        dot(l1, k, 23.3, 22, glow, 1.4, 1)
    else:
        # Mattschwarzer geschlossener Kampfhelm mit rundem Filter am Kinn
        panel(l1, k, 8, 8, 8, 8, (22, 22, 26))
        panel(l1, k, 9, 10.3, 6, 1.2, (8, 8, 10))
        panel(l1, k, 10, 13, 4, 3, (48, 50, 58))
        for x in (10.6, 11.7, 12.8):
            dot(l1, k, x, 13.6, (12, 12, 15), 0.5, 1.8)
        panel(l1, k, 22.5, 21, 3, 3, accent)
        dot(l1, k, 23.5, 22, glow, 1, 1)
    l2 = new(64 * k, 32 * k)
    box(l2, k, 0, 16, 4, 12, 4, main)
    for x in (0, 4, 8, 12):
        panel(l2, k, x, 21, 4, 3, shade(main, 14))        # Oberschenkel
        panel(l2, k, x, 24, 4, 2, accent if prefix == "black" else shade(main, 30))  # Knie
        dot(l2, k, x + 1.5, 24.5, glow if prefix == "suit" else main, 1, 0.8)
    for x, w in [(16, 4), (20, 8), (28, 4), (32, 8)]:     # Guertel
        panel(l2, k, x, 27, w, 5, main)
        panel(l2, k, x, 27, w, 1.5, shade(main, -10))
    dot(l2, k, 23, 27.2, accent, 2, 1.2)
    save(f"models/armor/{prefix}_layer_1.png", l1)
    save(f"models/armor/{prefix}_layer_2.png", l2)


def person(main, legs):
    img = new(128, 128)
    box(img, 2, 0, 0, 8, 8, 8, main)
    box(img, 2, 16, 16, 8, 12, 4, main)
    box(img, 2, 40, 16, 4, 12, 4, main)
    box(img, 2, 0, 16, 4, 12, 4, legs)
    return img


# Soldat: blasses Gesicht, glaenzende schwarze Platten
black, steel = (24, 24, 31), (105, 110, 135)
img = person(black, (30, 30, 37))
panel(img, 2, 9, 9.5, 6, 6.5, (222, 214, 207))
for x in (10, 13):
    dot(img, 2, x, 11, (40, 10, 10), 1.5, 0.7)
    dot(img, 2, x + 0.3, 11, (170, 30, 30), 0.6, 0.6)
    dot(img, 2, x - 0.2, 10.3, (90, 80, 80), 2, 0.4)
dot(img, 2, 11.5, 11.5, (190, 178, 172), 1, 2)
dot(img, 2, 10.5, 14.3, (130, 70, 70), 3, 0.5)
panel(img, 2, 8, 8, 8, 1.8, black)
for x in (8, 15):
    panel(img, 2, x, 9.8, 1, 6.2, black)
panel(img, 2, 20, 20, 8, 4.5, (38, 38, 50))
for y in (24.5, 26, 27.5):
    panel(img, 2, 21, y, 6, 1.4, (34, 34, 44))
panel(img, 2, 23, 21, 2, 2, steel)
for y in (20.5, 23.5):
    dot(img, 2, 20.5, y, steel)
    dot(img, 2, 27, y, steel)
for x in (44, 4):
    panel(img, 2, x, 24, 4, 2, (48, 49, 64))
    panel(img, 2, x, 29, 4, 3, (40, 40, 52))
for y in range(9):                       # Glanzstreifen
    dot(img, 2, 20.6 + y * 0.35, 20.3 + y * 0.45, (90, 92, 115), 0.6, 0.5)
box(img, 2, 42, 32, 2, 3, 9, (120, 20, 26))     # Helmkamm
box(img, 2, 20, 32, 6, 4, 5, (36, 36, 48))      # Schulterplatten
box(img, 2, 0, 52, 6, 8, 3, (45, 46, 56))       # Rueckentasche
pale = (232, 228, 222)
box(img, 2, 0, 0, 8, 8, 8, pale)
for x in (9.8, 12.8):
    dot(img, 2, x, 11.2, (30, 14, 14), 1.4, 0.7)
    dot(img, 2, x - 0.2, 10.5, (170, 160, 155), 1.8, 0.4)
dot(img, 2, 11.5, 11.8, (200, 192, 186), 1, 1.8)
dot(img, 2, 10.8, 14.4, (150, 100, 100), 2.4, 0.4)
save("entity/desert_soldier.png", img)

# Variante mit geschlossenem Kampfhelm
matte = (22, 22, 26)
helm = [list(row) for row in img]
box(helm, 2, 0, 0, 8, 8, 8, matte)
for y in range(0, 16, 3):
    for x in range(16, 32, 4):
        dot(helm, 2, x / 1.0 * 0.5 + 0.5, y * 0.5, (34, 34, 40), 0.5, 0.5)
panel(helm, 2, 9, 10.5, 6, 1.2, (7, 7, 9))
panel(helm, 2, 9.5, 12, 5, 4, (30, 30, 36))
box(helm, 2, 0, 32, 4, 3, 2, (54, 56, 66))        # Filtermodul
for x in (2.6, 3.8, 5.0):
    dot(helm, 2, x, 34.5, (12, 12, 15), 0.5, 2)
box(helm, 2, 24, 44, 9, 3, 6, (32, 33, 40))       # Kragenschutz
save("entity/desert_soldier_1.png", helm)

# Nomaden: 3 Krieger, 3 Frauen, 3 Maenner; alle mit blauen Augen
cloak, grey, belt = (196, 164, 110), (60, 62, 70), (100, 70, 42)
tones = [(205, 170, 138), (186, 143, 112), (158, 113, 80)]
hairs = [(30, 24, 22), (92, 58, 32), (48, 32, 22)]
robes = [(176, 132, 88), (150, 108, 78), (128, 116, 92)]


def eyes(img):
    for x in (9.8, 12.8):
        dot(img, 2, x, 11, (20, 110, 255), 1.5, 0.9)
        dot(img, 2, x + 0.4, 11.2, (170, 235, 255), 0.6, 0.5)


for look in range(12):
    tone, n = tones[look % 3], look % 3
    man = 6 <= look < 9
    if look < 3:                                           # Krieger mit Umhang
        img = person(grey, grey)
        box(img, 2, 0, 0, 8, 8, 8, cloak)
        panel(img, 2, 9, 10, 6, 3.2, tone)
        eyes(img)
        for x in (16, 28):
            panel(img, 2, x, 20, 4 if x == 16 else 12, 12, cloak)
        panel(img, 2, 20, 20, 2, 12, cloak)
        panel(img, 2, 26, 20, 2, 12, cloak)
        for y in (21, 23, 25):
            dot(img, 2, 22.5, y, (185, 190, 196), 0.6, 1.5)
            dot(img, 2, 25, y, (185, 190, 196), 0.6, 1.5)
        panel(img, 2, 20, 27.5, 8, 1.6, belt)
        for x in (40, 44, 48, 52):
            panel(img, 2, x, 20, 4, 5, cloak)
        for x in (0, 4, 8, 12):
            panel(img, 2, x, 28.5, 4, 3.5, belt)
        box(img, 2, 0, 32, 9, 19, 1, (184, 150, 98))
        box(img, 2, 24, 44, 9, 3, 9, (150, 112, 72))
        box(img, 2, 32, 0, 8, 8, 8, cloak)
        for y in range(18, 32):
            for x in range(82, 94):
                img[y][x] = CLEAR
    else:                                                  # ohne Ruestung
        hair, robe = hairs[n], robes[n]
        img = person(robe, shade(robe, -35))
        box(img, 2, 0, 0, 8, 8, 8, tone)
        panel(img, 2, 8, 0, 8, 8, hair)                    # Oberkopf
        panel(img, 2, 24, 8, 8, 8, hair)                   # Hinterkopf
        for x in (0, 8, 16):
            panel(img, 2, x, 8, 8, 2 if look >= 6 or x == 8 else 7, hair)
        eyes(img)
        for x in (10, 13):
            dot(img, 2, x - 0.2, 10.3, shade(hair, 10), 2, 0.4)
        dot(img, 2, 11.5, 11.8, shade(tone, -28), 1, 1.6)
        dot(img, 2, 10.8, 14.2, shade(tone, -55), 2.4, 0.5)
        panel(img, 2, 20, 27, 8, 1.6, belt)
        panel(img, 2, 22, 20, 4, 3, tone)                  # Ausschnitt
        for x in (40, 44, 48, 52):
            panel(img, 2, x, 27, 4, 5, tone)               # Unterarme
        for x in (0, 4, 8, 12):
            panel(img, 2, x, 28.5, 4, 3.5, belt)
        box(img, 2, 24, 32, 9, 10, 2, hair)                # lange Haare
        beard = (28, 22, 20) if look != 7 else (90, 56, 30)
        box(img, 2, 46, 32, 6, 5, 2, beard)                # Vollbart
        if man:
            panel(img, 2, 9, 13.2, 6, 2.8, beard)
            dot(img, 2, 10.8, 13.8, shade(tone, -55), 2.4, 0.5)
    save(f"entity/nomad_{look}.png", img)

# Stadtbewohner: Gewand und Turban
for n, (tone, turban, robe) in enumerate([((198, 160, 128), (232, 222, 198), (170, 118, 74)),
                                          ((166, 122, 90), (150, 62, 40), (206, 188, 150))]):
    img = new(128, 128)
    box(img, 2, 0, 0, 8, 10, 8, tone)                      # Kopf
    box(img, 2, 24, 0, 2, 4, 2, shade(tone, -20))          # Nase
    box(img, 2, 16, 20, 8, 12, 6, shade(robe, -20))        # Rumpf
    box(img, 2, 0, 38, 8, 20, 6, robe)                     # Gewand
    box(img, 2, 44, 22, 4, 8, 4, robe)
    box(img, 2, 40, 38, 8, 4, 4, tone)                     # Haende
    box(img, 2, 0, 22, 4, 12, 4, (90, 68, 46))             # Beine
    for x in (10, 13):
        dot(img, 2, x - 0.5, 12, (40, 28, 20), 1.5, 1)
    dot(img, 2, 9, 11, (50, 34, 24), 6, 0.5)
    for x in (40, 48, 56):                                 # Turban
        panel(img, 2, x, 8, 8, 3, turban)
        dot(img, 2, x, 9.3, shade(turban, -35), 8, 0.4)
    panel(img, 2, 32, 8, 8, 3, turban)
    panel(img, 2, 40, 0, 8, 8, turban)
    panel(img, 2, 6, 52, 8, 2, (100, 70, 42))              # Guertel
    for y in range(44, 63, 3):
        dot(img, 2, 9, y, shade(robe, 30), 1, 1.5)
    save(f"entity/townsfolk_{n}.png", img)

# Kampfgleiter (128x128)
img = new(128, 128)
rect(img, 0, 0, 128, 128, (62, 66, 74), 5)
for y in range(0, 128, 8):
    rect(img, 0, y, 128, 1, (42, 44, 52), 2)
for x in range(0, 128, 11):
    rect(img, x, 0, 1, 128, (48, 51, 60), 2)
for x in range(3, 128, 11):
    for y in range(3, 128, 8):
        img[y][x] = col((140, 146, 160), 4)
rect(img, 64, 0, 44, 19, (38, 110, 165), 8)           # Glaskanzel
for x in (64, 76, 86, 98, 107):
    rect(img, x, 0, 1, 19, (30, 32, 40), 2)
for i in range(11):
    img[13 + i % 5][78 + i % 8] = col((170, 220, 245), 6)
rect(img, 0, 20, 64, 2, (190, 120, 45), 5)            # Warnstreifen
rect(img, 0, 92, 74, 6, (120, 126, 140), 5)           # Rotorblaetter
rect(img, 0, 97, 74, 1, (200, 130, 50), 4)
save("entity/ornithopter.png", img)

# Sandwurm (128x128)
img = new(128, 128)
rect(img, 0, 0, 128, 112, (158, 120, 78), 12)
for y in range(3, 112, 6):
    rect(img, 0, y, 128, 1, (112, 82, 54))
for y in range(16, 56):
    for x in range(16, 56):
        d = ((x - 35.5) ** 2 + (y - 35.5) ** 2) ** 0.5
        if d < 17:
            img[y][x] = col((45, 12, 10) if d < 11 else (120, 45, 35), 6)
rect(img, 0, 112, 32, 16, (232, 226, 205))
save("entity/sandworm.png", img)

# Grosser roter Mond mit Leuchten und Kratern, kleiner weisser Mond
craters = [(24, 24, 5), (39, 29, 3), (30, 40, 4), (41, 41, 2), (21, 36, 2), (35, 20, 2)]
img = new(64, 64)
for y in range(64):
    for x in range(64):
        d = ((x - 31.5) ** 2 + (y - 31.5) ** 2) ** 0.5
        if d < 19:
            c = (214, 62, 38)
            for cx, cy, cr in craters:
                if (x - cx) ** 2 + (y - cy) ** 2 < cr * cr:
                    c = (162, 40, 28)
            img[y][x] = col(c, 10)
        elif d < 31:
            img[y][x] = (255, 70, 40, int(170 * ((31 - d) / 12) ** 1.5))
save("environment/moon_red.png", img)
img = new(32, 32)
for y in range(32):
    for x in range(32):
        d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5
        if d < 10:
            img[y][x] = col((235, 238, 248) if (x * 7 + y * 3) % 11 else (190, 195, 212), 6)
        elif d < 15:
            img[y][x] = (220, 228, 255, int(90 * (15 - d) / 5))
save("environment/moon2.png", img)
img = new(32, 32)
for y in range(32):
    for x in range(32):
        d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5
        if d < 9:
            img[y][x] = (255, 252, 225, 255)
        elif d < 16:
            img[y][x] = (255, 215, 110, int(200 * (16 - d) / 7))
save("environment/sun.png", img)
for part in ["top", "bottom"]:
    img = new(16, 16)
    rect(img, 0, 0, 16, 16, (105, 108, 115), 4)
    rect(img, 0, 0, 1, 16, (70, 72, 80))
    rect(img, 15, 0, 1, 16, (70, 72, 80))
    if part == "top":
        rect(img, 5, 3, 6, 2, (45, 48, 58))
    else:
        rect(img, 12, 1, 2, 3, (190, 193, 198))
    save(f"block/gray_door_{part}.png", img)
img = new(16, 16)
rect(img, 4, 1, 8, 14, (105, 108, 115), 4)
rect(img, 6, 3, 4, 2, (45, 48, 58))
rect(img, 10, 8, 1, 2, (200, 200, 205))
save("item/gray_door.png", img)
# Kriegsherr (128x128)
img = new(128, 128)
rect(img, 0, 0, 128, 128, (26, 20, 32), 4)
rect(img, 0, 0, 40, 20, (216, 206, 200), 4)            # Glatze
for x, y in [(12, 13), (17, 13)]:
    rect(img, x, y, 3, 1, (40, 14, 14), 2)
    img[y][x + 1] = col((230, 40, 30), 3)
    rect(img, x, y - 1, 3, 1, (150, 135, 132), 3)
rect(img, 13, 17, 6, 1, (120, 70, 72), 3)
rect(img, 15, 14, 2, 2, (190, 178, 174), 3)
for y in range(24, 128, 7):                             # Mantelfalten
    rect(img, 0, y, 128, 1, (38, 30, 46), 3)
for x in range(3, 128, 9):
    rect(img, x, 40, 1, 88, (14, 10, 20), 2)
rect(img, 0, 20, 64, 3, (150, 40, 40), 5)               # roter Kragen
rect(img, 24, 35, 2, 22, (176, 140, 70), 6)             # goldene Knopfleiste
for y in range(37, 56, 5):
    rect(img, 29, y, 2, 2, (215, 180, 90), 5)
rect(img, 0, 119, 128, 2, (150, 40, 40), 5)
rect(img, 86, 27, 42, 69, (240, 240, 244), 3)         # weisser Ballon
rect(img, 96, 30, 3, 8, (255, 255, 255), 0)
rect(img, 86, 96, 8, 30, (210, 210, 214), 3)          # Schnur
save("entity/warlord.png", img)
img = new(16, 16)
rect(img, 0, 0, 16, 16, (196, 96, 36), 8)
rect(img, 0, 0, 16, 2, (90, 40, 20))
for y in range(3, 13):
    half = 5 - abs(y - 7)
    if half > 0:
        rect(img, 8 - half, y, half * 2, 1, (236, 214, 160))
rect(img, 7, 6, 2, 3, (40, 140, 255), 0)
save("block/tribe_banner.png", img)
save("item/tribe_book.png", pattern(["................", "...##########...", "..#oooooooooo#..", "..#oooooooooo#..",
     "..#oooogggooo#..", "..#ooogbbbgoo#..", "..#oooogggooo#..", "..#oooooooooo#..", "..#oooooooooo#..",
     "..#oooooooooo#..", "..#wwwwwwwwww#..", "...##########..."],
     {"#": (70, 40, 20), "o": (190, 100, 40), "g": (230, 200, 120), "b": (40, 140, 255), "w": (235, 228, 205)}))
save("item/sieve.png", pattern(["................", "..############..", "..#x.x.x.x.x.#..", "..#.x.x.x.x.x#..",
     "..#x.x.x.x.x.#..", "..#.x.x.x.x.x#..", "..#x.x.x.x.x.#..", "..#.x.x.x.x.x#..", "..#x.x.x.x.x.#..",
     "..############.."], {"#": (130, 88, 48), "x": (200, 196, 180)}))
img = new(16, 16)
for y in range(7, 15):
    for x in range(max(0, 8 - (y - 6)), min(16, 8 + (y - 6))):
        img[y][x] = col(random.choice([(150, 122, 86), (118, 98, 76), (170, 140, 100), (90, 110, 130)]), 8)
save("item/impure_dust.png", img)
img = new(16, 16)
rect(img, 0, 0, 16, 16, (24, 20, 18), 6)
for x, y in [(3, 4), (4, 3), (11, 9), (12, 8), (6, 12)]:
    img[y][x] = col((110, 100, 120), 8)
save("block/oil_deposit.png", img)
img = new(16, 16)
rect(img, 0, 0, 16, 16, (60, 66, 76), 6)
rect(img, 0, 3, 16, 2, (184, 115, 70))
rect(img, 3, 7, 10, 6, (20, 22, 28))
rect(img, 5, 9, 6, 3, (255, 150, 40), 30)
save("block/refinery_side.png", img)
save("item/crude_oil.png", pattern(["................", ".......##.......", ".......##.......", "......####......",
     ".....######.....", "....########....", "....##o#####....", "....#o######....", "....########....",
     ".....######.....", "......####......"], {"#": (28, 22, 20), "o": (130, 120, 140)}))
save("item/fuel.png", pattern(["................", ".....#####......", ".....#...#......", "...##########...",
     "...#rrrrrrrr#...", "...#rrryyrrr#...", "...#rryyyyrr#...", "...#rrryyrrr#...", "...#rrrrrrrr#...",
     "...#rrrrrrrr#...", "...##########..."], {"#": (60, 30, 24), "r": (190, 60, 40), "y": (255, 190, 60)}))
save("item/raw_worm_meat.png", pattern(["................", "................", ".....#####......", "...##ppppp##....",
     "..#ppwpppppp#...", "..#pppppwppp#...", "..#ppwpppppp#...", "...#pppppp##....", "....##pp##......",
     "......##........"], {"#": (120, 50, 50), "p": (214, 120, 116), "w": (240, 200, 190)}))
save("item/baby_worm.png", pattern(["................", "................", "................", "..####..........",
     ".#dd##o.........", ".#dd#o#o........", ".####o#o#.......", "..##.#o#o#......", "......#o#o#.....",
     ".......#o#o#....", "........#o##....", ".........##....."], {"#": (170, 125, 80), "o": (120, 86, 54), "d": (80, 24, 20)}))
save("item/water_of_life.png", pattern(["................", "......####......", "......#ww#......", "......#..#......",
     ".....#....#.....", "....#bbbbbb#....", "...#bbwbbbbb#...", "...#bwbbbbbb#...", "...#bbbbbbbb#...",
     "...#bbbbbbbb#...", "....#bbbbbb#....", ".....######....."], {"#": (190, 205, 215), "w": (225, 250, 255), "b": (90, 200, 255)}))
print("Texturen erzeugt")
