package com.abdur.necromancy.gametest;

import com.abdur.necromancy.frostworld.FrostShipbreaker;
import com.abdur.necromancy.frostworld.FrostworldKeep;
import com.abdur.necromancy.frostworld.FrostworldStrength;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.registry.ModBosses;
import com.abdur.necromancy.registry.ModFrost;
import com.abdur.necromancy.registry.ModRealm;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The frost realm's stronger creatures and its land and sea biomes. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class FrostworldTests {
    @GameTest(template = "empty", batch = "frostworld")
    public static void frostCreaturesAreTwiceAsStrong(GameTestHelper helper) {
        RealmCreature golem = helper.spawn(ModFrost.FROST_GOLEM.get(), new BlockPos(2, 2, 2));
        double health = golem.getAttributeBaseValue(Attributes.MAX_HEALTH);
        double damage = golem.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
        helper.assertTrue(golem.getMaxHealth() == health * 2 && golem.getHealth() == golem.getMaxHealth(), "Health not doubled");
        helper.assertTrue(golem.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage * 2, "Damage not doubled");
        golem.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "frostworld")
    public static void theQueenKeepsHerStrength(GameTestHelper helper) {
        var queen = helper.spawn(ModBosses.FROST_QUEEN.get(), new BlockPos(2, 2, 2));
        var health = queen.getAttribute(Attributes.MAX_HEALTH);
        helper.assertFalse(health.hasModifier(FrostworldStrength.ID), "The boss was strengthened");
        queen.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "frostworld")
    public static void bothFrostBiomesHaveTheirCreatures(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (var key : FrostworldKeep.BIOMES) {
            var spawns = biomes.getOrThrow(key).getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
            helper.assertTrue(spawns.stream().anyMatch(s -> s.type == ModFrost.FROST_PALES.get()), key.location() + " is empty");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "frostworld")
    public static void frostDimensionHasDayAndNightCycle(GameTestHelper helper) {
        var dimTypes = helper.getLevel().registryAccess().registryOrThrow(Registries.DIMENSION_TYPE);
        var frostType = dimTypes.getOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE,
                ResourceLocation.fromNamespaceAndPath("necromancy", "frost_realm")));
        helper.assertTrue(frostType.fixedTime().isEmpty(), "Frost realm must not have fixed_time");
        helper.assertTrue(frostType.hasSkyLight(), "Frost realm must have skylight");
        helper.assertTrue(frostType.natural(), "Frost realm must be natural");
        helper.assertTrue(frostType.bedWorks(), "Beds must work in the Frost realm");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "frostworld")
    public static void shipbreakerSpawnsOneOrTwoTimesPerNightOnly(GameTestHelper helper) {
        FrostShipbreaker.Scheduler scheduler = new FrostShipbreaker.Scheduler();
        RandomSource random = RandomSource.create(12345L);
        boolean sawOne = false;
        boolean sawTwo = false;
        for (int day = 0; day < 20; day++) {
            long base = day * FrostShipbreaker.Scheduler.DAY_LENGTH;
            int nightCount = 0;
            long prevTrigger = -1;
            for (int t = 0; t < FrostShipbreaker.Scheduler.DAY_LENGTH; t += 20) {
                if (scheduler.poll(base + t, random)) {
                    helper.assertTrue(t >= FrostShipbreaker.Scheduler.NIGHT_START && t < FrostShipbreaker.Scheduler.NIGHT_END,
                            "Shipbreaker triggered outside night at tick " + t + " (day " + day + ")");
                    if (prevTrigger >= 0) {
                        helper.assertTrue(t - prevTrigger >= FrostShipbreaker.Scheduler.MIN_GAP,
                                "Shipbreaker gap too small: " + (t - prevTrigger) + " ticks (day " + day + ")");
                    }
                    prevTrigger = t;
                    nightCount++;
                }
            }
            helper.assertTrue(nightCount == 1 || nightCount == 2,
                    "Expected 1 or 2 Shipbreaker triggers on night " + day + ", got " + nightCount);
            if (nightCount == 1) sawOne = true;
            if (nightCount == 2) sawTwo = true;
        }
        helper.assertTrue(sawOne && sawTwo, "Expected both 1-spawn and 2-spawn nights over 20 days");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "frostworld")
    public static void shipbreakerIsRestrictedToFrostRealmOnly(GameTestHelper helper) {
        helper.assertFalse(FrostShipbreaker.isShipbreakerAllowed(helper.getLevel()),
                "Shipbreaker must NOT be allowed in the Overworld");
        helper.assertFalse(FrostShipbreaker.isShipbreakerAllowed(null),
                "Shipbreaker must NOT be allowed for null level");
        var frostLevel = helper.getLevel().getServer().getLevel(ModRealm.FROST_REALM);
        if (frostLevel != null) {
            helper.assertTrue(FrostShipbreaker.isShipbreakerAllowed(frostLevel),
                    "Shipbreaker MUST be allowed in necromancy:frost_realm");
        }
        try (InputStream is = FrostShipbreaker.class.getClassLoader()
                .getResourceAsStream("data/aquamirae/tags/worldgen/biome/spawns_shipbreaker.json")) {
            helper.assertTrue(is != null, "Missing spawns_shipbreaker.json override tag");
            String json = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            helper.assertTrue(json.contains("\"replace\": true"), "spawns_shipbreaker must replace Aquamirae default");
            helper.assertTrue(json.contains("necromancy:frost_pastel") && json.contains("necromancy:frost_sea"),
                    "spawns_shipbreaker must include both Frost Realm biomes");
            helper.assertFalse(json.contains("deep_frozen_ocean") || json.contains("deep_cold_ocean")
                    || json.contains("#aquamirae:ice_maze"),
                    "spawns_shipbreaker must exclude Overworld ocean/ice_maze biomes");
        } catch (Exception ex) {
            helper.fail("Failed reading spawns_shipbreaker.json: " + ex.getMessage());
            return;
        }
        helper.succeed();
    }
}
