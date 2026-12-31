package com.abdur.necromancy.giants;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModGiants {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, "necromancy");
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, "necromancy");

    public static final DeferredHolder<EntityType<?>, EntityType<GiantCreature>> LEVIATHAN =
            creature("demon_leviathan", GiantCreature.Kind.LEVIATHAN, MobCategory.WATER_CREATURE, 4.8F, 4);
    public static final DeferredHolder<EntityType<?>, EntityType<GiantCreature>> JELLYKRAKEN =
            creature("void_jellykraken", GiantCreature.Kind.KRAKEN, MobCategory.WATER_CREATURE, 5, 6);
    public static final DeferredHolder<EntityType<?>, EntityType<GiantCreature>> PHOENIX =
            creature("hell_phoenix", GiantCreature.Kind.PHOENIX, MobCategory.CREATURE, 4, 3);
    public static final DeferredHolder<EntityType<?>, EntityType<GiantCreature>> JELLY =
            creature("giant_summoned_jelly", GiantCreature.Kind.JELLY, MobCategory.MISC, .8F, 1.1F);
    public static final List<DeferredHolder<EntityType<?>, EntityType<GiantCreature>>> CREATURES =
            List.of(LEVIATHAN, JELLYKRAKEN, PHOENIX, JELLY);
    public static final List<DeferredHolder<Item, Item>> SPAWN_EGGS = List.of(
            egg("demon_leviathan", LEVIATHAN, 0x101837, 0x26DFFF),
            egg("void_jellykraken", JELLYKRAKEN, 0x25114D, 0xC34AFF),
            egg("hell_phoenix", PHOENIX, 0x132E31, 0x49FA85));

    private static DeferredHolder<EntityType<?>, EntityType<GiantCreature>> creature(String id, GiantCreature.Kind kind,
            MobCategory category, float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.<GiantCreature>of(
                (type, level) -> new GiantCreature(type, level, kind), category)
                .sized(width, height).fireImmune().clientTrackingRange(12).build(id));
    }

    private static DeferredHolder<Item, Item> egg(String id, DeferredHolder<EntityType<?>, EntityType<GiantCreature>> type,
            int shell, int spots) {
        return ITEMS.register(id + "_spawn_egg", () -> new DeferredSpawnEggItem(type, shell, spots, new Item.Properties()));
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(ModGiants::attributes);
        bus.addListener(ModGiants::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(LEVIATHAN.get(), GiantCreature.attributes(GiantCreature.Kind.LEVIATHAN).build());
        event.put(JELLYKRAKEN.get(), GiantCreature.attributes(GiantCreature.Kind.KRAKEN).build());
        event.put(PHOENIX.get(), GiantCreature.attributes(GiantCreature.Kind.PHOENIX).build());
        event.put(JELLY.get(), GiantCreature.attributes(GiantCreature.Kind.JELLY).build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        for (var type : List.of(LEVIATHAN, JELLYKRAKEN)) {
            int depth = type == LEVIATHAN ? 5 : 7;
            event.register(type.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (entity, level, reason, pos, random) -> {
                        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
                        for (int y = 0; y < depth; y++)
                            if (!level.getFluidState(pos.above(y)).is(FluidTags.WATER)) return false;
                        return true;
                    }, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
        event.register(PHOENIX.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING,
                (type, level, reason, pos, random) -> {
                    for (int y = 0; y < 3; y++)
                        if (!level.getBlockState(pos.above(y)).isAir()) return false;
                    net.minecraft.core.BlockPos.MutableBlockPos probe = new net.minecraft.core.BlockPos.MutableBlockPos();
                    for (int i = 0; i < 24; i++) {
                        probe.set(pos.getX() + random.nextInt(19) - 9,
                                pos.getY() + random.nextInt(10) - 8,
                                pos.getZ() + random.nextInt(19) - 9);
                        if (level.getBlockState(probe).is(BlockTags.LOGS)) return true;
                    }
                    return false;
                }, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private ModGiants() {}
}
