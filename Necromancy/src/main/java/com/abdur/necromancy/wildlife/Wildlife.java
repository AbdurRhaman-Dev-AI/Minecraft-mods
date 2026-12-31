package com.abdur.necromancy.wildlife;

import com.abdur.necromancy.NecromancyMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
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
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The small harmless life of the void realm: butterflies, fireflies and beetles. */
public final class Wildlife {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, NecromancyMod.MODID);

    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    public static final DeferredHolder<EntityType<?>, EntityType<VoidButterfly>> BUTTERFLY = ENTITIES.register("void_butterfly",
            () -> EntityType.Builder.of(VoidButterfly::new, MobCategory.AMBIENT).sized(.6f, .4f).eyeHeight(.2f)
                    .clientTrackingRange(8).build("void_butterfly"));
    public static final DeferredHolder<EntityType<?>, EntityType<VoidFirefly>> FIREFLY = ENTITIES.register("void_firefly",
            () -> EntityType.Builder.of(VoidFirefly::new, MobCategory.AMBIENT).sized(.4f, .35f).eyeHeight(.18f)
                    .clientTrackingRange(8).build("void_firefly"));
    public static final DeferredHolder<EntityType<?>, EntityType<VoidBeetle>> BEETLE = ENTITIES.register("void_beetle",
            () -> EntityType.Builder.of(VoidBeetle::new, MobCategory.AMBIENT).sized(.8f, .55f).eyeHeight(.3f)
                    .clientTrackingRange(8).build("void_beetle"));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VOID_DUST = particle("void_dust");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VOID_GLIMMER = particle("void_glimmer");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FIREFLY_SPARK = particle("firefly_spark");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BEETLE_MOTE = particle("beetle_mote");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AMBER_FLASH = particle("amber_flash");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GREEN_FLASH = particle("green_flash");

    static {
        egg("void_butterfly", BUTTERFLY, 0x3A1466, 0xC86BFF);
        egg("void_firefly", FIREFLY, 0x2E1F28, 0xFFA024);
        egg("void_beetle", BEETLE, 0x1E223A, 0x58F480);
    }

    private Wildlife() {
    }

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> particle(String name) {
        return PARTICLES.register("wildlife_" + name, () -> new SimpleParticleType(false));
    }

    private static void egg(String id, DeferredHolder<EntityType<?>, ? extends EntityType<? extends net.minecraft.world.entity.Mob>> type,
            int shell, int spots) {
        TAB_ITEMS.add(ITEMS.register(id + "_spawn_egg", () -> new DeferredSpawnEggItem(type, shell, spots, new Item.Properties())));
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        PARTICLES.register(bus);
        bus.addListener(Wildlife::attributes);
        bus.addListener(Wildlife::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(BUTTERFLY.get(), VoidButterfly.attributes().build());
        event.put(FIREFLY.get(), VoidFirefly.attributes().build());
        event.put(BEETLE.get(), VoidBeetle.attributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        event.register(BUTTERFLY.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, how, pos, random) -> VoidBug.maySpawn(type, level, pos, 8), RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(FIREFLY.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, how, pos, random) -> VoidBug.maySpawn(type, level, pos, 14), RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(BEETLE.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, how, pos, random) -> VoidBug.maySpawn(type, level, pos, 5), RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
