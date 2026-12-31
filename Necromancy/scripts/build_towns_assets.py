"""Writes the chest loot of the Frost and temple realm castles and village houses."""
import json
import os

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "data", "necromancy",
                   "loot_table", "chests")


def entry(name, weight, low, high):
    item = {"type": "minecraft:item", "name": name if ":" in name else "minecraft:" + name, "weight": weight}
    if high > 1:
        item["functions"] = [{"function": "minecraft:set_count",
                              "count": {"type": "minecraft:uniform", "min": low, "max": high}}]
    return item


def table(rolls, entries):
    return {"type": "minecraft:chest", "pools": [{
        "rolls": {"type": "minecraft:uniform", "min": rolls[0], "max": rolls[1]},
        "entries": [entry(*e) for e in entries]}]}


WORLDS = {
    "frost": ("necromancy:frost_crystal", "cooked_salmon", "snowball", "spruce_log"),
    "ancient": ("necromancy:ancient_amber", "cooked_chicken", "glow_berries", "jungle_log"),
}

for world, (gem, meat, odd, log) in WORLDS.items():
    tables = {
        "supplies": table((6, 10), [("bread", 10, 4, 12), (meat, 8, 3, 8), ("golden_carrot", 3, 2, 6), ("torch", 8, 8, 24),
                                    ("arrow", 7, 8, 24), ("coal", 6, 4, 12), (log, 5, 8, 16), (odd, 4, 4, 12)]),
        "armory": table((3, 6), [("iron_sword", 4, 1, 1), ("bow", 3, 1, 1), ("shield", 3, 1, 1), ("iron_helmet", 2, 1, 1),
                                 ("iron_chestplate", 2, 1, 1), ("iron_leggings", 2, 1, 1), ("iron_boots", 2, 1, 1),
                                 ("arrow", 8, 8, 32), ("iron_ingot", 6, 2, 8), ("diamond_sword", 1, 1, 1)]),
        "treasury": table((5, 8), [("emerald", 10, 3, 10), ("gold_ingot", 9, 3, 10), (gem, 6, 1, 4), ("diamond", 4, 1, 4),
                                   ("golden_apple", 3, 1, 3), ("experience_bottle", 4, 2, 8), ("enchanted_golden_apple", 1, 1, 1)]),
        "house": table((3, 6), [("bread", 10, 1, 4), ("apple", 8, 1, 4), ("emerald", 5, 1, 3), ("torch", 6, 2, 8),
                                ("book", 4, 1, 2), (odd, 4, 1, 6), (gem, 2, 1, 2)]),
    }
    for name, data in tables.items():
        os.makedirs(OUT, exist_ok=True)
        with open(os.path.join(OUT, "%s_castle_%s.json" % (world, name)), "w", newline="\n") as out:
            json.dump(data, out, indent=1)
