package com.abdur.necromancy.wolf;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Demon Wolf: a great hellfire wolf of the Demon Realm that can be won over with Demon Bones. */
public final class ModWolf {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<DemonWolf>> DEMON_WOLF = ENTITIES.register("demon_wolf",
            () -> EntityType.Builder.<DemonWolf>of(DemonWolf::new, MobCategory.CREATURE)
                    .sized(3, 2).eyeHeight(1.9f).fireImmune().clientTrackingRange(10).build("demon_wolf"));

    public static final DeferredItem<Item> DEMON_BONE = ITEMS.register("demon_bone",
            () -> new Item(new Item.Properties().fireResistant()));
    public static final DeferredItem<Item> DEMON_WOLF_ARMOR = ITEMS.register("demon_wolf_armor",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> DEMON_WOLF_EGG = ITEMS.register("demon_wolf_spawn_egg",
            () -> new DeferredSpawnEggItem(DEMON_WOLF, 0x17101F, 0xC0122E, new Item.Properties()));

    private ModWolf() {
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(DEMON_WOLF.get(), DemonWolf.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(DEMON_WOLF.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, DemonWolf::maySpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        NeoForge.EVENT_BUS.addListener(ModWolf::demonBones);
    }

    /** The demons of the realm carry the bones the wolves are fond of. */
    private static void demonBones(LivingDropsEvent event) {
        var dead = event.getEntity();
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType());
        if (dead.level().isClientSide || !id.getNamespace().equals(NecromancyMod.MODID))
            return;
        int count = switch (id.getPath()) {
            case "demon_golem" -> 1 + dead.getRandom().nextInt(3);
            case "demon_soldier" -> dead.getRandom().nextInt(100) < 35 ? 1 : 0;
            case "demon_spirit" -> dead.getRandom().nextInt(100) < 25 ? 1 : 0;
            default -> 0;
        };
        if (count > 0)
            event.getDrops().add(new ItemEntity(dead.level(), dead.getX(), dead.getY(), dead.getZ(),
                    new ItemStack(DEMON_BONE.get(), count)));
    }
}
