# finishing: changes needed in existing files

## `src/main/resources/assets/necromancy/lang/en_us.json`
```json
  "block.necromancy.voidworld_waterfall": "Void Waterfall",
  "block.necromancy.voidworld_pool_bed": "Void Pool Bed"
```

## `src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json` (append to "values")
`"necromancy:voidworld_pool_bed"`

## Notes
No Java registration or biome edits are needed: both registries are already registered, the waterfall and pool bed are
part of the existing `voidworld_landscape` feature, and the Demon Realm flora is added by the new biome modifier
`neoforge/biome_modifier/demonworld_foreign_flora.json`.
`scripts/build_grove_assets.py` writes a still vine texture: run `scripts/build_finishing_assets.py` after it.
