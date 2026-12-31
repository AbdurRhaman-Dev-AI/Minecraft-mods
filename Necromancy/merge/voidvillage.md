# Void village: changes to existing files

## src/main/java/com/abdur/necromancy/NecromancyMod.java
In the constructor, after `com.abdur.necromancy.registry.ModVoid.register(modEventBus);`:

    com.abdur.necromancy.voidvillage.VoidVillage.register(modEventBus);

Nothing else is needed: the creative tab, renderers, attributes and world placement hook themselves up.
No biome, dimension or worldgen JSON changes (villages are placed by code in necromancy:void_realm).

## src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json (add to "values")
"necromancy:vv_stone_bricks", "necromancy:vv_stone_brick_stairs", "necromancy:vv_stone_brick_slab", "necromancy:vv_dark_bricks", "necromancy:vv_dark_brick_stairs", "necromancy:vv_dark_brick_slab", "necromancy:vv_cobblestone", "necromancy:vv_cobblestone_stairs", "necromancy:vv_cobblestone_slab", "necromancy:vv_roof_tiles", "necromancy:vv_roof_tile_stairs", "necromancy:vv_roof_tile_slab", "necromancy:vv_trim_cyan", "necromancy:vv_trim_cyan_stairs", "necromancy:vv_trim_cyan_slab", "necromancy:vv_trim_pink", "necromancy:vv_trim_pink_stairs", "necromancy:vv_trim_pink_slab", "necromancy:vv_trim_white", "necromancy:vv_trim_white_stairs", "necromancy:vv_trim_white_slab", "necromancy:vv_trim_amber", "necromancy:vv_trim_amber_stairs", "necromancy:vv_trim_amber_slab", "necromancy:vv_cracked_bricks", "necromancy:vv_carved_bricks", "necromancy:vv_stone_wall", "necromancy:vv_glass", "necromancy:vv_glass_pane", "necromancy:vv_crystal_cyan", "necromancy:vv_crystal_pink", "necromancy:vv_crystal_white", "necromancy:vv_crystal_amber", "necromancy:vv_lantern_warm", "necromancy:vv_lantern_cyan", "necromancy:vv_lantern_pink", "necromancy:vv_lantern_white", "necromancy:vv_lantern_purple"

## src/main/resources/data/minecraft/tags/block/mineable/axe.json (add to "values")
"necromancy:vv_planks", "necromancy:vv_plank_stairs", "necromancy:vv_plank_slab", "necromancy:vv_beam", "necromancy:vv_fence", "necromancy:vv_door"

## Tag files written by scripts/build_voidvillage_assets.py
data/minecraft/tags/block/dirt, walls, fences, wooden_fences, stairs, slabs, wooden_doors. The script appends to what is
there; if another change creates one of these files afterwards, run the script again.

## Trees
The village's trees are drawn by one method, `Landscape.tree(Canvas, BlockPos, Theme.Glow, Random)` in
voidvillage/Landscape.java. Replace its body to use the four grove trees (CYAN, PINK, WHITE, AMBER). `base` is the
first block above the ground; it must keep within two blocks of the trunk, and write through `canvas.set`.

## src/main/resources/assets/necromancy/lang/en_us.json (add)
```json
  "block.necromancy.vv_stone_bricks": "Void Stone Bricks",
  "block.necromancy.vv_stone_brick_stairs": "Void Stone Brick Stairs",
  "block.necromancy.vv_stone_brick_slab": "Void Stone Brick Slab",
  "block.necromancy.vv_dark_bricks": "Dark Void Bricks",
  "block.necromancy.vv_dark_brick_stairs": "Dark Void Brick Stairs",
  "block.necromancy.vv_dark_brick_slab": "Dark Void Brick Slab",
  "block.necromancy.vv_cobblestone": "Void Cobblestone",
  "block.necromancy.vv_cobblestone_stairs": "Void Cobblestone Stairs",
  "block.necromancy.vv_cobblestone_slab": "Void Cobblestone Slab",
  "block.necromancy.vv_planks": "Void Planks",
  "block.necromancy.vv_plank_stairs": "Void Plank Stairs",
  "block.necromancy.vv_plank_slab": "Void Plank Slab",
  "block.necromancy.vv_roof_tiles": "Void Roof Tiles",
  "block.necromancy.vv_roof_tile_stairs": "Void Roof Tile Stairs",
  "block.necromancy.vv_roof_tile_slab": "Void Roof Tile Slab",
  "block.necromancy.vv_trim_cyan": "Cyan Roof Trim",
  "block.necromancy.vv_trim_cyan_stairs": "Cyan Roof Trim Stairs",
  "block.necromancy.vv_trim_cyan_slab": "Cyan Roof Trim Slab",
  "block.necromancy.vv_trim_pink": "Pink Roof Trim",
  "block.necromancy.vv_trim_pink_stairs": "Pink Roof Trim Stairs",
  "block.necromancy.vv_trim_pink_slab": "Pink Roof Trim Slab",
  "block.necromancy.vv_trim_white": "White Roof Trim",
  "block.necromancy.vv_trim_white_stairs": "White Roof Trim Stairs",
  "block.necromancy.vv_trim_white_slab": "White Roof Trim Slab",
  "block.necromancy.vv_trim_amber": "Amber Roof Trim",
  "block.necromancy.vv_trim_amber_stairs": "Amber Roof Trim Stairs",
  "block.necromancy.vv_trim_amber_slab": "Amber Roof Trim Slab",
  "block.necromancy.vv_cracked_bricks": "Cracked Void Bricks",
  "block.necromancy.vv_carved_bricks": "Carved Void Bricks",
  "block.necromancy.vv_beam": "Void Beam",
  "block.necromancy.vv_stone_wall": "Void Stone Wall",
  "block.necromancy.vv_fence": "Void Fence",
  "block.necromancy.vv_door": "Void Door",
  "block.necromancy.vv_glass": "Void Glass",
  "block.necromancy.vv_glass_pane": "Void Glass Pane",
  "block.necromancy.vv_crystal_cyan": "Cyan Void Crystal",
  "block.necromancy.vv_crystal_pink": "Pink Void Crystal",
  "block.necromancy.vv_crystal_white": "White Void Crystal",
  "block.necromancy.vv_crystal_amber": "Amber Void Crystal",
  "block.necromancy.vv_lantern_warm": "Warm Void Lantern",
  "block.necromancy.vv_lantern_cyan": "Cyan Void Lantern",
  "block.necromancy.vv_lantern_pink": "Pink Void Lantern",
  "block.necromancy.vv_lantern_white": "White Void Lantern",
  "block.necromancy.vv_lantern_purple": "Purple Void Lantern",
  "entity.necromancy.vv_farmer": "Void Farmer",
  "item.necromancy.vv_farmer_spawn_egg": "Void Farmer Spawn Egg",
  "entity.necromancy.vv_blacksmith": "Void Blacksmith",
  "item.necromancy.vv_blacksmith_spawn_egg": "Void Blacksmith Spawn Egg",
  "entity.necromancy.vv_merchant": "Void Merchant",
  "item.necromancy.vv_merchant_spawn_egg": "Void Merchant Spawn Egg",
  "entity.necromancy.vv_librarian": "Void Librarian",
  "item.necromancy.vv_librarian_spawn_egg": "Void Librarian Spawn Egg",
  "entity.necromancy.vv_miller": "Void Miller",
  "item.necromancy.vv_miller_spawn_egg": "Void Miller Spawn Egg",
  "entity.necromancy.vv_villager": "Void Villager",
  "item.necromancy.vv_villager_spawn_egg": "Void Villager Spawn Egg",
  "entity.necromancy.vv_guard": "Void Guard",
  "item.necromancy.vv_guard_spawn_egg": "Void Guard Spawn Egg",
  "entity.necromancy.vv_golem": "Void Golem",
  "item.necromancy.vv_golem_spawn_egg": "Void Golem Spawn Egg",
  "dialogue.necromancy.vv_farmer.0": "Void Farmer: The crystal lamps do the work of a sun here.",
  "dialogue.necromancy.vv_farmer.1": "Void Farmer: Carrots like the dark more than you would think.",
  "dialogue.necromancy.vv_farmer.2": "Void Farmer: Mind the edges on your way past the fields.",
  "dialogue.necromancy.vv_farmer.3": "Void Farmer: Bread for emeralds. A fair trade out here.",
  "dialogue.necromancy.vv_blacksmith.0": "Void Blacksmith: Iron is scarce between the islands. I waste none.",
  "dialogue.necromancy.vv_blacksmith.1": "Void Blacksmith: Keep your blade sharp; the rifts are not empty.",
  "dialogue.necromancy.vv_blacksmith.2": "Void Blacksmith: My forge has not gone cold in a year.",
  "dialogue.necromancy.vv_blacksmith.3": "Void Blacksmith: Bring me coal and we will both be glad.",
  "dialogue.necromancy.vv_merchant.0": "Void Merchant: Crystals, lanterns, timber. Look as long as you like.",
  "dialogue.necromancy.vv_merchant.1": "Void Merchant: Void crystal fetches a good price with me.",
  "dialogue.necromancy.vv_merchant.2": "Void Merchant: The caravans stopped. The trade did not.",
  "dialogue.necromancy.vv_merchant.3": "Void Merchant: A lantern is cheap. Being lost in the dark is not.",
  "dialogue.necromancy.vv_librarian.0": "Void Librarian: Every island drifts. I write down where.",
  "dialogue.necromancy.vv_librarian.1": "Void Librarian: Four trees, four colours, one old promise.",
  "dialogue.necromancy.vv_librarian.2": "Void Librarian: The shrines are older than our records.",
  "dialogue.necromancy.vv_librarian.3": "Void Librarian: Read by the purple lamps; they are kind to the eyes.",
  "dialogue.necromancy.vv_miller.0": "Void Miller: The void has its own wind, if you know where to set the sails.",
  "dialogue.necromancy.vv_miller.1": "Void Miller: Flour in my hair, as always.",
  "dialogue.necromancy.vv_miller.2": "Void Miller: Grain keeps well in the cold.",
  "dialogue.necromancy.vv_miller.3": "Void Miller: Hear the sails? That is tomorrow's bread.",
  "dialogue.necromancy.vv_villager.0": "Void Villager: Stay a while. The guards keep watch.",
  "dialogue.necromancy.vv_villager.1": "Void Villager: The great crystal hums when danger is near.",
  "dialogue.necromancy.vv_villager.2": "Void Villager: Follow the lamps and you will not fall.",
  "dialogue.necromancy.vv_villager.3": "Void Villager: We sleep when the clock says so. The sky never changes.",
  "sign.necromancy.vv_notice.0": "Village Notice",
  "sign.necromancy.vv_notice.1": "Lamps lit always",
  "sign.necromancy.vv_notice.2": "Mind the edges",
  "sign.necromancy.vv_notice.3": "Guests welcome"
```
