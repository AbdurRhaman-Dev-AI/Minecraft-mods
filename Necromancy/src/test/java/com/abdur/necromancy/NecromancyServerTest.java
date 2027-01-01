package com.abdur.necromancy;

import com.abdur.necromancy.client.HellWolfModelData;
import com.abdur.necromancy.client.ScytheModelData;
import com.abdur.necromancy.entity.HellWolfEntity;
import com.abdur.necromancy.frostworld.FrostShipbreaker;
import com.abdur.necromancy.frostworld.RedShipbreaker;
import com.abdur.necromancy.item.NecromancyScytheItem;
import com.abdur.necromancy.overworld.EarlyLowSpecConfig;
import com.abdur.necromancy.registry.ModCreativeTabs;
import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModItems;
import com.abdur.necromancy.registry.ModParticles;
import com.abdur.necromancy.registry.ModRealm;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EphemeralTestServerProvider.class)
public class NecromancyServerTest {

    @Test
    void testScytheRegistrationPropertiesAndCreativeTab(MinecraftServer server) throws Exception {
        assertTrue(ModItems.NECROMANCY_SCYTHE.isBound(), "necromancy:necromancy_scythe must be registered");
        assertInstanceOf(NecromancyScytheItem.class, ModItems.NECROMANCY_SCYTHE.get());
        assertTrue(ModParticles.PURPLE_SMOKE.isBound(), "necromancy:purple_smoke must be registered");
        assertTrue(ModParticles.PURPLE_SPARK.isBound(), "necromancy:purple_spark must be registered");
        assertTrue(ModCreativeTabs.NECROMANCY_TAB.isBound(), "Necromancy creative tab must be registered");

        ItemStack stack = new ItemStack(ModItems.NECROMANCY_SCYTHE.get());
        assertEquals(3000, stack.getMaxDamage(), "Scythe durability must be 3000");
        assertEquals(Rarity.EPIC, stack.getRarity(), "Scythe rarity must be EPIC");
        assertTrue(stack.has(DataComponents.FIRE_RESISTANT), "Scythe must be fire-resistant");
        assertTrue(stack.has(DataComponents.ATTRIBUTE_MODIFIERS), "Scythe must carry sword attribute modifiers");

        ItemAttributeModifiers attrs = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        assertNotNull(attrs);
        double bonusDamage = attrs.modifiers().stream()
                .filter(e -> e.attribute().equals(Attributes.ATTACK_DAMAGE))
                .mapToDouble(e -> e.modifier().amount())
                .sum();
        assertEquals(7.0D, 1.0D + bonusDamage, 0.001D, "Scythe total attack damage must equal 7");

        // Wither IV (amplifier=3) for 200 ticks (10s) = 4x Wither Skeleton's Wither I
        assertEquals(200, NecromancyScytheItem.WITHER_DURATION_TICKS);
        assertEquals(3, NecromancyScytheItem.WITHER_AMPLIFIER);

        try (InputStream is = NecromancyMod.class.getClassLoader()
                .getResourceAsStream("data/necromancy/recipe/necromancy_scythe.json")) {
            assertNotNull(is, "Missing necromancy_scythe recipe");
            String json = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(json.contains("godtechascension:god_core"));
            assertTrue(json.contains("godtechascension:god_crystal"));
            assertTrue(json.contains("minecraft:amethyst_shard"));
            assertTrue(json.contains("minecraft:crying_obsidian"));
        }
    }

    @Test
    void testSculpted3DMeshAnd4KTextures(MinecraftServer server) throws Exception {
        ScytheModelData.BakedMesh mesh = ScytheModelData.get("models/item/necromancy_scythe_mesh.bin");
        assertNotNull(mesh, "Must load baked binary scythe mesh");
        assertTrue(mesh.triangleCount() >= 3000 && mesh.triangleCount() <= 7500,
                "Expected watertight detailed mesh (3000..7500 tris), got " + mesh.triangleCount());
        assertTrue(mesh.vertexCount() > 1500);

        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (int i = 0; i < mesh.vertexCount(); i++) {
            assertTrue(Float.isFinite(mesh.posX()[i]) && Float.isFinite(mesh.posY()[i]) && Float.isFinite(mesh.posZ()[i]));
            assertTrue(Float.isFinite(mesh.normX()[i]) && Float.isFinite(mesh.normY()[i]) && Float.isFinite(mesh.normZ()[i]));
            assertTrue(Float.isFinite(mesh.u()[i]) && Float.isFinite(mesh.v()[i]));
            minX = Math.min(minX, mesh.posX()[i]);
            maxX = Math.max(maxX, mesh.posX()[i]);
            minY = Math.min(minY, mesh.posY()[i]);
            maxY = Math.max(maxY, mesh.posY()[i]);
        }
        assertTrue(maxX - minX > 0.04F, "Expected genuine 3D sculpted depth across X, got " + (maxX - minX));
        assertEquals(2.20F, maxY - minY, 0.02F, "Scythe mesh height must be 2.2 blocks");

        for (int idx : mesh.indices()) {
            assertTrue(idx >= 0 && idx < mesh.vertexCount(), "Vertex index out of bounds: " + idx);
        }

        for (String texPath : new String[]{
                "assets/necromancy/textures/item/necromancy_scythe_3d.png",
                "assets/necromancy/textures/item/necromancy_scythe_3d_emissive.png"
        }) {
            try (InputStream is = NecromancyMod.class.getClassLoader().getResourceAsStream(texPath)) {
                assertNotNull(is, "Missing texture resource: " + texPath);
                BufferedImage img = ImageIO.read(is);
                assertNotNull(img, "Unreadable PNG texture: " + texPath);
                assertEquals(512, img.getWidth(), texPath + " width must be 512 (detailed & VRAM-safe)");
                assertEquals(512, img.getHeight(), texPath + " height must be 512 (detailed & VRAM-safe)");
            }
        }

        try (InputStream is = NecromancyMod.class.getClassLoader()
                .getResourceAsStream("assets/necromancy/textures/item/necromancy_scythe_gui.png")) {
            assertNotNull(is, "Missing necromancy_scythe_gui.png");
            BufferedImage guiImg = ImageIO.read(is);
            assertNotNull(guiImg);
            assertEquals(128, guiImg.getWidth());
            assertEquals(128, guiImg.getHeight());
        }

        try (InputStream is = NecromancyMod.class.getClassLoader()
                .getResourceAsStream("assets/necromancy/textures/misc/purple_slash_glow.png")) {
            assertNotNull(is, "Missing purple_slash_glow.png");
            BufferedImage slashImg = ImageIO.read(is);
            assertNotNull(slashImg);
            assertEquals(256, slashImg.getWidth());
            assertEquals(128, slashImg.getHeight());
        }

        try (InputStream is = NecromancyMod.class.getClassLoader()
                .getResourceAsStream("assets/necromancy/textures/misc/purple_energy_swirl.png")) {
            assertNotNull(is, "Missing purple_energy_swirl.png");
            BufferedImage swirlImg = ImageIO.read(is);
            assertNotNull(swirlImg);
            assertEquals(128, swirlImg.getWidth());
            assertEquals(128, swirlImg.getHeight());
        }

        for (int i = 0; i < 8; i++) {
            String path = "assets/necromancy/textures/particle/purple_smoke_" + i + ".png";
            try (InputStream is = NecromancyMod.class.getClassLoader().getResourceAsStream(path)) {
                assertNotNull(is, "Missing " + path);
                BufferedImage img = ImageIO.read(is);
                assertNotNull(img);
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
            }
        }

        for (int i = 0; i < 4; i++) {
            String path = "assets/necromancy/textures/particle/purple_spark_" + i + ".png";
            try (InputStream is = NecromancyMod.class.getClassLoader().getResourceAsStream(path)) {
                assertNotNull(is, "Missing " + path);
                BufferedImage img = ImageIO.read(is);
                assertNotNull(img);
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
            }
        }
    }

    @Test
    void testHellWolfBlackBoneSpawnsAndAssets(MinecraftServer server) throws Exception {
        assertTrue(ModEntities.HELL_WOLF.isBound(), "necromancy:hell_wolf entity must be registered");
        assertTrue(ModItems.BLACK_BONE.isBound(), "necromancy:black_bone item must be registered");
        assertTrue(ModItems.HELL_WOLF_SPAWN_EGG.isBound(), "necromancy:hell_wolf_spawn_egg must be registered");

        assertTrue(ModEntities.HELL_WOLF.get().fireImmune(), "Hell Wolf EntityType must be fireImmune");
        assertEquals(250.0D, HellWolfEntity.MAX_HEALTH, 0.001D, "Hell Wolf must have 125 hearts (250 HP)");
        assertEquals(4.0D, HellWolfEntity.ATTACK_DAMAGE, 0.001D, "Hell Wolf must deal normal Wolf attack damage (4.0)");

        var attrs = HellWolfEntity.createAttributes().build();
        assertEquals(250.0D, attrs.getValue(Attributes.MAX_HEALTH), 0.001D);
        assertEquals(4.0D, attrs.getValue(Attributes.ATTACK_DAMAGE), 0.001D);

        ItemStack blackBone = new ItemStack(ModItems.BLACK_BONE.get());
        assertTrue(blackBone.has(DataComponents.FIRE_RESISTANT), "Black Bone must be fire-resistant");

        assertEquals(1.35F, ModEntities.HELL_WOLF.get().getWidth(), 0.01F, "Hell Wolf hitbox width must match Hoglin (1.35)");
        assertEquals(1.40F, ModEntities.HELL_WOLF.get().getHeight(), 0.01F, "Hell Wolf hitbox height must match Hoglin (1.40)");

        // Verify animated Hell Wolf 3D mesh (magic -5, 13 frames, full watertight 4000 tris)
        HellWolfModelData.AnimatedMesh wolfMesh = HellWolfModelData.get("models/entity/hell_wolf_mesh.bin");
        assertNotNull(wolfMesh);
        assertEquals(4000, wolfMesh.triangleCount(), "Hell Wolf must use watertight 4000-tri mesh");
        assertTrue(wolfMesh.emissiveTriangleCount() > 0 && wolfMesh.emissiveTriangleCount() < wolfMesh.triangleCount(),
                "Expected filtered emissive triangle subset, got " + wolfMesh.emissiveTriangleCount());
        assertEquals(13, wolfMesh.frameCount());
        assertTrue(wolfMesh.vertexCount() > 2000);

        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        for (int f = 0; f < wolfMesh.frameCount(); f++) {
            for (int i = 0; i < wolfMesh.vertexCount(); i++) {
                float x = wolfMesh.posX()[f][i];
                float y = wolfMesh.posY()[f][i];
                float z = wolfMesh.posZ()[f][i];
                assertTrue(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z));
                if (f == 0) {
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                    minZ = Math.min(minZ, z);
                    maxZ = Math.max(maxZ, z);
                }
            }
        }
        assertEquals(1.45F, maxY - minY, 0.04F, "Hell Wolf standing height must match Hoglin (1.45 blocks)");
        assertTrue(maxZ - minZ >= 2.75F, "Hell Wolf standing length must be >= 2.75 blocks, got " + (maxZ - minZ));

        ClassLoader cl = NecromancyMod.class.getClassLoader();
        for (String path : List.of(
                "assets/necromancy/models/item/black_bone.json",
                "assets/necromancy/models/item/hell_wolf_spawn_egg.json",
                "data/necromancy/neoforge/biome_modifier/add_hell_wolf_spawns.json"
        )) {
            assertNotNull(cl.getResource(path), "Missing resource: " + path);
        }

        try (InputStream is = cl.getResourceAsStream("assets/necromancy/textures/entity/hell_wolf.png")) {
            assertNotNull(is);
            BufferedImage img = ImageIO.read(is);
            assertEquals(512, img.getWidth());
            assertEquals(512, img.getHeight());
        }
        try (InputStream is = cl.getResourceAsStream("assets/necromancy/textures/entity/hell_wolf_emissive.png")) {
            assertNotNull(is);
            BufferedImage img = ImageIO.read(is);
            assertEquals(512, img.getWidth());
            assertEquals(512, img.getHeight());
        }
        try (InputStream is = cl.getResourceAsStream("assets/necromancy/textures/item/black_bone.png")) {
            assertNotNull(is);
            BufferedImage img = ImageIO.read(is);
            assertEquals(16, img.getWidth());
            assertEquals(16, img.getHeight());
        }
    }

    @Test
    void testNetherBiomeSpawnsApplied(MinecraftServer server) {
        var biomeRegistry = server.registryAccess().registryOrThrow(Registries.BIOME);
        List<ResourceKey<Biome>> netherBiomes = List.of(
                Biomes.NETHER_WASTES,
                Biomes.CRIMSON_FOREST,
                Biomes.WARPED_FOREST,
                Biomes.SOUL_SAND_VALLEY,
                Biomes.BASALT_DELTAS
        );

        for (ResourceKey<Biome> biomeKey : netherBiomes) {
            Biome biome = biomeRegistry.getOrThrow(biomeKey);
            List<MobSpawnSettings.SpawnerData> monsterSpawns = biome.getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
            MobSpawnSettings.SpawnerData hellWolfSpawn = monsterSpawns.stream()
                    .filter(s -> s.type == ModEntities.HELL_WOLF.get())
                    .findFirst()
                    .orElse(null);
            assertNotNull(hellWolfSpawn, "Hell Wolf MONSTER spawn missing from biome " + biomeKey.location());
            assertEquals(9, hellWolfSpawn.getWeight().asInt(), "Spawn weight mismatch in " + biomeKey.location());
            assertEquals(3, hellWolfSpawn.minCount, "minCount mismatch in " + biomeKey.location());
            assertEquals(4, hellWolfSpawn.maxCount, "maxCount mismatch in " + biomeKey.location());
        }

        assertEquals(SpawnPlacementTypes.ON_GROUND, SpawnPlacements.getPlacementType(ModEntities.HELL_WOLF.get()),
                "Hell Wolf SpawnPlacement must be ON_GROUND");
    }

    @Test
    void testBushyTreesAndFallingLeavesAssets() throws Exception {
        assertTrue(ModParticles.FALLING_LEAF.isBound(), "necromancy:falling_leaf must be registered");
        assertEquals("broken-seal-lite-v5.marker", EarlyLowSpecConfig.MARKER_FILE);
        assertEquals("mod/necromancy:resourcepacks/bushy_trees", EarlyLowSpecConfig.BUSHY_TREES_PACK_ID);

        ClassLoader cl = NecromancyMod.class.getClassLoader();

        // 1. Verify built-in pack.mcmeta
        try (InputStream is = cl.getResourceAsStream("resourcepacks/bushy_trees/pack.mcmeta")) {
            assertNotNull(is, "Missing resourcepacks/bushy_trees/pack.mcmeta");
            JsonObject root = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(34, root.getAsJsonObject("pack").get("pack_format").getAsInt());
        }

        // 2. Verify bushy leaves.json geometry, valid angles, bounds [-16, 32], and tintindex: 0
        Set<Float> validAngles = Set.of(-45f, -22.5f, 0f, 22.5f, 45f);
        try (InputStream is = cl.getResourceAsStream("resourcepacks/bushy_trees/assets/minecraft/models/block/leaves.json")) {
            assertNotNull(is, "Missing bushy leaves.json");
            JsonObject model = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            assertNull(model.get("render_type"), "leaves.json must omit render_type so Sodium controls Fancy/Fast");
            JsonArray elements = model.getAsJsonArray("elements");
            assertNotNull(elements);
            assertEquals(4, elements.size(), "Expected 4 grass-cross elements in bushy leaves.json");
            for (JsonElement el : elements) {
                JsonObject obj = el.getAsJsonObject();
                for (String key : List.of("from", "to")) {
                    for (JsonElement coord : obj.getAsJsonArray(key)) {
                        float v = coord.getAsFloat();
                        assertTrue(v >= -16f && v <= 32f, "Element coordinate out of bounds: " + v);
                    }
                }
                assertTrue(obj.has("rotation"), "Every grass-cross leaf plane must be rotated (no square cube)");
                float angle = obj.getAsJsonObject("rotation").get("angle").getAsFloat();
                assertTrue(validAngles.contains(angle), "Invalid MC block model rotation angle: " + angle);
                assertFalse(obj.get("shade").getAsBoolean(), "Grass-cross leaf planes must use shade:false");
                JsonObject faces = obj.getAsJsonObject("faces");
                assertEquals(2, faces.size(), "Each crossed leaf plane should have exactly 2 faces");
                for (String faceKey : faces.keySet()) {
                    JsonObject face = faces.getAsJsonObject(faceKey);
                    assertEquals(0, face.get("tintindex").getAsInt(),
                            "Face " + faceKey + " must have tintindex 0");
                    assertNull(face.get("cullface"),
                            "Grass-cross leaf plane face " + faceKey + " must not use cullface");
                }
            }
        }

        // 3. Verify azalea models in built-in pack
        for (String path : List.of(
                "resourcepacks/bushy_trees/assets/minecraft/models/block/azalea_leaves.json",
                "resourcepacks/bushy_trees/assets/minecraft/models/block/flowering_azalea_leaves.json"
        )) {
            try (InputStream is = cl.getResourceAsStream(path)) {
                assertNotNull(is, "Missing " + path);
                JsonObject m = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                assertEquals("minecraft:block/leaves", m.get("parent").getAsString());
            }
        }

        // 4. Verify all 9 necromancy leaf models inherit minecraft:block/leaves
        for (String name : List.of(
                "demonworld_scarlet_leaves.json",
                "elder_leaves.json",
                "grove_aurora_leaves.json",
                "grove_crystal_leaves.json",
                "grove_eclipse_leaves.json",
                "grove_sakura_leaves.json",
                "pastel_leaves_blue.json",
                "pastel_leaves_purple.json",
                "void_leaves.json"
        )) {
            try (InputStream is = cl.getResourceAsStream("assets/necromancy/models/block/" + name)) {
                assertNotNull(is, "Missing necromancy leaf model: " + name);
                JsonObject m = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                assertEquals("minecraft:block/leaves", m.get("parent").getAsString(), name + " must inherit minecraft:block/leaves");
            }
        }

        // 5. Verify falling_leaf particle definition and 3 transparent PNG sprites
        try (InputStream is = cl.getResourceAsStream("assets/necromancy/particles/falling_leaf.json")) {
            assertNotNull(is, "Missing falling_leaf.json");
            JsonArray texs = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("textures");
            assertEquals(3, texs.size());
        }
        for (int i = 0; i < 3; i++) {
            try (InputStream is = cl.getResourceAsStream("assets/necromancy/textures/particle/falling_leaf_" + i + ".png")) {
                assertNotNull(is, "Missing falling_leaf_" + i + ".png");
                BufferedImage img = ImageIO.read(is);
                assertEquals(8, img.getWidth());
                assertEquals(8, img.getHeight());
                boolean hasTransparent = false;
                boolean hasOpaque = false;
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        int a = (img.getRGB(x, y) >>> 24) & 0xFF;
                        if (a == 0) hasTransparent = true;
                        if (a >= 200) hasOpaque = true;
                    }
                }
                assertTrue(hasTransparent && hasOpaque, "falling_leaf_" + i + ".png must have both transparent and opaque pixels");
            }
        }

        // 6. Verify enableBuiltInPackInOptions handles existing, missing-key, and missing-file cases idempotently
        Path tmpDir = Files.createTempDirectory("necromancy-pack-test");
        try {
            Path missing = tmpDir.resolve("does_not_exist.txt");
            assertFalse(EarlyLowSpecConfig.enableBuiltInPackInOptions(missing, EarlyLowSpecConfig.BUSHY_TREES_PACK_ID));

            Path noKey = tmpDir.resolve("options_nokey.txt");
            Files.writeString(noKey, "renderDistance:6\n", StandardCharsets.UTF_8);
            assertTrue(EarlyLowSpecConfig.enableBuiltInPackInOptions(noKey, EarlyLowSpecConfig.BUSHY_TREES_PACK_ID));
            assertFalse(EarlyLowSpecConfig.enableBuiltInPackInOptions(noKey, EarlyLowSpecConfig.BUSHY_TREES_PACK_ID));
            assertTrue(Files.readString(noKey, StandardCharsets.UTF_8)
                    .contains("resourcePacks:[\"vanilla\",\"" + EarlyLowSpecConfig.BUSHY_TREES_PACK_ID + "\"]"));

            Path opts = tmpDir.resolve("options.txt");
            Files.writeString(opts, "renderDistance:6\nresourcePacks:[\"vanilla\"]\ngraphicsMode:0\n", StandardCharsets.UTF_8);
            assertTrue(EarlyLowSpecConfig.enableBuiltInPackInOptions(opts, EarlyLowSpecConfig.BUSHY_TREES_PACK_ID));
            assertFalse(EarlyLowSpecConfig.enableBuiltInPackInOptions(opts, EarlyLowSpecConfig.BUSHY_TREES_PACK_ID));
            String updated = Files.readString(opts, StandardCharsets.UTF_8);
            assertTrue(updated.contains("renderDistance:6"));
            assertTrue(updated.contains("graphicsMode:0"));
            assertTrue(updated.contains("[\"vanilla\",\"" + EarlyLowSpecConfig.BUSHY_TREES_PACK_ID + "\"]"), updated);
        } finally {
            Files.deleteIfExists(tmpDir.resolve("options_nokey.txt"));
            Files.deleteIfExists(tmpDir.resolve("options.txt"));
            Files.deleteIfExists(tmpDir);
        }
    }

    @Test
    void testDragonsSealKeyDisplayTransforms() throws Exception {
        ClassLoader cl = NecromancyMod.class.getClassLoader();
        try (InputStream is = cl.getResourceAsStream("assets/necromancy/models/item/dragons_seal_key.json")) {
            assertNotNull(is, "Missing dragons_seal_key.json");
            JsonObject root = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject display = root.getAsJsonObject("display");
            assertNotNull(display, "dragons_seal_key.json must define display transforms");
            for (String slot : List.of(
                    "firstperson_righthand",
                    "firstperson_lefthand",
                    "thirdperson_righthand",
                    "thirdperson_lefthand"
            )) {
                JsonObject t = display.getAsJsonObject(slot);
                assertNotNull(t, "Missing display transform slot: " + slot);
                assertEquals(3, t.getAsJsonArray("rotation").size());
                assertEquals(3, t.getAsJsonArray("translation").size());
                assertEquals(3, t.getAsJsonArray("scale").size());
            }
            assertEquals(100, display.getAsJsonObject("firstperson_righthand").getAsJsonArray("rotation").get(1).getAsInt());
            assertEquals(90, display.getAsJsonObject("thirdperson_righthand").getAsJsonArray("rotation").get(1).getAsInt());
        }
    }

    @Test
    void testRunicFrostTreeBlocksAndAssets() throws Exception {
        assertTrue(ModRealm.FROST_RUNIC_LOG.isBound(), "necromancy:frost_runic_log must be registered");
        assertTrue(ModRealm.BLOSSOM_RUNIC_LOG.isBound(), "necromancy:blossom_runic_log must be registered");
        assertTrue(ModRealm.FROST_WILLOW_VINE.isBound(), "necromancy:frost_willow_vine must be registered");
        assertTrue(ModRealm.RUNIC_FROST_TREE_BLUE.isBound(), "necromancy:runic_frost_tree_blue must be registered");
        assertTrue(ModRealm.RUNIC_FROST_TREE_PURPLE.isBound(), "necromancy:runic_frost_tree_purple must be registered");

        ClassLoader cl = NecromancyMod.class.getClassLoader();

        // Check mod block tags (use getResources so vanilla's jar copy doesn't shadow ours)
        for (String tagPath : List.of(
                "data/minecraft/tags/block/logs.json",
                "data/minecraft/tags/block/mineable/axe.json"
        )) {
            boolean foundFrost = false;
            boolean foundBlossom = false;
            var urls = cl.getResources(tagPath);
            while (urls.hasMoreElements()) {
                try (InputStream is = urls.nextElement().openStream()) {
                    String text = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    if (text.contains("necromancy:frost_runic_log")) foundFrost = true;
                    if (text.contains("necromancy:blossom_runic_log")) foundBlossom = true;
                }
            }
            assertTrue(foundFrost, tagPath + " missing frost_runic_log");
            assertTrue(foundBlossom, tagPath + " missing blossom_runic_log");
        }

        // Check configured features reference the new custom features
        for (var pair : List.of(
                List.of("data/necromancy/worldgen/configured_feature/frost_tree_blue.json", "necromancy:runic_frost_tree_blue"),
                List.of("data/necromancy/worldgen/configured_feature/frost_tree_purple.json", "necromancy:runic_frost_tree_purple")
        )) {
            try (InputStream is = cl.getResourceAsStream(pair.get(0))) {
                assertNotNull(is, "Missing " + pair.get(0));
                JsonObject obj = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                assertEquals(pair.get(1), obj.get("type").getAsString());
            }
        }

        // Check all 7 textures are 16x16 PNGs, and leaves/vine have transparency
        for (String tex : List.of(
                "frost_runic_log.png",
                "frost_runic_log_top.png",
                "blossom_runic_log.png",
                "blossom_runic_log_top.png",
                "frost_willow_vine.png",
                "pastel_leaves_blue.png",
                "pastel_leaves_purple.png"
        )) {
            try (InputStream is = cl.getResourceAsStream("assets/necromancy/textures/block/" + tex)) {
                assertNotNull(is, "Missing texture " + tex);
                BufferedImage img = ImageIO.read(is);
                assertEquals(16, img.getWidth(), tex + " width");
                assertEquals(16, img.getHeight(), tex + " height");
                if (tex.contains("leaves") || tex.contains("vine")) {
                    int trans = 0;
                    for (int y = 0; y < 16; y++) {
                        for (int x = 0; x < 16; x++) {
                            if (((img.getRGB(x, y) >>> 24) & 0xFF) < 128) trans++;
                        }
                    }
                    assertTrue(trans >= 40, tex + " should have lacy transparency, got " + trans + "/256");
                }
            }
        }
    }

    @Test
    void testAnimatedRealmPortals() throws Exception {
        ClassLoader cl = NecromancyMod.class.getClassLoader();
        for (String name : List.of("frost_portal", "demon_portal", "ancient_portal", "void_portal")) {
            // 1. Verify animated 16x512 (32-frame) colorful RGBA texture
            try (InputStream is = cl.getResourceAsStream("assets/necromancy/textures/block/" + name + ".png")) {
                assertNotNull(is, "Missing portal texture: " + name);
                BufferedImage img = ImageIO.read(is);
                assertEquals(16, img.getWidth(), name + " width");
                assertEquals(512, img.getHeight(), name + " height (32 animated frames)");
                int minA = 255;
                int colorSum = 0;
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        int argb = img.getRGB(x, y);
                        minA = Math.min(minA, (argb >>> 24) & 0xFF);
                        colorSum += Math.abs(((argb >> 16) & 0xFF) - ((argb >> 8) & 0xFF))
                                + Math.abs(((argb >> 8) & 0xFF) - (argb & 0xFF));
                    }
                }
                assertTrue(minA >= 200, name + " alpha should be vivid (>=200), got " + minA);
                assertTrue(colorSum > 4000, name + " should be colorful, not monochrome grey");
            }
            // 2. Verify .png.mcmeta animation metadata
            try (InputStream is = cl.getResourceAsStream("assets/necromancy/textures/block/" + name + ".png.mcmeta")) {
                assertNotNull(is, "Missing portal .mcmeta: " + name);
                JsonObject anim = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("animation");
                assertTrue(anim.get("interpolate").getAsBoolean(), name + " should interpolate frames");
            }
            // 3. Verify seamless fullbright block model (only north & south faces, shade:false)
            try (InputStream is = cl.getResourceAsStream("assets/necromancy/models/block/" + name + ".json")) {
                assertNotNull(is, "Missing portal model: " + name);
                JsonObject model = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                assertEquals("minecraft:translucent", model.get("render_type").getAsString());
                JsonObject el = model.getAsJsonArray("elements").get(0).getAsJsonObject();
                assertFalse(el.get("shade").getAsBoolean(), name + " model must have shade:false");
                JsonObject faces = el.getAsJsonObject("faces");
                assertEquals(2, faces.size(), name + " should only have north/south faces to prevent internal seams");
                assertTrue(faces.has("north") && faces.has("south"));
            }
        }
    }

    @Test
    void testRedShipbreakerAssetsAndScheduler() throws Exception {
        ClassLoader cl = NecromancyMod.class.getClassLoader();

        // 1. Verify all 5 crimson textures match Aquamirae UV dimensions and glow bright crimson
        var dims = List.of(
                List.of("red_shipbreaker.png", 72, 192),
                List.of("red_shipbreaker_overlay.png", 72, 192),
                List.of("red_shipbreaker_crest.png", 72, 72),
                List.of("red_shipbreaker_head.png", 512, 512),
                List.of("red_shipbreaker_head_overlay.png", 256, 256)
        );
        for (var spec : dims) {
            String name = (String) spec.get(0);
            int ew = (Integer) spec.get(1);
            int eh = (Integer) spec.get(2);
            try (InputStream is = cl.getResourceAsStream("assets/necromancy/textures/entity/" + name)) {
                assertNotNull(is, "Missing red shipbreaker texture: " + name);
                BufferedImage img = ImageIO.read(is);
                assertEquals(ew, img.getWidth(), name + " width");
                assertEquals(eh, img.getHeight(), name + " height");
                if (name.contains("overlay")) {
                    int redGlow = 0;
                    int transparent = 0;
                    for (int y = 0; y < eh; y++) {
                        for (int x = 0; x < ew; x++) {
                            int argb = img.getRGB(x, y);
                            int a = (argb >>> 24) & 0xFF;
                            if (a == 0) {
                                transparent++;
                            } else {
                                int r = (argb >> 16) & 0xFF;
                                int b = argb & 0xFF;
                                if (r >= 190 && r > b * 2) {
                                    redGlow++;
                                }
                            }
                        }
                    }
                    assertTrue(transparent > 0, name + " must keep transparent background");
                    assertTrue(redGlow >= 200, name + " must contain bright crimson glow pixels, got " + redGlow);
                }
            }
        }

        // 2. Verify client mixin config lists all 3 new Shipbreaker client mixins
        try (InputStream is = cl.getResourceAsStream("necromancy.client.mixins.json")) {
            assertNotNull(is);
            String txt = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(txt.contains("ShipbreakerClientEventMixin"));
            assertTrue(txt.contains("SplineBodyRendererMixin"));
            assertTrue(txt.contains("ModelShipbreakerHeadMixin"));
        }

        // 3. Verify RedShipbreaker flag & ID tracking lifecycle
        UUID id = UUID.randomUUID();
        RedShipbreaker.beginSpawningRed();
        assertTrue(RedShipbreaker.consumeSpawningRed());
        assertFalse(RedShipbreaker.consumeSpawningRed());
        RedShipbreaker.markRed(id);
        assertTrue(RedShipbreaker.isServerRed(id));
        RedShipbreaker.handleClientSync(id, true);
        assertTrue(RedShipbreaker.isClientRed(id));
        RedShipbreaker.setRenderingRed(true);
        assertTrue(RedShipbreaker.isRenderingRed());
        RedShipbreaker.setRenderingRed(false);
        assertFalse(RedShipbreaker.isRenderingRed());
        RedShipbreaker.handleClientSync(id, false);
        assertFalse(RedShipbreaker.isClientRed(id));
        RedShipbreaker.resetServer();
        assertFalse(RedShipbreaker.isServerRed(id));

        // 4. Verify Scheduler triggers both day and night after entry grace
        FrostShipbreaker.Scheduler sched = new FrostShipbreaker.Scheduler();
        var rng = net.minecraft.util.RandomSource.create(42L);
        assertFalse(sched.poll(1000L, rng), "Should honor entry grace");
        boolean dayFired = false;
        for (long t = 1020L; t < 11000L; t += 20L) {
            if (sched.poll(t, rng)) {
                dayFired = true;
                break;
            }
        }
        assertTrue(dayFired, "Scheduler must trigger during day in Frost Realm");
        sched.reset();
        assertFalse(sched.poll(14000L, rng), "Should honor entry grace at night");
        boolean nightFired = false;
        for (long t = 14020L; t < 22000L; t += 20L) {
            if (sched.poll(t, rng)) {
                nightFired = true;
                break;
            }
        }
        assertTrue(nightFired, "Scheduler must trigger during night in Frost Realm");
    }

    @Test
    void testBlocksAtlasFilterAndLowSpecV5() throws Exception {
        assertEquals("broken-seal-lite-v5.marker", EarlyLowSpecConfig.MARKER_FILE);
        ClassLoader cl = NecromancyMod.class.getClassLoader();
        // Use getResources so NeoForge/vanilla's blocks.json does not shadow the mod's copy
        var urls = cl.getResources("assets/minecraft/atlases/blocks.json");
        boolean foundModFilters = false;
        while (urls.hasMoreElements()) {
            try (InputStream is = urls.nextElement().openStream()) {
                JsonObject root = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                JsonArray sources = root.getAsJsonArray("sources");
                if (sources != null && sources.size() == 4
                        && "minecraft:filter".equals(sources.get(0).getAsJsonObject().get("type").getAsString())) {
                    for (JsonElement el : sources) {
                        JsonObject obj = el.getAsJsonObject();
                        assertEquals("minecraft:filter", obj.get("type").getAsString());
                        JsonObject pat = obj.getAsJsonObject("pattern");
                        assertNotNull(pat);
                        assertTrue(pat.has("namespace") && pat.has("path"));
                    }
                    foundModFilters = true;
                    break;
                }
            }
        }
        assertTrue(foundModFilters, "Missing mod assets/minecraft/atlases/blocks.json with 4 minecraft:filter entries");
    }

    @Test
    void testOverworldSchematicStructuresAndBiomeVibe(MinecraftServer server) throws Exception {
        assertTrue(com.abdur.necromancy.overworld.OverworldRegistry.BIOME_VIBE.isBound(),
                "necromancy:biome_vibe processor must be registered");

        ClassLoader cl = NecromancyMod.class.getClassLoader();
        List<String> groups = List.of("sakura", "woodland", "taiga", "plains", "swamp", "coastal", "mystic");
        List<String> forbiddenDims = List.of(
                "frost_realm", "demon_realm", "ancient_realm", "void_realm",
                "frost_pastel", "frost_sea", "scarlet_forest", "crimson_province",
                "ashen_highlands", "ember_marsh", "ancient_temple", "shattered_void",
                "the_nether", "the_end", "nether_wastes", "crimson_forest", "warped_forest",
                "soul_sand_valley", "basalt_deltas", "end_highlands"
        );

        try (InputStream procIs = cl.getResourceAsStream("data/necromancy/worldgen/processor_list/overworld_biome_vibe.json")) {
            assertNotNull(procIs, "Missing overworld_biome_vibe.json processor list");
            String txt = new String(procIs.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(txt.contains("necromancy:biome_vibe"));
        }

        int totalTemplates = 0;
        for (String group : groups) {
            // 1. Biome tag must exist and stay strictly Overworld
            try (InputStream is = cl.getResourceAsStream("data/necromancy/tags/worldgen/biome/ow_" + group + "_biomes.json")) {
                assertNotNull(is, "Missing biome tag for " + group);
                String txt = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                for (String bad : forbiddenDims) {
                    assertFalse(txt.contains(bad), "Biome tag ow_" + group + "_biomes leaked non-Overworld biome: " + bad);
                }
            }

            // 2. Structure & structure_set JSONs
            try (InputStream is = cl.getResourceAsStream("data/necromancy/worldgen/structure/ow_" + group + ".json")) {
                assertNotNull(is, "Missing structure JSON for " + group);
                JsonObject obj = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                assertEquals("minecraft:jigsaw", obj.get("type").getAsString());
                assertEquals("#necromancy:ow_" + group + "_biomes", obj.get("biomes").getAsString());
                assertEquals("beard_thin", obj.get("terrain_adaptation").getAsString());
            }
            try (InputStream is = cl.getResourceAsStream("data/necromancy/worldgen/structure_set/ow_" + group + ".json")) {
                assertNotNull(is, "Missing structure_set JSON for " + group);
                JsonObject obj = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(obj.has("placement"));
            }

            // 3. Template pool + every referenced .nbt file + palette block validation
            try (InputStream is = cl.getResourceAsStream("data/necromancy/worldgen/template_pool/ow_" + group + ".json")) {
                assertNotNull(is, "Missing template_pool JSON for " + group);
                JsonObject obj = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                JsonArray els = obj.getAsJsonArray("elements");
                assertTrue(els.size() > 0, "Template pool empty for " + group);
                for (JsonElement el : els) {
                    JsonObject elem = el.getAsJsonObject().getAsJsonObject("element");
                    String loc = elem.get("location").getAsString();
                    assertEquals("necromancy:overworld_biome_vibe", elem.get("processors").getAsString());
                    String nbtPath = "data/necromancy/structure/" + loc.replace("necromancy:", "") + ".nbt";
                    try (InputStream nbtIs = cl.getResourceAsStream(nbtPath)) {
                        assertNotNull(nbtIs, "Missing structure NBT: " + nbtPath);
                        var tag = net.minecraft.nbt.NbtIo.readCompressed(nbtIs, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                        assertEquals(3955, tag.getInt("DataVersion"), nbtPath + " DataVersion");
                        var palette = tag.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND);
                        assertTrue(palette.size() > 0, nbtPath + " has empty palette");
                        for (int i = 0; i < palette.size(); i++) {
                            var entry = palette.getCompound(i);
                            String bn = entry.getString("Name");
                            var rl = net.minecraft.resources.ResourceLocation.tryParse(bn);
                            assertNotNull(rl, nbtPath + " invalid block id: " + bn);
                            assertTrue(net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(rl),
                                    nbtPath + " unknown block: " + bn);
                            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(rl);
                            if (entry.contains("Properties", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                                var propsTag = entry.getCompound("Properties");
                                for (String key : propsTag.getAllKeys()) {
                                    var prop = block.getStateDefinition().getProperty(key);
                                    assertNotNull(prop, nbtPath + " invalid property '" + key + "' on " + bn);
                                    String val = propsTag.getString(key);
                                    assertTrue(prop.getValue(val).isPresent(),
                                            nbtPath + " invalid value '" + val + "' for '" + key + "' on " + bn);
                                }
                            }
                        }
                        // Also run Minecraft's real runtime StructureTemplate loader!
                        var tmpl = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
                        tmpl.load(net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), tag);
                        var blocks = tag.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
                        assertTrue(blocks.size() > 0, nbtPath + " has zero blocks");
                        totalTemplates++;
                    }
                }
            }
        }
        assertEquals(52, totalTemplates, "Expected all 52 curated Overworld schematic structures");
    }
}
