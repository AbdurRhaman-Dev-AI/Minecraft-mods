# Realm Guide integration

In `src/main/java/com/abdur/necromancy/NecromancyMod.java`, add inside the constructor:

```java
        com.abdur.necromancy.guide.ModGuide.register(modEventBus);
```

The guide registers its own creative tab listener and login event. No client setup edit is needed.

Merge these entries into `src/main/resources/assets/necromancy/lang/en_us.json`:

```json
{
  "item.necromancy.realm_guide": "Realm Guide",
  "item.necromancy.realm_guide.tooltip": "Right-click to read",
  "guide.necromancy.contents": "Realm Guide\n\n",
  "guide.necromancy.back": "Back to contents",
  "guide.necromancy.chapter.0": "Getting started",
  "guide.necromancy.page.2": "Defeat the Ender\nDragon. Nearby\nplayers receive the\nDragon's Seal Key.\nUse it in the\nOverworld to find\nthe Vault.",
  "guide.necromancy.page.3": "Story order: Frost\nQueen, Demon\nGeneral, Ancient\nGuardian, then Void\nLeviathan. Keep\neach boss's main\nreward.",
  "guide.necromancy.chapter.1": "Realm travel",
  "guide.necromancy.page.4": "Build a frame with\na 2 by 3 empty\nhole. Corners can\nbe empty. Use the\nSeal Key on an\ninner face. Wait\ninside the portal.",
  "guide.necromancy.page.5": "Frost frame:\namethyst blocks\nbelow, packed ice\nat the sides, glass\nblocks on top. Only\nthe key is needed.",
  "guide.necromancy.page.6": "Demon frame: magma\nblocks below, red\nnether bricks at\nthe sides,\nshroomlights on\ntop. Carry the\nEternal Frost\nCrown.",
  "guide.necromancy.page.7": "Ancient frame: moss\nblocks below, mossy\nstone bricks at the\nsides, gold blocks\non top. Carry the\nInfernal Katana.",
  "guide.necromancy.page.8": "Void frame: end\nstone bricks below,\ncrying obsidian at\nthe sides, purpur\npillars on top.\nCarry the Heart of\nNature.",
  "guide.necromancy.page.9": "Build realm gates\nin the Overworld.\nUse the return\nportal in a realm\nto go home. The key\nis reusable.",
  "guide.necromancy.chapter.2": "Boss fights",
  "guide.necromancy.page.10": "Frost Queen: find\nthe frost castle\nwith your key.\nTouch its throne.\nWatch for ice\nspikes, beams and\nfrozen rings.\nReward: Eternal\nFrost Crown.",
  "guide.necromancy.page.11": "Demon General:\nfollow your key to\nhis arena. Watch\nfor slashes, dashes\nand fire tornadoes.\nReward: Infernal\nKatana.",
  "guide.necromancy.page.12": "Ancient Guardian:\nfollow your key to\nthe temple. Watch\nfor slams, thorns,\nvines and falling\nrocks. Reward:\nHeart of Nature.",
  "guide.necromancy.page.13": "Void trials: touch\nthe underground\naltar to wake the\nRed Leviathan.\nCarry Blood Essence\nto open the sky\naltar for the\nGolden Leviathan.",
  "guide.necromancy.page.14": "Void Leviathan:\nbeat both lesser\nserpents and bring\nGolden Essence to\nopen the throne.\nWatch for beams,\nspikes and black\nholes. Reward: Void\nCore.",
  "guide.necromancy.page.15": "Thrones need a\ndifficulty above\nPeaceful. Use a bed\nbefore a fight.\nLook for gear and\nsupplies from realm\nvillagers.",
  "guide.necromancy.page.16": "Warmth stops\nfreezing. Sundering\nstops bosses\nhealing. Cinder\nWard helps against\nfire. Greater\nMending heals and\nadds extra hearts.",
  "guide.necromancy.page.17": "Carry Heartward\nCharm for the\nAncient Guardian.\nCarry Seal of\nAnchoring and\nGolden Charm for\nthe Void fight.\nGolden Charm\nweakens the pull.",
  "guide.necromancy.chapter.3": "Biomes",
  "guide.necromancy.page.18": "Overworld: Sakura\nHills and Crimson\nGrove. Frost: Frost\nPastel and Frost\nSea. Ancient:\nAncient Temple.",
  "guide.necromancy.page.19": "Demon: Crimson\nProvince, Scarlet\nForest, Ember Marsh\nand Ashen\nHighlands. Void:\nShattered Void.",
  "guide.necromancy.chapter.4": "Creatures",
  "guide.necromancy.page.20": "The next pages show\nrealm creatures and\ntheir drops.\nHostile means they\nattack you. Use pet\ntreats until hearts\nappear.",
  "guide.necromancy.page.21": "Frost Pales:\nhostile. Drops ice\nand quartz. Frost\nWisp: hostile.\nDrops snowballs and\namethyst.",
  "guide.necromancy.page.22": "Frost Golem:\nhostile. Drops\npacked ice, iron\ningots and diamond.\nSnow Spirit fights\nback. Drops snow\nblocks and phantom\nmembrane.",
  "guide.necromancy.page.23": "Ice Deer: peaceful.\nTame with sweet\nberries. Drops\nmutton and leather.\nFrost Cacel: helps\nyou. Tame with\nfrost crystals. No\ncustom drops.",
  "guide.necromancy.page.24": "Demon Soldier:\nhostile. Drops\ndemon essence, soul\nshard and demon\nblade. Demon Golem:\nhostile. Drops\ndemon core, essence\nand netherite\nscrap.",
  "guide.necromancy.page.25": "Demon Spirit:\nhostile. Drops soul\nshards, demon\nessence and soul\nsand. Masked\nWanderer is hostile\nand drops an Oni\nHeart. Hurt it in\nsoul lantern light.",
  "guide.necromancy.page.26": "Demon Wolf: found\nin the Demon Realm.\nTame with demon\nbones. Feed meat or\ndemon bones to heal\nit.",
  "guide.necromancy.page.27": "Moss Sentinel:\nhostile. Drops\nmoss, iron and\namber. Ancestral\nSpirit: hostile.\nDrops amethyst,\nglowstone dust and\namber.",
  "guide.necromancy.page.28": "Thorn Stalker:\nhostile. Drops\nsweet berries,\nstring and amber.\nCrystal Shardling:\nhostile. Drops\namethyst and\nemerald.",
  "guide.necromancy.page.29": "Blossom Stag:\npeaceful, Ancient\nRealm. Tame with\nglow berries. Drops\nleather and mutton.",
  "guide.necromancy.page.30": "Rift Stalker:\nhostile, Void.\nDrops ender pearl,\nvoid crystal and\nleather. Void\nJelly: hostile.\nDrops membrane,\nglowstone dust and\nvoid crystal.",
  "guide.necromancy.page.31": "Shard Sentinel:\nhostile, Void.\nDrops void\ncrystals, diamonds\nand obsidian. Star\nMoth: peaceful.\nTame with chorus\nfruit. Drops string\nand glowstone dust.",
  "guide.necromancy.page.32": "Red and Golden\nLeviathans are\nhostile. Red drops\nBlood Essence and\nred scales. Golden\ndrops Golden\nEssence and golden\nscales. Both drop\nshards.",
  "guide.necromancy.page.33": "Void Butterfly and\nFirefly are\nharmless. They may\ndrop glowstone\ndust. Void Beetles\nmay drop void\ncrystals.",
  "guide.necromancy.page.34": "Abyssal Fish and\nAbyssal Lanternfish\nlive in frost\nwaters. Watch for\ntheir bites and\nattacks.",
  "guide.necromancy.page.35": "Demon Leviathan and\nVoid Jellykraken\nspawn in Crimson\nProvince waters.\nHell Phoenix lives\nin Ancient Temple\nand fights\nmonsters.",
  "guide.necromancy.page.36": "Hell Wolf: found in\nthe Nether. Tame\nwith black bones.\nPets can follow or\nsit.",
  "guide.necromancy.page.37": "The hostile realm\ncreatures cannot be\ntamed. Click your\ntame realm pet with\nan empty hand to\nmake it sit or\nfollow.",
  "guide.necromancy.chapter.5": "Places and people",
  "guide.necromancy.page.38": "Realm villages\noffer trades and\nmaps. Use the Seal\nKey in a realm to\npoint toward the\nboss arena. Sneak\nand use it for the\nvillage.",
  "guide.necromancy.page.39": "Explore villages\nfor supplies before\nvisiting castles\nand other boss\nsites. The\nOverworld also has\nvillage and castle\nsites.",
  "guide.necromancy.chapter.6": "Gear and beds",
  "guide.necromancy.page.40": "Full armor sets\ngive powers.\nInferno, Shadow,\nCrimson, Frost,\nVenom, Royal and\nSeraph have special\nset effects.",
  "guide.necromancy.page.41": "Shadow gives night\nvision. Inferno\ngives fire\nresistance and\nhealing. Frost\ngives resistance\nand stops freezing.",
  "guide.necromancy.page.42": "Venom clears poison\nand boosts jumps.\nRoyal gives luck\nand faster mining.\nSeraph gives slow\nfalling and healing\nwhen weak. Crimson\nboosts damage when\nweak.",
  "guide.necromancy.page.43": "Beds set your spawn\nin every dimension.\nThey do not\nexplode. In places\nwhere you cannot\nsleep, a bed still\nsets your spawn.",
  "guide.necromancy.page.44": "Death keeps you in\nthe same realm. You\nreturn at a usable\nbed there, or near\nyour entry on safe\nground. Working\nrespawn anchors\nstill work.",
  "guide.necromancy.chapter.7": "Find big places",
  "guide.necromancy.page.45": "With command\naccess, type\n/locate structure\nthen necromancy:\nand use the\nsuggestions. Choose\noverworld_village\nor\noverworld_castle.",
  "guide.necromancy.page.46": "For realm boss\nsites, use your\nSeal Key. For\nvillages, sneak and\nuse it. Villager\nmaps also point to\nplaces."
}
```

## Verification and omissions

Facts were checked against Act, DragonsSealKeyItem, RealmPortalBlock, RealmSites,
StoryEvents, Progress, the realm registries, the creature classes, the boss
ability and reward methods, dimension and biome modifier data, SetBonus, and
BedRules/RespawnRules. The locate names are the two actual worldgen structure
JSON files. The other realm sites use the Seal Key rather than registered
structure IDs.

The guide covers the main boss rewards, selected preparation items, realm
animals and enemies, and general villages/castles. The full set of secondary
quest steps, auxiliary boss drops, summon-only minions, hatchling, detailed
villager jobs, and the drops/taming details of wolves, fish and giants were
not fully verified and are omitted. Nether and End vanilla portal construction
is also omitted because it is not implemented by this mod. The book title and
author metadata are plain strings as required by WrittenBookContent; all
visible page text, links and tooltip use translation keys.

The asset generator was run. The new GameTests were added but not executed,
as the shared brief forbids builds. In-game font layout and clicking are
therefore unverified.
