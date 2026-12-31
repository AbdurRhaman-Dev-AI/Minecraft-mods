package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.mobs.CreatureKind;
import com.abdur.necromancy.mobs.CreatureKind.Temper;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.people.VillagerKind;
import com.abdur.necromancy.people.VillagerKind.Trade;
import com.abdur.necromancy.people.VillagerMaps;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.Village;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The creatures and the village of the Frost Pastel Realm. */
public final class ModFrost {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NecromancyMod.MODID);

    public static final List<CreatureKind> KINDS = new ArrayList<>();
    public static final List<DeferredHolder<EntityType<?>, EntityType<RealmCreature>>> CREATURES = new ArrayList<>();
    public static final List<VillagerKind> FOLK = new ArrayList<>();
    public static final List<DeferredHolder<EntityType<?>, EntityType<RealmVillager>>> VILLAGERS = new ArrayList<>();
    public static final List<DeferredItem<Item>> SPAWN_EGGS = new ArrayList<>();

    // ------------------------------------------------------------------ creatures

    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> FROST_PALES = creature(
            new CreatureKind("frost_pales", 26, 5, .3, 1.8f, 2.6f, Temper.HOSTILE, false,
                    () -> new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60), null,
                    () -> List.of(new ItemStack(Items.ICE, 2), new ItemStack(Items.QUARTZ, 2))),
            MobCategory.MONSTER, 0x9FD8FF, 0x3A2A70);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> FROST_WISP = creature(
            new CreatureKind("frost_wisp", 16, 4, .28, 1.2f, 1.8f, Temper.HOSTILE, true,
                    () -> new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1), null,
                    () -> List.of(new ItemStack(Items.SNOWBALL, 6), new ItemStack(Items.AMETHYST_SHARD, 1))),
            MobCategory.MONSTER, 0xC8F4FF, 0x6F8CFF);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> FROST_GOLEM = creature(
            new CreatureKind("frost_golem", 60, 9, .22, 2.6f, 3.8f, Temper.HOSTILE, false,
                    () -> new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100), null,
                    () -> List.of(new ItemStack(Items.PACKED_ICE, 6), new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.DIAMOND, 1))),
            MobCategory.MONSTER, 0x7A93B8, 0xBFE8FF);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> ICE_DEER = creature(
            new CreatureKind("ice_deer", 24, 4, .3, 1.6f, 2.6f, Temper.PEACEFUL, false, null,
                    () -> new MobEffectInstance(MobEffects.REGENERATION, 60),
                    () -> List.of(new ItemStack(Items.MUTTON, 3), new ItemStack(Items.LEATHER, 2))),
            MobCategory.CREATURE, 0xDDEBFF, 0x7FB8E8);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> SNOW_SPIRIT = creature(
            new CreatureKind("snow_spirit", 22, 5, .24, 1.2f, 2.6f, Temper.WARY, false,
                    () -> new MobEffectInstance(MobEffects.BLINDNESS, 40), null,
                    () -> List.of(new ItemStack(Items.SNOW_BLOCK, 3), new ItemStack(Items.PHANTOM_MEMBRANE, 1))),
            MobCategory.CREATURE, 0xEAF2FF, 0x8A7FD0);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> FROST_CACEL = creature(
            new CreatureKind("frost_cacel", 40, 7, .34, 1.6f, 2.2f, Temper.GUARDIAN, false,
                    () -> new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60),
                    () -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60),
                    () -> List.of()),
            MobCategory.CREATURE, 0xB8F0FF, 0x4FA8D8);

    // ------------------------------------------------------------------ village people

    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> SMITH = villager(new VillagerKind("frost_smith", () -> List.of(
            trade(Items.EMERALD, 6, Items.DIAMOND_PICKAXE, 1, 2),
            trade(Items.EMERALD, 8, Items.DIAMOND_SWORD, 1, 2),
            trade(Items.EMERALD, 3, ModPrep.RAW_EMBER.get(), 2, 6),
            trade(Items.PACKED_ICE, 24, Items.EMERALD, 1, 8),
            trade(Items.IRON_INGOT, 4, Items.EMERALD, 1, 12),
            trade(Items.EMERALD, 5, ModPrep.FROST_CRYSTAL.get(), 2, 6)), VillagerMaps.Chart.CRYSTAL), 0x3D5A8A, 0x8A4A3A);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> HERBALIST = villager(new VillagerKind("frost_herbalist", () -> List.of(
            // What the road ahead needs: the Demon General fights with fire and a blade
            brewed(10, ModPrep.CINDER_WARD_POTION, 6),
            brewed(9, ModPrep.MENDING_POTION, 6),
            brewed(9, ModPrep.WARBANE_POTION, 4),
            brewed(6, ModPrep.WARMTH_POTION, 4),
            trade(Items.EMERALD, 2, Items.GOLDEN_CARROT, 6, 8),
            trade(Items.EMERALD, 5, Items.GOLDEN_APPLE, 1, 4),
            trade(Items.SNOWBALL, 16, Items.EMERALD, 1, 8),
            trade(Items.AMETHYST_SHARD, 4, Items.EMERALD, 1, 12),
            trade(Items.EMERALD, 1, Items.SWEET_BERRIES, 8, 16))), 0x6C4F9C, 0x4F9A6A);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> ELDER = villager(new VillagerKind("frost_elder", () -> List.of(
            trade(Items.EMERALD, 12, Items.ENDER_PEARL, 4, 2),
            trade(Items.EMERALD, 24, Items.TOTEM_OF_UNDYING, 1, 1),
            brewed(8, ModPrep.SUNDERING_POTION, 4),
            trade(Items.QUARTZ, 8, Items.EMERALD, 1, 8),
            trade(Items.EMERALD, 3, Items.EXPERIENCE_BOTTLE, 6, 8)), VillagerMaps.Chart.CRYPT), 0xDFE8F7, 0x5B8FD6);

    private ModFrost() {
    }

    // ------------------------------------------------------------------ the village

    public static Village.Plan village() {
        return new Village.Plan(
                Blocks.CALCITE.defaultBlockState(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), Blocks.PURPUR_STAIRS.defaultBlockState(),
                Blocks.PURPUR_BLOCK.defaultBlockState(), Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.POLISHED_DIORITE.defaultBlockState(),
                Blocks.PACKED_ICE.defaultBlockState(), Blocks.LIGHT_BLUE_STAINED_GLASS_PANE.defaultBlockState(),
                Blocks.SPRUCE_DOOR.defaultBlockState(), Blocks.LIGHT_BLUE_BED.defaultBlockState(), Blocks.SPRUCE_FENCE.defaultBlockState(),
                Blocks.SEA_LANTERN.defaultBlockState(),
                List.of(new Village.Home(SMITH, Blocks.SMITHING_TABLE.defaultBlockState()),
                        new Village.Home(HERBALIST, Blocks.BREWING_STAND.defaultBlockState()),
                        new Village.Home(ELDER, Blocks.LECTERN.defaultBlockState())),
                ModFrost::villageExtras);
    }

    /** What only the Frost village has: the aurora crystal on the square, a deer pen and two sleeping statues of ice. */
    private static void villageExtras(Brush brush, int floor) {
        BlockState packed = Blocks.PACKED_ICE.defaultBlockState(), blue = Blocks.BLUE_ICE.defaultBlockState(),
                crystal = Blocks.AMETHYST_BLOCK.defaultBlockState(), lamp = Blocks.SEA_LANTERN.defaultBlockState();
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                if (Math.abs(x) + Math.abs(z) <= 3)
                    brush.set(x, floor + 1, z, Math.abs(x) + Math.abs(z) == 3 ? packed : blue);
        for (int up = 2; up <= 7; up++)
            brush.set(0, floor + up, 0, up % 2 == 0 ? crystal : blue);
        brush.set(0, floor + 8, 0, lamp);
        for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            brush.set(side[0], floor + 2, side[1], packed);
            brush.set(side[0], floor + 3, side[1], Blocks.AMETHYST_CLUSTER.defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.UP));
        }
        // Deer pen, south-east
        for (int x = 9; x <= 19; x++)
            for (int z = 9; z <= 19; z++)
                if ((x == 9 || x == 19 || z == 9 || z == 19) && x * x + z * z <= 26 * 26) {
                    boolean gate = x == 9 && z >= 12 && z <= 13;
                    if (!gate)
                        brush.set(x, floor + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                }
        for (int i = 0; i < 3; i++) {
            var deer = ICE_DEER.get().create(brush.level());
            if (deer == null)
                continue;
            var spot = brush.at(12 + i * 2, floor + 1, 13 + i);
            deer.moveTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5, 0, 0);
            deer.finalizeSpawn(brush.level(), brush.level().getCurrentDifficultyAt(spot), MobSpawnType.STRUCTURE, null);
            deer.setPersistenceRequired();
            brush.level().addFreshEntity(deer);
        }
        // Statues of the queen's guard beside the way in
        for (int x : new int[] {-7, 7}) {
            brush.fill(x, x, floor + 1, floor + 3, 19, 19, packed);
            brush.fill(x - 1, x + 1, floor + 3, floor + 3, 19, 19, blue);
            brush.set(x, floor + 4, 19, lamp);
        }
    }

    // ------------------------------------------------------------------ registration

    /** A potion for emeralds; thrown ones are splash potions. */
    static Trade brewed(int emeralds, DeferredHolder<Potion, Potion> potion, int uses) {
        ItemStack bottle = PotionContents.createItemStack(potion == ModPrep.SUNDERING_POTION ? Items.SPLASH_POTION : Items.POTION, potion);
        return new Trade(new ItemCost(Items.EMERALD, emeralds), bottle, uses);
    }

    static Trade trade(ItemLike pay, int count, ItemLike sold, int amount, int uses) {
        return new Trade(new ItemCost(pay, count), new ItemStack(sold, amount), uses);
    }

    static DeferredHolder<EntityType<?>, EntityType<RealmCreature>> creature(CreatureKind kind, MobCategory category, int shell, int spots) {
        var type = ENTITIES.register(kind.id(), () -> {
            EntityType<RealmCreature> built = EntityType.Builder.<RealmCreature>of(RealmCreature::new, category)
                    .sized(kind.width(), kind.height()).fireImmune().immuneTo(Blocks.POWDER_SNOW).clientTrackingRange(10).build(kind.id());
            RealmCreature.define(built, kind);
            return built;
        });
        KINDS.add(kind);
        CREATURES.add(type);
        SPAWN_EGGS.add(ITEMS.register(kind.id() + "_spawn_egg", () -> new DeferredSpawnEggItem(type, shell, spots, new Item.Properties())));
        for (String what : new String[] {"idle", "attack", "hurt", "death"})
            sound(kind.id() + "_" + what);
        return type;
    }

    static DeferredHolder<EntityType<?>, EntityType<RealmVillager>> villager(VillagerKind kind, int shell, int spots) {
        var type = ENTITIES.register(kind.id(), () -> {
            EntityType<RealmVillager> built = EntityType.Builder.<RealmVillager>of(RealmVillager::new, MobCategory.MISC)
                    .sized(.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build(kind.id());
            RealmVillager.define(built, kind);
            return built;
        });
        FOLK.add(kind);
        VILLAGERS.add(type);
        SPAWN_EGGS.add(ITEMS.register(kind.id() + "_spawn_egg", () -> new DeferredSpawnEggItem(type, shell, spots, new Item.Properties())));
        return type;
    }

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name)));
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener(ModFrost::attributes);
        bus.addListener(ModFrost::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        for (int i = 0; i < CREATURES.size(); i++)
            event.put(CREATURES.get(i).get(), RealmCreature.attributes(KINDS.get(i)).build());
        for (var villager : VILLAGERS)
            event.put(villager.get(), RealmVillager.attributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        for (var creature : CREATURES)
            event.register(creature.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, RealmCreature::maySpawn,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
