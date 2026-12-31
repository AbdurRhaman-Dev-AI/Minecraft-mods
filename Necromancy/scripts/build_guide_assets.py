import json
import struct
import textwrap
import zlib
from pathlib import Path

root = Path(__file__).resolve().parents[1]
resources = root / "src/main/resources"
chapters = {
    "Getting started": [
        "Defeat the Ender Dragon. Nearby players receive the Dragon's Seal Key. Use it in the Overworld to find the Vault.",
        "Story order: Frost Queen, Demon General, Ancient Guardian, then Void Leviathan. Keep each boss's main reward.",
    ],
    "Realm travel": [
        "Build a frame with a 2 by 3 empty hole. Corners can be empty. Use the Seal Key on an inner face. Wait inside the portal.",
        "Frost frame: amethyst blocks below, packed ice at the sides, glass blocks on top. Only the key is needed.",
        "Demon frame: magma blocks below, red nether bricks at the sides, shroomlights on top. Carry the Eternal Frost Crown.",
        "Ancient frame: moss blocks below, mossy stone bricks at the sides, gold blocks on top. Carry the Infernal Katana.",
        "Void frame: end stone bricks below, crying obsidian at the sides, purpur pillars on top. Carry the Heart of Nature.",
        "Build realm gates in the Overworld. Use the return portal in a realm to go home. The key is reusable.",
    ],
    "Boss fights": [
        "Frost Queen: find the frost castle with your key. Touch its throne. Watch for ice spikes, beams and frozen rings. Reward: Eternal Frost Crown.",
        "Demon General: follow your key to his arena. Watch for slashes, dashes and fire tornadoes. Reward: Infernal Katana.",
        "Ancient Guardian: follow your key to the temple. Watch for slams, thorns, vines and falling rocks. Reward: Heart of Nature.",
        "Void trials: touch the underground altar to wake the Red Leviathan. Carry Blood Essence to open the sky altar for the Golden Leviathan.",
        "Void Leviathan: beat both lesser serpents and bring Golden Essence to open the throne. Watch for beams, spikes and black holes. Reward: Void Core.",
        "Thrones need a difficulty above Peaceful. Use a bed before a fight. Look for gear and supplies from realm villagers.",
        "Warmth stops freezing. Sundering stops bosses healing. Cinder Ward helps against fire. Greater Mending heals and adds extra hearts.",
        "Carry Heartward Charm for the Ancient Guardian. Carry Seal of Anchoring and Golden Charm for the Void fight. Golden Charm weakens the pull.",
    ],
    "Biomes": [
        "Overworld: Sakura Hills and Crimson Grove. Frost: Frost Pastel and Frost Sea. Ancient: Ancient Temple.",
        "Demon: Crimson Province, Scarlet Forest, Ember Marsh and Ashen Highlands. Void: Shattered Void.",
    ],
    "Creatures": [
        "The next pages show realm creatures and their drops. Hostile means they attack you. Use pet treats until hearts appear.",
        "Frost Pales: hostile. Drops ice and quartz. Frost Wisp: hostile. Drops snowballs and amethyst.",
        "Frost Golem: hostile. Drops packed ice, iron ingots and diamond. Snow Spirit fights back. Drops snow blocks and phantom membrane.",
        "Ice Deer: peaceful. Tame with sweet berries. Drops mutton and leather. Frost Cacel: helps you. Tame with frost crystals. No custom drops.",
        "Demon Soldier: hostile. Drops demon essence, soul shard and demon blade. Demon Golem: hostile. Drops demon core, essence and netherite scrap.",
        "Demon Spirit: hostile. Drops soul shards, demon essence and soul sand. Masked Wanderer is hostile and drops an Oni Heart. Hurt it in soul lantern light.",
        "Demon Wolf: found in the Demon Realm. Tame with demon bones. Feed meat or demon bones to heal it.",
        "Moss Sentinel: hostile. Drops moss, iron and amber. Ancestral Spirit: hostile. Drops amethyst, glowstone dust and amber.",
        "Thorn Stalker: hostile. Drops sweet berries, string and amber. Crystal Shardling: hostile. Drops amethyst and emerald.",
        "Blossom Stag: peaceful, Ancient Realm. Tame with glow berries. Drops leather and mutton.",
        "Rift Stalker: hostile, Void. Drops ender pearl, void crystal and leather. Void Jelly: hostile. Drops membrane, glowstone dust and void crystal.",
        "Shard Sentinel: hostile, Void. Drops void crystals, diamonds and obsidian. Star Moth: peaceful. Tame with chorus fruit. Drops string and glowstone dust.",
        "Red and Golden Leviathans are hostile. Red drops Blood Essence and red scales. Golden drops Golden Essence and golden scales. Both drop shards.",
        "Void Butterfly and Firefly are harmless. They may drop glowstone dust. Void Beetles may drop void crystals.",
        "Abyssal Fish and Abyssal Lanternfish live in frost waters. Watch for their bites and attacks.",
        "Demon Leviathan and Void Jellykraken spawn in Crimson Province waters. Hell Phoenix lives in Ancient Temple and fights monsters.",
        "Hell Wolf: found in the Nether. Tame with black bones. Pets can follow or sit.",
        "The hostile realm creatures cannot be tamed. Click your tame realm pet with an empty hand to make it sit or follow.",
    ],
    "Places and people": [
        "Realm villages offer trades and maps. Use the Seal Key in a realm to point toward the boss arena. Sneak and use it for the village.",
        "Explore villages for supplies before visiting castles and other boss sites. The Overworld also has village and castle sites.",
    ],
    "Gear and beds": [
        "Full armor sets give powers. Inferno, Shadow, Crimson, Frost, Venom, Royal and Seraph have special set effects.",
        "Shadow gives night vision. Inferno gives fire resistance and healing. Frost gives resistance and stops freezing.",
        "Venom clears poison and boosts jumps. Royal gives luck and faster mining. Seraph gives slow falling and healing when weak. Crimson boosts damage when weak.",
        "Beds set your spawn in every dimension. They do not explode. In places where you cannot sleep, a bed still sets your spawn.",
        "Death keeps you in the same realm. You return at a usable bed there, or near your entry on safe ground. Working respawn anchors still work.",
    ],
    "Find big places": [
        "With command access, type /locate structure then necromancy: and use the suggestions. Choose overworld_village or overworld_castle.",
        "For realm boss sites, use your Seal Key. For villages, sneak and use it. Villager maps also point to places.",
    ],
}

def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")

lang = {
    "item.necromancy.realm_guide": "Realm Guide",
    "item.necromancy.realm_guide.tooltip": "Right-click to read",
    "guide.necromancy.contents": "Realm Guide\n\n",
    "guide.necromancy.back": "Back to contents",
}
starts = []
page = 2
for chapter, paragraphs in chapters.items():
    starts.append(page)
    lang[f"guide.necromancy.chapter.{len(starts)-1}"] = chapter
    for paragraph in paragraphs:
        lines = textwrap.wrap(paragraph, width=19, break_long_words=True, break_on_hyphens=False)
        # Each page reserves two lines for the navigation link.
        for offset in range(0, len(lines), 11):
            lang[f"guide.necromancy.page.{page}"] = "\n".join(lines[offset:offset+11])
            page += 1

assert page - 1 <= 100
package = root / "src/main/java/com/abdur/necromancy/guide"
(package / "GuidePages.java").write_text("""package com.abdur.necromancy.guide;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.component.WrittenBookContent;

public final class GuidePages {
    private static final int[] CHAPTER_STARTS = {%s};
    public static final int PAGE_COUNT = %d;

    private GuidePages() {}

    public static WrittenBookContent content() {
        List<Filterable<Component>> pages = new ArrayList<>();
        MutableComponent contents = Component.translatable("guide.necromancy.contents");
        for (int i = 0; i < CHAPTER_STARTS.length; i++) {
            contents.append(link("guide.necromancy.chapter." + i, CHAPTER_STARTS[i])).append("\\n");
        }
        pages.add(Filterable.passThrough(contents));
        for (int page = 2; page <= PAGE_COUNT; page++) {
            pages.add(Filterable.passThrough(Component.translatable("guide.necromancy.page." + page)
                    .append("\\n\\n").append(link("guide.necromancy.back", 1))));
        }
        return new WrittenBookContent(Filterable.passThrough("Realm Guide"), "Necromancy", 0, pages, true);
    }

    private static MutableComponent link(String key, int page) {
        return Component.translatable(key).withStyle(style -> style.withColor(ChatFormatting.DARK_BLUE)
                .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, Integer.toString(page))));
    }
}
""" % (", ".join(map(str, starts)), page-1), encoding="utf-8")

write_json(resources / "data/necromancy/recipe/realm_guide.json", {
    "type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [{"item": "minecraft:book"}, {"item": "minecraft:paper"}],
    "result": {"id": "necromancy:realm_guide", "count": 1}
})
write_json(resources / "assets/necromancy/models/item/realm_guide.json", {
    "parent": "minecraft:item/generated", "textures": {"layer0": "necromancy:item/realm_guide"}
})

# Hand-drawn 16px book with gold corners, pale paper and a violet compass.
art = [
    "................",
    "...gggggggggg...",
    "..gBBBBBBBBBdg..",
    "..gBbbbbbbbBdg..",
    "..gBb..g..bBdg..",
    "..gBb.gcg.bBdg..",
    "..gBbgcwcgbBdg..",
    "..gBb.gcg.bBdg..",
    "..gBb..g..bBdg..",
    "..gBbbbbbbbBdg..",
    "..gBBgggggBBdg..",
    "..gBBBBBBBBBdg..",
    "..ggggggggggdg..",
    "...pppppppppdg..",
    "....ggggggggg...",
    "................",
]
colors = {".": (0,0,0,0), "g": (222,169,70,255), "B": (48,29,79,255),
          "b": (90,52,132,255), "d": (107,65,39,255), "p": (244,224,179,255),
          "c": (151,100,233,255), "w": (237,223,255,255)}
raw = b"".join(b"\x00" + bytes(v for pixel in row for v in colors[pixel]) for row in art)
def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind+data))
texture = resources / "assets/necromancy/textures/item/realm_guide.png"
texture.parent.mkdir(parents=True, exist_ok=True)
texture.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">2I5B",16,16,8,6,0,0,0))
                    + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

(root / "merge/guide.md").write_text("""# Realm Guide integration

In `src/main/java/com/abdur/necromancy/NecromancyMod.java`, add inside the constructor:

```java
        com.abdur.necromancy.guide.ModGuide.register(modEventBus);
```

The guide registers its own creative tab listener and login event. No client setup edit is needed.

Merge these entries into `src/main/resources/assets/necromancy/lang/en_us.json`:

```json
""" + json.dumps(lang, indent=2, ensure_ascii=False) + "\n```\n", encoding="utf-8")
print(f"{page-1} pages; chapter starts {starts}")
