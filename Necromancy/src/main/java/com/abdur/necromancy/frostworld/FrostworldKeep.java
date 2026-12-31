package com.abdur.necromancy.frostworld;

import com.abdur.necromancy.NecromancyMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Keeps the frost biomes' own creatures when another mod takes the biomes over, as the ice maze does by clearing
 * every spawn list. That mod's sky, water and snowfall are left as it paints them. One copy of this notes the spawns before that happens and a
 * second puts back what went missing afterwards.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public record FrostworldKeep(boolean restore) implements BiomeModifier {
    public static final List<ResourceKey<Biome>> BIOMES = List.of(biome("frost_pastel"), biome("frost_sea"));

    private static final MapCodec<FrostworldKeep> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
            .group(Codec.BOOL.fieldOf("restore").forGetter(FrostworldKeep::restore))
            .apply(instance, FrostworldKeep::new));

    private static final Map<ResourceKey<Biome>, Map<MobCategory, List<SpawnerData>>> NOTED = new ConcurrentHashMap<>();

    private static ResourceKey<Biome> biome(String path) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, path));
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS,
                ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "frost_keep"), () -> CODEC);
    }

    @Override
    public void modify(Holder<Biome> holder, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.AFTER_EVERYTHING)
            return;
        ResourceKey<Biome> key = BIOMES.stream().filter(holder::is).findFirst().orElse(null);
        if (key == null)
            return;
        var spawns = builder.getMobSpawnSettings();
        if (!restore) {
            Map<MobCategory, List<SpawnerData>> now = new EnumMap<>(MobCategory.class);
            for (MobCategory category : MobCategory.values())
                now.put(category, new ArrayList<>(spawns.getSpawner(category)));
            NOTED.put(key, now);
            return;
        }
        Map<MobCategory, List<SpawnerData>> noted = NOTED.remove(key);
        if (noted != null)
            noted.forEach((category, list) -> {
                for (SpawnerData data : list)
                    if (spawns.getSpawner(category).stream().noneMatch(other -> other.type == data.type))
                        spawns.addSpawn(category, data);
            });
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return CODEC;
    }
}
