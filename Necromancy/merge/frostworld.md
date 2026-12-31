# frostworld: changes needed in existing files

No register call is needed: the classes in `com.abdur.necromancy.frostworld` subscribe themselves.

## `src/main/resources/assets/necromancy/lang/en_us.json`
```json
  "biome.necromancy.frost_sea": "Frozen Frost Sea"
```

## `src/main/java/com/abdur/necromancy/realm/Crypt.java`
The frost realm now has seas, so the crypt's stair can pass under deep water and needs a roof there.
In `build(...)`, inside the stair loop `for (int y = floor + 1; y <= ground; y++, z++)`, after the inner
`for (int x = -2; x <= 2; x++) { ... }` block, add:

```java
            for (int x = -2; x <= 2; x++)
                if (!brush.level().getFluidState(brush.at(x, y + 5, z)).isEmpty())
                    brush.set(x, y + 5, z, brick);
```
