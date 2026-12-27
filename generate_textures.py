"""Erzeugt alle PNG-Texturen. Braucht nur Python, keine Zusatzpakete."""
import os, random, struct, zlib

BASE = "src/main/resources/assets/sandwelt/textures"
CLEAR = (0, 0, 0, 0)


def save(path, img):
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
    if name != "palace_stone":
        rect(img, 0, 15, 16, 1, line)
        rect(img, 15, 0, 1, 16, line)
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

    # Getragene Ruestung (64x32)
    l1 = new(64, 32)
    rect(l1, 0, 0, 32, 16, main)        # Kopf
    rect(l1, 16, 16, 40, 16, main)      # Koerper und Arme
    rect(l1, 0, 26, 16, 6, main)        # Stiefel
    rect(l1, 0, 16, 16, 4, main)
    if prefix == "suit":
        rect(l1, 9, 11, 6, 2, (60, 170, 255))   # Sichtfenster
        rect(l1, 10, 14, 4, 2, accent)          # Atemmaske
        rect(l1, 22, 20, 1, 10, accent)         # Schlaeuche
        rect(l1, 25, 20, 1, 10, accent)
    else:
        rect(l1, 9, 12, 6, 1, (170, 40, 40))
        rect(l1, 20, 22, 8, 1, accent)
    l2 = new(64, 32)
    rect(l2, 0, 16, 16, 16, main)       # Beine
    rect(l2, 16, 26, 24, 6, main)       # Huefte
    rect(l2, 4, 24, 4, 1, accent)
    save(f"models/armor/{prefix}_layer_1.png", l1)
    save(f"models/armor/{prefix}_layer_2.png", l2)


def skin(main, legs):
    img = new(64, 64)
    rect(img, 0, 0, 32, 16, main)
    rect(img, 16, 16, 40, 16, main)
    rect(img, 0, 16, 16, 16, legs)
    return img


# Soldat: blasses Gesicht, schwarze Plattenruestung
img = skin((24, 24, 30), (30, 30, 36))
rect(img, 9, 10, 6, 6, (222, 214, 206), 3)
rect(img, 10, 11, 1, 1, (60, 20, 20), 0)
rect(img, 13, 11, 1, 1, (60, 20, 20), 0)
for y in (21, 25, 28):
    rect(img, 20, y, 8, 1, (100, 104, 125))
rect(img, 44, 20, 4, 2, (100, 104, 125))
save("entity/desert_soldier.png", img)

# Nomade: Anzug, sandfarbener Umhang, Kapuze, Schal, blaue Augen
cloak = (196, 164, 110)
img = skin((62, 64, 70), (62, 64, 70))
rect(img, 0, 0, 32, 16, cloak)
rect(img, 9, 10, 6, 3, (170, 125, 95), 3)
rect(img, 10, 11, 1, 1, (40, 170, 255), 0)
rect(img, 13, 11, 1, 1, (40, 170, 255), 0)
rect(img, 8, 13, 8, 3, (150, 120, 80))
rect(img, 16, 20, 4, 12, cloak)
rect(img, 28, 20, 12, 12, cloak)        # Seite und Ruecken
rect(img, 20, 20, 2, 12, cloak)
rect(img, 26, 20, 2, 12, cloak)
rect(img, 40, 20, 16, 6, cloak)         # Schultern
rect(img, 0, 20, 16, 4, cloak)
# Kapuze (zweite Kopfschicht), vorne offen
rect(img, 40, 0, 16, 8, cloak)
rect(img, 32, 8, 32, 8, cloak)
for y in range(9, 16):
    for x in range(41, 47):
        img[y][x] = CLEAR
save("entity/desert_nomad.png", img)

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

# Zweiter Mond
img = new(32, 32)
for y in range(32):
    for x in range(32):
        if (x - 15.5) ** 2 + (y - 15.5) ** 2 < 144:
            img[y][x] = col((225, 185, 150), 14)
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
print("Texturen erzeugt")
