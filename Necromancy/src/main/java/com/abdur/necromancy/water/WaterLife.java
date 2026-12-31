package com.abdur.necromancy.water;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The swimming creatures of the frost realm. Their spawns are added by the biome modifier {@code water_spawns}. */
public final class WaterLife {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<AbyssalFish>> ABYSSAL_FISH = ENTITIES.register("abyssal_fish",
            () -> EntityType.Builder.of(AbyssalFish::new, MobCategory.WATER_AMBIENT).sized(.8f, .7f).eyeHeight(.4f)
                    .clientTrackingRange(8).build("abyssal_fish"));
    public static final DeferredHolder<EntityType<?>, EntityType<AbyssalLanternfish>> LANTERNFISH = ENTITIES.register("abyssal_lanternfish",
            () -> EntityType.Builder.of(AbyssalLanternfish::new, MobCategory.WATER_CREATURE).sized(2.2f, 1.9f).eyeHeight(1.2f)
                    .clientTrackingRange(10).build("abyssal_lanternfish"));

    public static final DeferredItem<Item> FISH_EGG = ITEMS.register("abyssal_fish_spawn_egg",
            () -> new DeferredSpawnEggItem(ABYSSAL_FISH, 0x101a45, 0x3fe0ff, new Item.Properties()));
    public static final DeferredItem<Item> LANTERNFISH_EGG = ITEMS.register("abyssal_lanternfish_spawn_egg",
            () -> new DeferredSpawnEggItem(LANTERNFISH, 0x140c2c, 0xffb04a, new Item.Properties()));

    public static final DeferredBlock<LanternGlowBlock> GLOW = BLOCKS.register("abyss_glow",
            () -> new LanternGlowBlock(BlockBehaviour.Properties.of().replaceable().noCollission().noLootTable()
                    .strength(100).pushReaction(PushReaction.DESTROY).lightLevel(state -> 13)));

    private WaterLife() {
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener(WaterLife::attributes);
        bus.addListener(WaterLife::placements);
        bus.addListener(WaterLife::creativeTab);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ABYSSAL_FISH.get(), AbyssalFish.attributes().build());
        event.put(LANTERNFISH.get(), AbyssalLanternfish.attributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        event.register(ABYSSAL_FISH.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, WaterLife::underwater,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(LANTERNFISH.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, WaterLife::deepWater,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private static boolean water(ServerLevelAccessor level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    private static <T extends AbyssSwimmer> boolean underwater(EntityType<T> type, ServerLevelAccessor level, MobSpawnType how, BlockPos pos,
            RandomSource random) {
        return water(level, pos) && water(level, pos.below());
    }

    /** Well under the surface with room around: ocean trenches, deep lakes and flooded caves. */
    private static <T extends AbyssSwimmer> boolean deepWater(EntityType<T> type, ServerLevelAccessor level, MobSpawnType how, BlockPos pos,
            RandomSource random) {
        return pos.getY() <= level.getLevel().getSeaLevel() - 3 && water(level, pos.below()) && water(level, pos)
                && water(level, pos.above()) && water(level, pos.above(2));
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(FISH_EGG.get());
            event.accept(LANTERNFISH_EGG.get());
        }
    }
}
