"""Erzeugt alle JSON-Dateien: Modelle, Rezepte, Sprache, Dimension."""
import json, os

M = "sandwelt"
A = f"src/main/resources/assets/{M}"
D = f"src/main/resources/data/{M}"


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


# ---------- Bloecke ----------
for b in ["sand_concrete", "palace_stone", "dark_metal", "thumper"]:
    if b == "thumper":
        model = {"parent": "minecraft:block/cube_top",
                 "textures": {"side": f"{M}:block/thumper_side", "top": f"{M}:block/thumper_top"}}
    else:
        model = {"parent": "minecraft:block/cube_all", "textures": {"all": f"{M}:block/{b}"}}
    write(f"{A}/models/block/{b}.json", model)
    write(f"{A}/blockstates/{b}.json", {"variants": {"": {"model": f"{M}:block/{b}"}}})
    write(f"{A}/models/item/{b}.json", {"parent": f"{M}:block/{b}"})
    write(f"{D}/loot_tables/blocks/{b}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{M}:{b}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})

# ---------- Graue Tuer ----------
variants = {}
for facing, turn in [("east", 0), ("south", 90), ("west", 180), ("north", 270)]:
    for half, part in [("lower", "bottom"), ("upper", "top")]:
        for hinge in ["left", "right"]:
            for opened in [False, True]:
                name = f"door_{part}_{hinge}" + ("_open" if opened else "")
                extra = (90 if hinge == "left" else 270) if opened else 0
                entry = {"model": f"{M}:block/gray_{name}"}
                if (turn + extra) % 360:
                    entry["y"] = (turn + extra) % 360
                variants[f"facing={facing},half={half},hinge={hinge},open={str(opened).lower()}"] = entry
                write(f"{A}/models/block/gray_{name}.json", {
                    "parent": f"minecraft:block/{name}",
                    "textures": {"top": f"{M}:block/gray_door_top", "bottom": f"{M}:block/gray_door_bottom"}})
write(f"{A}/blockstates/gray_door.json", {"variants": variants})
write(f"{A}/models/item/gray_door.json", {"parent": "minecraft:item/generated",
                                          "textures": {"layer0": f"{M}:item/gray_door"}})
write("src/main/resources/data/minecraft/tags/blocks/wooden_doors.json", {"values": [f"{M}:gray_door"]})
write(f"{D}/loot_tables/blocks/gray_door.json", {"type": "minecraft:block", "pools": [{
    "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{M}:gray_door"}],
    "conditions": [{"condition": "minecraft:block_state_property", "block": f"{M}:gray_door",
                    "properties": {"half": "lower"}}]}]})

# ---------- Gegenstaende ----------
weapons = ["black_longsword", "bone_dagger", "worm_hook"]
armor = [f"{p}_{t}" for p in ("black", "suit") for t in ("helmet", "chestplate", "leggings", "boots")]
for i in weapons + armor + ["worm_tooth", "energy_dust", "star_compass", "tribe_book", "sieve", "impure_dust", "crude_oil", "fuel",
                              "raw_worm_meat", "baby_worm", "water_of_life"]:
    write(f"{A}/models/item/{i}.json", {
        "parent": "minecraft:item/handheld" if i in weapons else "minecraft:item/generated",
        "textures": {"layer0": f"{M}:item/{i}"}})
for m in ["desert_soldier", "desert_nomad", "sandworm", "ornithopter", "warlord", "baby_worm"]:
    write(f"{A}/models/item/{m}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})


# ---------- Rezepte ----------
def recipe(result, pattern, key, count=1):
    write(f"{D}/recipes/{result}.json", {
        "type": "minecraft:crafting_shaped", "pattern": pattern,
        "key": {k: {"item": v} for k, v in key.items()},
        "result": {"item": f"{M}:{result}", "count": count}})


suit = {"L": "minecraft:leather", "N": "minecraft:netherite_ingot"}
recipe("suit_helmet", ["LNL", "L L"], suit)
recipe("suit_chestplate", ["L L", "LNL", "LLL"], suit)
recipe("suit_leggings", ["LNL", "L L", "L L"], suit)
recipe("suit_boots", ["L L", "LNL"], suit)
black = {"I": "minecraft:iron_ingot", "N": "minecraft:netherite_ingot"}
recipe("black_helmet", ["INI", "I I"], black)
recipe("black_chestplate", ["I I", "INI", "III"], black)
recipe("black_leggings", ["INI", "I I", "I I"], black)
recipe("black_boots", ["I I", "INI"], black)
recipe("worm_hook", ["TIT", " S ", " S "],
       {"T": f"{M}:worm_tooth", "I": "minecraft:iron_ingot", "S": "minecraft:stick"})
recipe("bone_dagger", ["T", "T", "S"], {"T": f"{M}:worm_tooth", "S": "minecraft:stick"})
recipe("thumper", [" I ", "IRI", "III"], {"I": "minecraft:iron_ingot", "R": "minecraft:redstone"})
recipe("star_compass", [" S ", "SCS", " S "], {"S": "minecraft:sand", "C": "minecraft:compass"})
recipe("sand_concrete", ["SS", "SS"], {"S": "minecraft:sandstone"}, 4)
recipe("palace_stone", ["SS", "SS"], {"S": f"{M}:sand_concrete"}, 4)
recipe("dark_metal", ["II", "II"], {"I": "minecraft:iron_nugget"}, 4)

recipe("black_longsword", ["N", "I", "S"],
       {"N": "minecraft:netherite_ingot", "I": "minecraft:iron_ingot", "S": "minecraft:stick"})
recipe("gray_door", ["NN", "NN", "NN"], {"N": "minecraft:iron_nugget"}, 3)

recipe("tribe_banner", ["WDW", "WWW", " S "],
       {"W": "minecraft:orange_wool", "D": f"{M}:energy_dust", "S": "minecraft:stick"})
recipe("tribe_book", ["D", "B"], {"D": f"{M}:energy_dust", "B": "minecraft:book"})
recipe("sieve", ["S S", "SGS", "SSS"], {"S": "minecraft:stick", "G": "minecraft:string"})


def element(a, b, tex):
    faces = {f: {"texture": tex} for f in ["north", "south", "east", "west", "up", "down"]}
    return {"from": a, "to": b, "faces": faces}


write(f"{A}/models/block/tribe_banner.json", {
    "parent": "minecraft:block/block",
    "textures": {"pole": f"{M}:block/dark_metal", "cloth": f"{M}:block/tribe_banner", "particle": f"{M}:block/dark_metal"},
    "elements": [element([7, 0, 7], [9, 32, 9], "#pole"), element([0, 29, 7], [16, 30, 9], "#pole"),
                 element([1, 9, 6.5], [15, 29, 7], "#cloth")]})
write(f"{A}/blockstates/tribe_banner.json", {"variants": {"": {"model": f"{M}:block/tribe_banner"}}})
write(f"{A}/models/item/tribe_banner.json", {"parent": f"{M}:block/tribe_banner"})
write(f"{D}/loot_tables/blocks/tribe_banner.json", {"type": "minecraft:block", "pools": [{
    "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{M}:tribe_banner"}]}]})

for b, textures in [("oil_deposit", None), ("refinery", True)]:
    model = ({"parent": "minecraft:block/cube_bottom_top", "textures": {
        "side": f"{M}:block/refinery_side", "top": f"{M}:block/thumper_top", "bottom": f"{M}:block/dark_metal"}}
        if textures else {"parent": "minecraft:block/cube_all", "textures": {"all": f"{M}:block/oil_deposit"}})
    write(f"{A}/models/block/{b}.json", model)
    write(f"{A}/blockstates/{b}.json", {"variants": {"": {"model": f"{M}:block/{b}"}}})
    write(f"{A}/models/item/{b}.json", {"parent": f"{M}:block/{b}"})
write(f"{D}/loot_tables/blocks/oil_deposit.json", {"type": "minecraft:block", "pools": [{
    "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{M}:crude_oil"}]}]})

# ---------- Stufen ----------
for base in ["sand_concrete", "palace_stone"]:
    name = f"{base}_stairs"
    textures = {"bottom": f"{M}:block/{base}", "top": f"{M}:block/{base}", "side": f"{M}:block/{base}"}
    for suffix, parent in [("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")]:
        write(f"{A}/models/block/{name}{suffix}.json", {"parent": f"minecraft:block/{parent}", "textures": textures})
    states = {}
    for facing, rot in [("east", 0), ("south", 90), ("west", 180), ("north", 270)]:
        for half in ["bottom", "top"]:
            for shape in ["straight", "inner_left", "inner_right", "outer_left", "outer_right"]:
                suffix = "" if shape == "straight" else "_" + shape.split("_")[0]
                turn = rot
                if half == "bottom" and shape.endswith("left"):
                    turn -= 90
                if half == "top" and shape.endswith("right"):
                    turn += 90
                turn %= 360
                entry = {"model": f"{M}:block/{name}{suffix}"}
                if half == "top":
                    entry["x"] = 180
                if turn:
                    entry["y"] = turn
                if turn or half == "top":
                    entry["uvlock"] = True
                states[f"facing={facing},half={half},shape={shape}"] = entry
    write(f"{A}/blockstates/{name}.json", {"variants": states})
    write(f"{A}/models/item/{name}.json", {"parent": f"{M}:block/{name}"})
    write(f"{D}/loot_tables/blocks/{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{M}:{name}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    recipe(name, ["S  ", "SS ", "SSS"], {"S": f"{M}:{base}"}, 4)

# ---------- Sprache ----------
de = {
    "itemGroup.sandwelt": "Sandwelt",
    "block.sandwelt.sand_concrete": "Sandbeton", "block.sandwelt.palace_stone": "Palaststein",
    "block.sandwelt.dark_metal": "Dunkles Metall", "block.sandwelt.thumper": "Sand-Klopfer",
    "item.sandwelt.black_longsword": "Schwarzes Langschwert", "item.sandwelt.bone_dagger": "Knochendolch",
    "item.sandwelt.worm_tooth": "Sandwurm-Zahn", "item.sandwelt.energy_dust": "Kristallstaub",
    "item.sandwelt.star_compass": "Sternenkompass",
    "item.sandwelt.black_helmet": "Schwarzer Plattenhelm", "item.sandwelt.black_chestplate": "Schwarzer Brustpanzer",
    "item.sandwelt.black_leggings": "Schwarze Beinplatten", "item.sandwelt.black_boots": "Schwarze Plattenstiefel",
    "item.sandwelt.suit_helmet": "Atemmaske", "item.sandwelt.suit_chestplate": "Überlebensanzug (Oberteil)",
    "item.sandwelt.suit_leggings": "Überlebensanzug (Hose)", "item.sandwelt.suit_boots": "Wüstenstiefel",
    "item.sandwelt.desert_soldier_spawn_egg": "Wüsten-Soldat Spawn-Ei",
    "item.sandwelt.desert_nomad_spawn_egg": "Wüsten-Nomade Spawn-Ei",
    "item.sandwelt.sandworm_spawn_egg": "Sandwurm Spawn-Ei",
    "entity.sandwelt.desert_soldier": "Wüsten-Soldat", "entity.sandwelt.desert_nomad": "Wüsten-Nomade",
    "entity.sandwelt.sandworm": "Riesen-Sandwurm",
    "item.sandwelt.worm_hook": "Wurmhaken",
    "block.sandwelt.tribe_banner": "Stammes-Banner", "item.sandwelt.tribe_book": "Stammes-Buch",
    "item.sandwelt.sieve": "Sieb", "item.sandwelt.impure_dust": "Unreiner Kristallstaub",
    "entity.sandwelt.rocket": "Kampfrakete",
    "block.sandwelt.oil_deposit": "Ölvorkommen", "block.sandwelt.refinery": "Raffinerie-Maschine",
    "item.sandwelt.crude_oil": "Rohöl", "item.sandwelt.fuel": "Treibstoff",
    "item.sandwelt.raw_worm_meat": "Rohes Wurmfleisch", "item.sandwelt.baby_worm": "Baby-Sandwurm",
    "item.sandwelt.baby_worm_spawn_egg": "Baby-Sandwurm Spawn-Ei", "item.sandwelt.water_of_life": "Wasser des Lebens",
    "entity.sandwelt.baby_worm": "Baby-Sandwurm",
    "block.sandwelt.sand_concrete_stairs": "Sandbetonstufen",
    "block.sandwelt.palace_stone_stairs": "Palaststeinstufen",
    "entity.sandwelt.warlord": "Der Schwebende Kriegsherr",
    "item.sandwelt.warlord_spawn_egg": "Kriegsherr Spawn-Ei",
    "entity.sandwelt.ornithopter": "Kampfgleiter",
    "item.sandwelt.ornithopter_spawn_egg": "Fluggerät Spawn-Ei",
    "block.sandwelt.gray_door": "Graue Tür",
    "message.sandwelt.worm_tamed": "Der Sandwurm gehorcht dir jetzt!",
    "message.sandwelt.worm_resists": "Der Sandwurm wehrt sich...",
    "message.sandwelt.need_sand": "Der Sand-Klopfer muss auf Sand stehen.",
}
write(f"{A}/lang/de_de.json", de)
write(f"{A}/lang/en_us.json", de)

# ---------- Dimension ----------
write(f"{D}/dimension_type/desert_planet.json", {
    "ultrawarm": False, "natural": True, "piglin_safe": False, "respawn_anchor_works": False,
    "bed_works": True, "has_raids": False, "has_skylight": True, "has_ceiling": False,
    "coordinate_scale": 1.0, "ambient_light": 0.0, "logical_height": 384, "min_y": -64, "height": 384,
    "infiniburn": "#minecraft:infiniburn_overworld", "effects": "minecraft:overworld",
    "monster_spawn_light_level": 0, "monster_spawn_block_light_limit": 0})

write(f"{D}/dimension/desert_planet.json", {
    "type": f"{M}:desert_planet",
    "generator": {"type": "minecraft:noise", "settings": f"{M}:desert_planet",
                  "biome_source": {"type": "minecraft:fixed", "biome": f"{M}:desert_planet"}}})

write(f"{D}/worldgen/biome/desert_planet.json", {
    "has_precipitation": False, "temperature": 2.0, "downfall": 0.0,
    "effects": {"sky_color": 0xE8862E, "fog_color": 0xE3A865,
                "water_color": 0x3F76E4, "water_fog_color": 0x050533},
    "spawners": {
        "monster": [],
        "creature": []},
    "spawn_costs": {}, "carvers": {}, "features": [[], [], [], [], [f"{M}:buildings"]]})

write(f"{D}/worldgen/configured_feature/buildings.json", {"type": f"{M}:buildings", "config": {}})
write(f"{D}/worldgen/placed_feature/buildings.json", {"feature": f"{M}:buildings", "placement": []})
write(f"{D}/loot_tables/chests/safe.json", {"type": "minecraft:chest", "pools": [
    {"rolls": {"min": 8, "max": 14}, "entries": [
        {"type": "minecraft:item", "name": f"{M}:energy_dust", "functions": [
            {"function": "minecraft:set_count", "count": {"min": 8, "max": 24}}]}]}]})
write(f"{D}/loot_tables/chests/bread.json", {"type": "minecraft:chest", "pools": [
    {"rolls": {"min": 4, "max": 8}, "entries": [
        {"type": "minecraft:item", "name": "minecraft:bread", "functions": [
            {"function": "minecraft:set_count", "count": {"min": 1, "max": 4}}]}]}]})
write(f"{D}/loot_tables/chests/harvester.json", {"type": "minecraft:chest", "pools": [
    {"rolls": {"min": 3, "max": 6}, "entries": [
        {"type": "minecraft:item", "name": f"{M}:energy_dust", "weight": 5, "functions": [
            {"function": "minecraft:set_count", "count": {"min": 1, "max": 4}}]},
        {"type": "minecraft:item", "name": "minecraft:iron_ingot", "weight": 3},
        {"type": "minecraft:item", "name": "minecraft:netherite_scrap", "weight": 1}]}]})

write(f"{D}/worldgen/noise/dunes.json", {"firstOctave": -6, "amplitudes": [1.0, 0.4]})
write(f"{D}/worldgen/noise/massif.json", {"firstOctave": -7, "amplitudes": [1.0, 0.5]})


def noise(name):
    return {"type": "minecraft:noise", "noise": f"{M}:{name}", "xz_scale": 1.0, "y_scale": 0.0}


def block(name, state):
    return {"type": "minecraft:block", "result_state": state}


def when(condition, rule):
    return {"type": "minecraft:condition", "if_true": condition, "then_run": rule}


density = {"type": "minecraft:add",
           "argument1": {"type": "minecraft:y_clamped_gradient",
                         "from_y": 40, "to_y": 140, "from_value": 1.0, "to_value": -1.0},
           "argument2": {"type": "minecraft:add",
                         "argument1": {"type": "minecraft:mul", "argument1": 0.35, "argument2": noise("dunes")},
                         "argument2": {"type": "minecraft:range_choice", "input": noise("massif"),
                                       "min_inclusive": 0.35, "max_exclusive": 10.0,
                                       "when_in_range": 0.7, "when_out_of_range": 0.0}}}

# Unter Stadt und Erntemaschinen wird das Gelaende eben (Oberkante y=92)
flat = {"type": "minecraft:y_clamped_gradient", "from_y": 43, "to_y": 143, "from_value": 1.0, "to_value": -1.0}
density = {"type": "minecraft:add", "argument1": density, "argument2": {
    "type": "minecraft:mul", "argument1": {"type": f"{M}:city_mask"},
    "argument2": {"type": "minecraft:add", "argument1": flat,
                  "argument2": {"type": "minecraft:mul", "argument1": -1.0, "argument2": density}}}}

router = {k: 0.0 for k in ["barrier", "fluid_level_floodedness", "fluid_level_spread", "lava",
                           "temperature", "vegetation", "continents", "erosion", "depth", "ridges",
                           "vein_toggle", "vein_ridged", "vein_gap"]}
router["initial_density_without_jaggedness"] = density
router["final_density"] = {"type": "minecraft:interpolated", "argument": density}

write(f"{D}/worldgen/noise_settings/desert_planet.json", {
    "sea_level": -64, "disable_mob_generation": False, "aquifers_enabled": False,
    "ore_veins_enabled": False, "legacy_random_source": False,
    "default_block": {"Name": "minecraft:sandstone"},
    "default_fluid": {"Name": "minecraft:air"},
    "noise": {"min_y": -64, "height": 384, "size_horizontal": 1, "size_vertical": 2},
    "noise_router": router, "spawn_target": [],
    "surface_rule": {"type": "minecraft:sequence", "sequence": [
        when({"type": "minecraft:vertical_gradient", "random_name": "minecraft:bedrock_floor",
              "true_at_and_below": {"above_bottom": 0}, "false_at_and_above": {"above_bottom": 5}},
             block("b", {"Name": "minecraft:bedrock"})),
        when({"type": "minecraft:noise_threshold", "noise": f"{M}:massif",
              "min_threshold": 0.35, "max_threshold": 10.0},
             block("r", {"Name": "minecraft:red_sandstone"})),
        when({"type": "minecraft:stone_depth", "offset": 3, "add_surface_depth": False,
              "secondary_depth_range": 0, "surface_type": "floor"},
             block("s", {"Name": "minecraft:sand"})),
    ]}})
print("Daten erzeugt")
