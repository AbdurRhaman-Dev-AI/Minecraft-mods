package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.TempBlock;
import com.abdur.necromancy.boss.VoidLeviathan;
import com.abdur.necromancy.item.BossTrophyItem;
import com.abdur.necromancy.mobs.CreatureKind;
import com.abdur.necromancy.mobs.CreatureKind.Temper;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.mobs.VoidCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.people.VillagerKind.Trade;
import com.abdur.necromancy.people.VoidVillager;
import com.abdur.necromancy.people.VoidVillager.Chart;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.RealmPortalBlock;
import com.abdur.necromancy.realm.SerpentAltarBlock;
import com.abdur.necromancy.realm.ThroneBlock;
import com.abdur.necromancy.realm.Village;
import com.abdur.necromancy.realm.VoidArena;
import com.abdur.necromancy.realm.VoidBeaconBlock;
import com.abdur.necromancy.realm.VoidPlaces;
import com.abdur.necromancy.realm.VoidPortalBlock;
import com.abdur.necromancy.realm.VoidRescue;
import com.abdur.necromancy.realm.VoidSites;
import com.abdur.necromancy.realm.VoidThroneBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Act IV, the end of the story: the void realm, its villages, places and creatures, and three arenas taken in order.
 * The Red Leviathan waits under the ground, the Golden one in the sky and the Void Leviathan in the great court. Each
 * win is saved with the world, gives the key to the next, and gives something that helps against the last.
 */
public final class ModVoid {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NecromancyMod.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, NecromancyMod.MODID);
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, NecromancyMod.MODID);

    /**
     * The portal gate, in one place so that it is easy to change: the first of these items that the mod has opens the
     * way (the drop of the act before, then of the acts before that; the Frost Queen's crown when there is neither).
     */
    private static final String[] GATES = {"heart_of_nature", "infernal_katana"};

    public static final ResourceKey<Level> VOID_REALM = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "void_realm"));

    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    // ------------------------------------------------------------------ blocks

    public static final DeferredBlock<RealmPortalBlock> PORTAL = BLOCKS.register("void_portal",
            () -> new VoidPortalBlock(() -> ModVoid.ACT, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).sound(SoundType.GLASS)
                    .strength(-1).noCollission().noLootTable().lightLevel(state -> 11).pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<ThroneBlock> ALTAR = block("void_throne",
            () -> new VoidThroneBlock(() -> ModVoid.ACT, altarProperties()));
    public static final DeferredBlock<SerpentAltarBlock> SERPENT_ALTAR = block("serpent_altar",
            () -> new SerpentAltarBlock(altarProperties()));
    public static final DeferredBlock<VoidBeaconBlock> BEACON = block("void_beacon",
            () -> new VoidBeaconBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.STONE)
                    .strength(-1, 3600000).noLootTable().lightLevel(state -> 3 + state.getValue(VoidBeaconBlock.CHARGE))
                    .pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<Block> VOID_ORE = block("void_ore",
            () -> new DropExperienceBlock(UniformInt.of(3, 9), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE)
                    .sound(SoundType.DEEPSLATE).strength(4, 3).requiresCorrectToolForDrops().lightLevel(state -> 5)));
    public static final DeferredBlock<Block> TURF = block("void_turf",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).sound(SoundType.NYLIUM).strength(.8f)));
    public static final DeferredBlock<Block> CRYSTAL_BLOCK = block("void_crystal_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_MAGENTA).sound(SoundType.AMETHYST).strength(2, 6)
                    .requiresCorrectToolForDrops().lightLevel(state -> 11)));
    public static final DeferredBlock<Block> VOID_LEAVES = block("void_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(MapColor.COLOR_PURPLE).lightLevel(state -> 6)));
    /** A glowing flower of the void, gathered for light, trade and the beacons' crystals. */
    public static final DeferredBlock<Block> VOID_BLOOM = block("void_bloom",
            () -> new FlowerBlock(MobEffects.NIGHT_VISION, 5, BlockBehaviour.Properties.ofFullCopy(Blocks.ALLIUM).lightLevel(state -> 7)));
    public static final DeferredBlock<TempBlock> SPIKES = temp("boss_void_spikes", SoundType.AMETHYST);

    // ------------------------------------------------------------------ items

    public static final DeferredItem<Item> VOID_CRYSTAL = item("void_crystal", new Item.Properties());
    public static final DeferredItem<Item> SEAL_SHARD = item("seal_shard", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> ANCHOR_SEAL = item("seal_of_anchoring",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> GOLDEN_CHARM = item("golden_charm",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> VOID_CORE = track(ITEMS.register("void_core", () -> new BossTrophyItem("void_core")));
    public static final DeferredItem<Item> GOLDEN_SCALE = item("golden_scale", new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<Item> RED_SCALE = item("red_scale", new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<Item> LEVIATHAN_SHARD = item("leviathan_shard", new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());
    /** The key to the great court. */
    public static final DeferredItem<Item> GOLDEN_ESSENCE = item("golden_essence", new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    /** The key to the sky. */
    public static final DeferredItem<Item> BLOOD_ESSENCE = item("blood_essence", new Item.Properties().rarity(Rarity.EPIC).fireResistant());

    // ------------------------------------------------------------------ effects and potions

    /** A Leviathan under it cannot knit itself back together. */
    public static final DeferredHolder<MobEffect, MobEffect> STILLNESS = EFFECTS.register("stillness",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x8FE8FF) {
            });
    public static final DeferredHolder<Potion, Potion> STILLNESS_POTION = POTIONS.register("stillness",
            () -> new Potion("stillness", new MobEffectInstance(STILLNESS, 1200)));

    // ------------------------------------------------------------------ the boss

    public static final DeferredHolder<EntityType<?>, EntityType<VoidLeviathan>> LEVIATHAN = ENTITIES.register("void_leviathan",
            () -> EntityType.Builder.of(VoidLeviathan::new, MobCategory.MONSTER).sized(8, 18).eyeHeight(17).fireImmune()
                    .clientTrackingRange(12).updateInterval(1).build("void_leviathan"));

    // ------------------------------------------------------------------ sounds

    private static final String[] TIERS = {"basic", "medium", "hard"};

    static {
        for (String tier : TIERS)
            for (String what : new String[] {"attack", "cast", "death", "hurt", "idle", "roar"})
                sound("void_leviathan_" + tier + "_" + what);
        for (String what : new String[] {"shot", "step", "strike", "ultimate", "zone"})
            sound("void_leviathan_" + what);
    }

    /** Background music of level 1, 2 and 3. */
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> MUSIC = List.of(
            sound("music_void_leviathan_1"), sound("music_void_leviathan_2"), sound("music_void_leviathan_3"));

    // ------------------------------------------------------------------ creatures

    public static final List<CreatureKind> KINDS = new ArrayList<>();
    public static final List<DeferredHolder<EntityType<?>, EntityType<RealmCreature>>> CREATURES = new ArrayList<>();
    public static final List<DeferredHolder<EntityType<?>, EntityType<RealmVillager>>> VILLAGERS = new ArrayList<>();

    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> RIFT_STALKER = creature(
            new CreatureKind("rift_stalker", 40, 8, .31, 1.8f, 1.9f, Temper.HOSTILE, false,
                    () -> new MobEffectInstance(MobEffects.WEAKNESS, 80), null,
                    () -> List.of(new ItemStack(Items.ENDER_PEARL), new ItemStack(VOID_CRYSTAL.get()), new ItemStack(Items.LEATHER, 2))),
            MobCategory.MONSTER, 0x2A1C46, 0xFF5CF0);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> VOID_JELLY = creature(
            new CreatureKind("void_jelly", 28, 6, .24, 1.3f, 2.1f, Temper.HOSTILE, true,
                    () -> new MobEffectInstance(MobEffects.LEVITATION, 30), null,
                    () -> List.of(new ItemStack(Items.PHANTOM_MEMBRANE, 2), new ItemStack(Items.GLOWSTONE_DUST, 3), new ItemStack(VOID_CRYSTAL.get()))),
            MobCategory.MONSTER, 0x5A2C96, 0x7CF0FF);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> SHARD_SENTINEL = creature(
            new CreatureKind("shard_sentinel", 70, 10, .22, 2.3f, 3.2f, Temper.HOSTILE, false,
                    () -> new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), null,
                    () -> List.of(new ItemStack(VOID_CRYSTAL.get(), 3), new ItemStack(Items.DIAMOND, 2), new ItemStack(Items.OBSIDIAN, 4))),
            MobCategory.MONSTER, 0x2F2A44, 0xA066FF);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> STAR_MOTH = creature(
            new CreatureKind("star_moth", 18, 3, .28, 1.4f, 1.3f, Temper.PEACEFUL, true, null,
                    () -> new MobEffectInstance(MobEffects.SLOW_FALLING, 80),
                    () -> List.of(new ItemStack(Items.STRING, 3), new ItemStack(Items.GLOWSTONE_DUST, 2))),
            MobCategory.CREATURE, 0xCFC6F0, 0x8FF4FF);
    /** The mini-boss of the sky arena. Never appears by itself. */
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> GOLDEN_LEVIATHAN = creature(
            new CreatureKind("golden_leviathan", 450, 10, .3, 4.5f, 9, Temper.HOSTILE, false, null, null,
                    () -> List.of(new ItemStack(GOLDEN_ESSENCE.get()), new ItemStack(GOLDEN_SCALE.get(), 6),
                            new ItemStack(LEVIATHAN_SHARD.get(), 2))),
            MobCategory.MONSTER, 0xF2B81E, 0xF4EAD0);
    /** The mini-boss of the underground arena. */
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> RED_LEVIATHAN = creature(
            new CreatureKind("red_leviathan", 350, 9, .3, 4.5f, 9, Temper.HOSTILE, false, null, null,
                    () -> List.of(new ItemStack(BLOOD_ESSENCE.get()), new ItemStack(RED_SCALE.get(), 6),
                            new ItemStack(LEVIATHAN_SHARD.get(), 2))),
            MobCategory.MONSTER, 0xB3122A, 0x2A0712);

    // ------------------------------------------------------------------ village people

    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> NAVIGATOR = villager("void_navigator",
            () -> List.of(trade(Items.EMERALD, 3, Items.ENDER_PEARL, 2, 6), trade(Items.EMERALD, 4, Items.EXPERIENCE_BOTTLE, 6, 8),
                    trade(Items.PAPER, 24, Items.EMERALD, 1, 8)),
            List.of(Chart.RED_ARENA, Chart.SKY_ARENA, Chart.VOID_ARENA, Chart.BEACON_WEST, Chart.BEACON_EAST, Chart.BEACON_SOUTH,
                    Chart.CRYSTAL_HOLLOW, Chart.MOONBLOOM_TERRACES, Chart.ASTRAL_MARKET, Chart.RUIN_FAR, Chart.STAR_CRATER),
            0x1F2A5A, 0x7FE8FF);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> ALCHEMIST = villager("void_alchemist",
            () -> List.of(potion(6, Items.POTION, Potions.LONG_SLOW_FALLING, 6), potion(8, Items.POTION, ModPrep.MENDING_POTION, 6),
                    potion(7, Items.POTION, Potions.LONG_FIRE_RESISTANCE, 4), potion(4, Items.POTION, Potions.LONG_NIGHT_VISION, 4),
                    trade(Items.PHANTOM_MEMBRANE, 4, Items.EMERALD, 2, 8)),
            List.of(Chart.RUIN_NORTH), 0x4A1F66, 0xD05CFF);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> QUARRIER = villager("void_quarrier",
            () -> List.of(trade(Items.EMERALD, 5, VOID_CRYSTAL.get(), 2, 6), trade(Items.EMERALD, 8, VOID_ORE.get(), 1, 4),
                    trade(Items.EMERALD, 2, Items.END_STONE_BRICKS, 16, 8), trade(Items.EMERALD, 5, Items.CRYING_OBSIDIAN, 4, 8),
                    trade(Items.EMERALD, 6, Items.DIAMOND_PICKAXE, 1, 2), trade(Items.DIAMOND, 1, Items.EMERALD, 3, 8)),
            List.of(Chart.SEAM, Chart.GEODE_WEST, Chart.GEODE_EAST), 0x3C3A46, 0xFFB45C);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> GARDENER = villager("void_gardener",
            () -> List.of(trade(Items.EMERALD, 2, VOID_BLOOM.get(), 4, 8), trade(VOID_BLOOM.get(), 8, Items.EMERALD, 1, 8),
                    trade(Items.EMERALD, 3, Items.GOLDEN_CARROT, 8, 8), trade(Items.EMERALD, 2, Items.CHORUS_FRUIT, 8, 8),
                    trade(Items.EMERALD, 6, Items.GOLDEN_APPLE, 1, 4), trade(Items.EMERALD, 2, Items.BREAD, 8, 12)),
            List.of(), 0x1F5A52, 0xC8F0C0);

    // ------------------------------------------------------------------ the act

    public static final Act ACT = Act.register(new Act("void", VOID_REALM, () -> PORTAL.get(),
            state -> state.is(Blocks.END_STONE_BRICKS), state -> state.is(Blocks.CRYING_OBSIDIAN), state -> state.is(Blocks.PURPUR_PILLAR),
            () -> gate(), VoidArena.ARENA, VoidArena.THRONE, () -> LEVIATHAN.get(), () -> village()));

    private ModVoid() {
    }

    public static Item gate() {
        for (String name : GATES) {
            var found = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name));
            if (found.isPresent())
                return found.get();
        }
        return ModBosses.ETERNAL_FROST_CROWN.get();
    }

    /** Lantern Haven, the first village: the one on the way from the portal. */
    public static Village.Plan village() {
        return new Village.Plan(
                Blocks.END_STONE_BRICKS.defaultBlockState(), Blocks.PURPUR_PILLAR.defaultBlockState(), Blocks.PURPUR_STAIRS.defaultBlockState(),
                Blocks.PURPUR_BLOCK.defaultBlockState(), Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
                Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(),
                Blocks.PURPLE_STAINED_GLASS_PANE.defaultBlockState(), Blocks.WARPED_DOOR.defaultBlockState(),
                Blocks.PURPLE_BED.defaultBlockState(), Blocks.NETHER_BRICK_FENCE.defaultBlockState(), Blocks.SEA_LANTERN.defaultBlockState(),
                List.of(new Village.Home(NAVIGATOR, Blocks.CARTOGRAPHY_TABLE.defaultBlockState()),
                        new Village.Home(ALCHEMIST, Blocks.BREWING_STAND.defaultBlockState()),
                        new Village.Home(QUARRIER, Blocks.STONECUTTER.defaultBlockState()),
                        new Village.Home(GARDENER, Blocks.COMPOSTER.defaultBlockState())),
                ModVoid::villageExtras);
    }

    /** A crystal spire on the square and four tethering posts, chained, at its corners. */
    private static void villageExtras(Brush brush, int floor) {
        BlockState crystal = CRYSTAL_BLOCK.get().defaultBlockState(), dark = Blocks.OBSIDIAN.defaultBlockState();
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                brush.set(x, floor + 1, z, dark);
        for (int up = 2; up <= 10; up++) {
            brush.set(0, floor + up, 0, crystal);
            if (up <= 5)
                for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                    if (up <= 3 + side[0] + Math.max(0, side[1]))
                        brush.set(side[0], floor + up, side[1], crystal);
        }
        for (int x : new int[] {-12, 12})
            for (int z : new int[] {-12, 12}) {
                brush.fill(x, x, floor + 1, floor + 5, z, z, dark);
                for (int up = 6; up <= 9; up++)
                    brush.set(x, floor + up, z, Blocks.CHAIN.defaultBlockState());
                brush.set(x, floor + 10, z, crystal);
            }
    }

    // ------------------------------------------------------------------ registration

    private static BlockBehaviour.Properties altarProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).sound(SoundType.STONE).strength(-1, 3600000)
                .noLootTable().noOcclusion().lightLevel(state -> 12).pushReaction(PushReaction.BLOCK);
    }

    private static DeferredItem<Item> item(String name, Item.Properties properties) {
        return track(ITEMS.register(name, () -> new Item(properties)));
    }

    private static <T extends Item> DeferredItem<T> track(DeferredItem<T> item) {
        TAB_ITEMS.add(item);
        return item;
    }

    private static <T extends Block> DeferredBlock<T> block(String name, Supplier<T> make) {
        DeferredBlock<T> block = BLOCKS.register(name, make);
        track(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        return block;
    }

    private static DeferredBlock<TempBlock> temp(String name, SoundType sound) {
        return BLOCKS.register(name, () -> new TempBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).sound(sound)
                .strength(1, 1).noLootTable().pushReaction(PushReaction.BLOCK).noOcclusion().isValidSpawn((s, l, p, e) -> false), 16));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> event(name));
    }

    public static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name));
    }

    private static Trade potion(int emeralds, Item bottle, net.minecraft.core.Holder<Potion> potion, int uses) {
        return new Trade(new ItemCost(Items.EMERALD, emeralds), PotionContents.createItemStack(bottle, potion), uses);
    }

    private static Trade trade(ItemLike pay, int count, ItemLike sold, int amount, int uses) {
        return new Trade(new ItemCost(pay, count), new ItemStack(sold, amount), uses);
    }

    private static DeferredHolder<EntityType<?>, EntityType<RealmCreature>> creature(CreatureKind kind, MobCategory category, int shell, int spots) {
        var type = ENTITIES.register(kind.id(), () -> {
            EntityType<RealmCreature> built = EntityType.Builder.<RealmCreature>of(VoidCreature::new, category)
                    .sized(kind.width(), kind.height()).clientTrackingRange(10).build(kind.id());
            RealmCreature.define(built, kind);
            return built;
        });
        KINDS.add(kind);
        CREATURES.add(type);
        track(ITEMS.register(kind.id() + "_spawn_egg", () -> new DeferredSpawnEggItem(type, shell, spots, new Item.Properties())));
        for (String what : new String[] {"idle", "attack", "hurt", "death"})
            sound(kind.id() + "_" + what);
        return type;
    }

    private static DeferredHolder<EntityType<?>, EntityType<RealmVillager>> villager(String id, Supplier<List<Trade>> trades,
            List<Chart> maps, int shell, int spots) {
        var type = ENTITIES.register(id, () -> {
            EntityType<RealmVillager> built = EntityType.Builder.<RealmVillager>of(VoidVillager::new, MobCategory.MISC)
                    .sized(.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build(id);
            VoidVillager.define(built, trades, maps);
            return built;
        });
        VILLAGERS.add(type);
        track(ITEMS.register(id + "_spawn_egg", () -> new DeferredSpawnEggItem(type, shell, spots, new Item.Properties())));
        return type;
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        EFFECTS.register(bus);
        POTIONS.register(bus);
        track(ITEMS.register("void_leviathan_spawn_egg", () -> new DeferredSpawnEggItem(LEVIATHAN, 0x241238, 0xB45CFF, new Item.Properties())));
        bus.addListener(ModVoid::attributes);
        bus.addListener(ModVoid::placements);
        NeoForge.EVENT_BUS.addListener((RegisterBrewingRecipesEvent event) ->
                event.getBuilder().addMix(Potions.AWKWARD, RED_SCALE.get(), STILLNESS_POTION));
        VoidSites.register();
        VoidPlaces.register();
        VoidRescue.register();
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(LEVIATHAN.get(), BossEntity.attributes(VoidLeviathan.STATS).build());
        for (int i = 0; i < CREATURES.size(); i++) {
            String id = KINDS.get(i).id();
            boolean serpent = id.endsWith("_leviathan");
            double armor = id.equals("golden_leviathan") ? 6 : id.equals("red_leviathan") ? 5 : id.equals("shard_sentinel") ? 4 : 0;
            event.put(CREATURES.get(i).get(), RealmCreature.attributes(KINDS.get(i)).add(Attributes.ARMOR, armor)
                    .add(Attributes.KNOCKBACK_RESISTANCE, serpent ? 1 : 0).add(Attributes.FOLLOW_RANGE, serpent ? 48 : 28).build());
        }
        for (var villager : VILLAGERS)
            event.put(villager.get(), RealmVillager.attributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        for (var creature : CREATURES)
            event.register(creature.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, RealmCreature::maySpawn,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
