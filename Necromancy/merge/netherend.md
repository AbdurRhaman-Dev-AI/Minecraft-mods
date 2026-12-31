# Nether, End, reactor glass, Just Enough Resources

## Lines to add to src/main/resources/META-INF/neoforge.mods.toml

```toml
[[mixins]]
config = "necromancy.netherend.mixins.json"

# Load after these so the two vanilla dimensions keep their owners (all optional)
[[dependencies.necromancy]]
modId = "stellarity"
type = "optional"
versionRange = "[3.1,)"
ordering = "AFTER"
side = "BOTH"

[[dependencies.necromancy]]
modId = "netherman"
type = "optional"
versionRange = "[1.1,)"
ordering = "AFTER"
side = "BOTH"
```

No registry calls, lang entries or config files are needed.

## One thing to check on a world or server made before this

A dedicated server whose server.properties already says `level-type=wover\:normal` must be set to
`level-type=minecraft\:normal` before the world is created. A world already created with the WoVer world type keeps it.

## Test with the full pack (run/mods, -PpackTest)

Create a new world with the default world type, then:
- End: `/locate biome stellarity:the_hallow` finds it.
- Nether: `/locate structure netherman:mansion_nether` finds it; no `betternether:` biome can be located there.
- log has no mixin warnings for `necromancy.netherend.mixins.json`.
