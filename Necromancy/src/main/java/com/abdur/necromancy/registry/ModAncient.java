package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.AncientGuardian;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.BossTuning;
import com.abdur.necromancy.boss.TempBlock;
import com.abdur.necromancy.item.BossTrophyItem;
import com.abdur.necromancy.mobs.AncientCreature;
import com.abdur.necromancy.mobs.CreatureKind;
import com.abdur.necromancy.mobs.CreatureKind.Temper;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.people.TempleVillager;
import com.abdur.necromancy.people.TempleVillager.Chart;
import com.abdur.necromancy.people.VillagerKind.Trade;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.AncientPortalBlock;
import com.abdur.necromancy.realm.AncientSites;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.RealmPortalBlock;
import com.abdur.necromancy.realm.TempleArena;
import com.abdur.necromancy.realm.ThroneBlock;
import com.abdur.necromancy.realm.TrialStoneBlock;
import com.abdur.necromancy.realm.Village;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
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
 * Act III of the story: the overgrown temple realm, the Ancient Guardian, the temple village and its creatures. The
 * road to the Guardian is not armour but proof: three trials give three runes, and the runes make the Heartward Charm
 * that pierces its ward.
 */
public final class ModAncient {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NecromancyMod.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, NecromancyMod.MODID);
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, NecromancyMod.MODID);

    /** The Demon General's signature drop, which opens the way here. Until the mod has it, the Frost Queen's crown does. */
    public static final ResourceLocation GATE_ITEM = ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "infernal_katana");

    public static final ResourceKey<Level> ANCIENT_REALM = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "ancient_realm"));

    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    // ------------------------------------------------------------------ blocks

    public static final DeferredBlock<RealmPortalBlock> PORTAL = BLOCKS.register("ancient_portal",
            () -> new AncientPortalBlock(() -> ModAncient.ACT, BlockBehaviour.Properties.of().mapColor(MapColor.EMERALD).sound(SoundType.GLASS)
                    .strength(-1).noCollission().noLootTable().lightLevel(state -> 11).pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<ThroneBlock> ALTAR = block("ancient_throne",
            () -> new ThroneBlock(() -> ModAncient.ACT, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).sound(SoundType.STONE)
                    .strength(-1, 3600000).noLootTable().noOcclusion().lightLevel(state -> 10).pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<TrialStoneBlock> TRIAL_STONE = block("trial_stone",
            () -> new TrialStoneBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE)
                    .strength(-1, 3600000).noLootTable().lightLevel(state -> 12).pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<Block> AMBER_ORE = block("amber_ore",
            () -> new DropExperienceBlock(UniformInt.of(3, 9), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
                    .sound(SoundType.STONE).strength(3.5f, 3).requiresCorrectToolForDrops().lightLevel(state -> 4)));
    public static final DeferredBlock<Block> ELDER_LEAVES = block("elder_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(MapColor.EMERALD).lightLevel(state -> 3)));
    public static final DeferredBlock<TempBlock> ROOTS = temp("boss_roots", MapColor.WOOD, SoundType.MANGROVE_ROOTS, .6f, true);
    public static final DeferredBlock<TempBlock> RUBBLE = temp("boss_rubble", MapColor.STONE, SoundType.STONE, 1f, true);

    // ------------------------------------------------------------------ items

    public static final DeferredItem<Item> AMBER = item("ancient_amber", new Item.Properties());
    public static final DeferredItem<Item> VERDANT_RUNE = item("verdant_rune", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> SUN_RUNE = item("sun_rune", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> DUSK_RUNE = item("dusk_rune", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> CHARM = item("heartward_charm", new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> HEART_OF_NATURE = track(ITEMS.register("heart_of_nature", () -> new BossTrophyItem("heart_of_nature")));

    // ------------------------------------------------------------------ effects and potions

    /** A guardian under it cannot draw life from its ground. */
    public static final DeferredHolder<MobEffect, MobEffect> ROOTBANE = EFFECTS.register("rootbane",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0xC8902C) {
            });
    public static final DeferredHolder<Potion, Potion> ROOTBANE_POTION = POTIONS.register("rootbane",
            () -> new Potion("rootbane", new MobEffectInstance(ROOTBANE, 1200)));
    public static final DeferredHolder<Potion, Potion> STONEHIDE_POTION = POTIONS.register("stonehide",
            () -> new Potion("stonehide", new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 3600, 1),
                    new MobEffectInstance(MobEffects.ABSORPTION, 3600, 1)));

    // ------------------------------------------------------------------ the boss

    public static final DeferredHolder<EntityType<?>, EntityType<AncientGuardian>> GUARDIAN = ENTITIES.register("ancient_guardian",
            () -> EntityType.Builder.of(AncientGuardian::new, MobCategory.MONSTER).sized(5.5f, 12).eyeHeight(10).fireImmune()
                    .clientTrackingRange(12).updateInterval(1).build("ancient_guardian"));

    // ------------------------------------------------------------------ sounds

    private static final String[] TIERS = {"basic", "medium", "hard"};

    static {
        for (String tier : TIERS)
            for (String what : new String[] {"attack", "cast", "death", "hurt", "idle", "roar"})
                sound("ancient_guardian_" + tier + "_" + what);
        for (String what : new String[] {"shot", "step", "strike", "ultimate", "zone"})
            sound("ancient_guardian_" + what);
    }

    /** Background music of level 1, 2 and 3. */
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> MUSIC = List.of(
            sound("music_ancient_guardian_1"), sound("music_ancient_guardian_2"), sound("music_ancient_guardian_3"));

    // ------------------------------------------------------------------ creatures

    public static final List<CreatureKind> KINDS = new ArrayList<>();
    public static final List<DeferredHolder<EntityType<?>, EntityType<RealmCreature>>> CREATURES = new ArrayList<>();
    public static final List<DeferredHolder<EntityType<?>, EntityType<RealmVillager>>> VILLAGERS = new ArrayList<>();

    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> MOSS_SENTINEL = creature(
            new CreatureKind("moss_sentinel", 50, 8, .22, 2.4f, 3.9f, Temper.HOSTILE, false,
                    () -> new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60), null,
                    () -> List.of(new ItemStack(Items.MOSS_BLOCK, 3), new ItemStack(Items.IRON_INGOT, 3), new ItemStack(AMBER.get()))),
            MobCategory.MONSTER, 0x77806E, 0x6FBF4A);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> ANCESTRAL_SPIRIT = creature(
            new CreatureKind("ancestral_spirit", 22, 5, .27, 1.2f, 3.2f, Temper.HOSTILE, true,
                    () -> new MobEffectInstance(MobEffects.WEAKNESS, 80), null,
                    () -> List.of(new ItemStack(Items.AMETHYST_SHARD, 2), new ItemStack(Items.GLOWSTONE_DUST, 3), new ItemStack(AMBER.get()))),
            MobCategory.MONSTER, 0xA8F0D0, 0x3A8A7A);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> THORN_STALKER = creature(
            new CreatureKind("thorn_stalker", 30, 6, .3, 1.8f, 2.8f, Temper.HOSTILE, false,
                    () -> new MobEffectInstance(MobEffects.POISON, 60), null,
                    () -> List.of(new ItemStack(Items.SWEET_BERRIES, 4), new ItemStack(Items.STRING, 2), new ItemStack(AMBER.get()))),
            MobCategory.MONSTER, 0x3E6B2A, 0x9B3A4A);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> CRYSTAL_SHARDLING = creature(
            new CreatureKind("crystal_shardling", 14, 4, .3, 1.2f, 1.5f, Temper.HOSTILE, false, null, null,
                    () -> List.of(new ItemStack(Items.AMETHYST_SHARD, 2), new ItemStack(Items.EMERALD, 1))),
            MobCategory.MONSTER, 0x6FE0C0, 0x7A4AD0);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> BLOSSOM_STAG = creature(
            new CreatureKind("blossom_stag", 30, 5, .3, 1.6f, 2.8f, Temper.PEACEFUL, false, null,
                    () -> new MobEffectInstance(MobEffects.REGENERATION, 60),
                    () -> List.of(new ItemStack(Items.LEATHER, 2), new ItemStack(Items.MUTTON, 3))),
            MobCategory.CREATURE, 0xC89A6A, 0xF0A8C8);

    // ------------------------------------------------------------------ village people

    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> PRIESTESS = villager("temple_priestess",
            () -> List.of(brewed(10, ROOTBANE_POTION, 4), brewed(8, ModPrep.MENDING_POTION, 6), brewed(9, STONEHIDE_POTION, 6),
                    trade(Items.EMERALD, 6, Items.GOLDEN_APPLE, 1, 4), trade(AMBER.get(), 4, Items.EMERALD, 1, 8)),
            List.of(Chart.VERDANT), 0xF0F0E8, 0x3AA88A);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> SCHOLAR = villager("temple_scholar",
            () -> List.of(trade(Items.EMERALD, 3, Items.EXPERIENCE_BOTTLE, 6, 8), trade(Items.EMERALD, 12, Items.ENDER_PEARL, 4, 3),
                    // What the road beyond needs: the Leviathan fights above the void
                    trade(Items.EMERALD, 7, potionStack(Items.POTION, Potions.LONG_SLOW_FALLING), 6),
                    trade(Items.EMERALD, 5, potionStack(Items.POTION, Potions.LONG_NIGHT_VISION), 4),
                    trade(Items.PAPER, 24, Items.EMERALD, 1, 8)),
            List.of(Chart.SUN, Chart.DUSK), 0x3A3A7A, 0x8A5AC0);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> GARDENER = villager("temple_gardener",
            () -> List.of(trade(Items.EMERALD, 4, AMBER.get(), 2, 6), trade(Items.EMERALD, 2, Items.GLOW_BERRIES, 8, 12),
                    trade(Items.EMERALD, 2, Items.GOLDEN_CARROT, 6, 8), trade(Items.MOSS_BLOCK, 16, Items.EMERALD, 1, 8),
                    trade(Items.SWEET_BERRIES, 20, Items.EMERALD, 1, 8)),
            List.of(Chart.AMBER), 0x4F7A3A, 0xC8A050);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> MASON = villager("temple_mason",
            () -> List.of(trade(Items.EMERALD, 6, Items.DIAMOND_PICKAXE, 1, 2), trade(Items.EMERALD, 2, Items.IRON_INGOT, 4, 10),
                    trade(Items.EMERALD, 5, Items.GOLD_INGOT, 4, 6), trade(Items.EMERALD, 9, AMBER_ORE.get(), 1, 3),
                    trade(Items.MOSSY_COBBLESTONE, 32, Items.EMERALD, 1, 8), trade(Items.DIAMOND, 1, Items.EMERALD, 3, 8)),
            List.of(), 0x9A5A3A, 0x5A4030);

    // ------------------------------------------------------------------ the act

    public static final Act ACT = Act.register(new Act("ancient", ANCIENT_REALM, () -> PORTAL.get(),
            state -> state.is(Blocks.MOSS_BLOCK), state -> state.is(Blocks.MOSSY_STONE_BRICKS), state -> state.is(Blocks.GOLD_BLOCK),
            () -> gate(), TempleArena.ARENA, TempleArena.THRONE, () -> GUARDIAN.get(), () -> village()));

    private ModAncient() {
    }

    private static Item gate() {
        return BuiltInRegistries.ITEM.getOptional(GATE_ITEM).orElse(ModBosses.ETERNAL_FROST_CROWN.get());
    }

    public static Village.Plan village() {
        return new Village.Plan(
                Blocks.STONE_BRICKS.defaultBlockState(), Blocks.STRIPPED_JUNGLE_LOG.defaultBlockState(), Blocks.MOSSY_STONE_BRICK_STAIRS.defaultBlockState(),
                Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.MOSSY_COBBLESTONE.defaultBlockState(),
                Blocks.STONE.defaultBlockState(), Blocks.LIME_STAINED_GLASS_PANE.defaultBlockState(), Blocks.JUNGLE_DOOR.defaultBlockState(),
                Blocks.GREEN_BED.defaultBlockState(), Blocks.JUNGLE_FENCE.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState(),
                List.of(new Village.Home(PRIESTESS, Blocks.BREWING_STAND.defaultBlockState()),
                        new Village.Home(SCHOLAR, Blocks.LECTERN.defaultBlockState()),
                        new Village.Home(GARDENER, Blocks.COMPOSTER.defaultBlockState()),
                        new Village.Home(MASON, Blocks.STONECUTTER.defaultBlockState())),
                ModAncient::villageExtras);
    }

    /** The elder tree on the square, garden beds and a ruined arch over the way in. */
    private static void villageExtras(Brush brush, int floor) {
        BlockState log = Blocks.JUNGLE_WOOD.defaultBlockState(), brick = Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),
                leaves = ELDER_LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        // The square's south lamps would stand in the mason's side walls: put the walls back
        for (int x : new int[] {-3, 3}) {
            for (int up = 1; up <= 4; up++)
                brush.set(x, floor + up, 16, up == 2 ? Blocks.LIME_STAINED_GLASS_PANE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
        }
        for (int up = 1; up <= 8; up++) {
            brush.set(0, floor + up, 0, log);
            if (up <= 3)
                for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                    brush.set(side[0], floor + up, side[1], up == 1 ? log : Blocks.AIR.defaultBlockState());
        }
        for (int x = -5; x <= 5; x++)
            for (int z = -5; z <= 5; z++)
                for (int y = 6; y <= 11; y++)
                    if (x * x + z * z + (y - 8) * (y - 8) * 2 <= 27 && !(x == 0 && z == 0 && y <= 8))
                        brush.set(x, floor + y, z, leaves);
        brush.set(0, floor + 7, 1, Blocks.SHROOMLIGHT.defaultBlockState());
        // Garden beds north-west and south-east
        for (int[] corner : new int[][] {{-17, -17}, {11, 11}})
            for (int x = 0; x <= 6; x++)
                for (int z = 0; z <= 6; z++) {
                    int bx = corner[0] + x, bz = corner[1] + z;
                    if (bx * bx + bz * bz > 26 * 26)
                        continue;
                    brush.set(bx, floor, bz, x == 0 || z == 0 || x == 6 || z == 6 ? brick : Blocks.GRASS_BLOCK.defaultBlockState());
                    if (x > 0 && z > 0 && x < 6 && z < 6 && (x + z) % 2 == 0)
                        brush.set(bx, floor + 1, bz, (x % 3 == 0 ? Blocks.ALLIUM : x % 3 == 1 ? Blocks.AZURE_BLUET : Blocks.POPPY).defaultBlockState());
                }
        for (int x : new int[] {-5, 5}) {
            brush.fill(x, x, floor + 1, floor + 6, 22, 22, brick);
            brush.set(x, floor + 7, 22, Blocks.SHROOMLIGHT.defaultBlockState());
        }
        brush.fill(-5, 1, floor + 6, floor + 6, 22, 22, brick);
    }

    // ------------------------------------------------------------------ registration

    private static DeferredItem<Item> item(String name, Item.Properties properties) {
        return track(ITEMS.register(name, () -> new Item(properties)));
    }

    private static <T extends Item> DeferredItem<T> track(DeferredItem<T> item) {
        TAB_ITEMS.add(item);
        return item;
    }

    private static <T extends Block> DeferredBlock<T> block(String name, java.util.function.Supplier<T> make) {
        DeferredBlock<T> block = BLOCKS.register(name, make);
        track(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        return block;
    }

    private static DeferredBlock<TempBlock> temp(String name, MapColor color, SoundType sound, float strength, boolean solid) {
        return BLOCKS.register(name, () -> {
            BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(strength, strength)
                    .noLootTable().pushReaction(PushReaction.BLOCK).noOcclusion().isValidSpawn((s, l, p, e) -> false);
            if (!solid)
                properties.noCollission();
            return new TempBlock(properties, 16);
        });
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name)));
    }

    public static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name));
    }

    private static ItemStack potionStack(Item bottle, net.minecraft.core.Holder<Potion> potion) {
        return PotionContents.createItemStack(bottle, potion);
    }

    private static Trade brewed(int emeralds, DeferredHolder<Potion, Potion> potion, int uses) {
        return new Trade(new ItemCost(Items.EMERALD, emeralds),
                potionStack(potion == ROOTBANE_POTION ? Items.SPLASH_POTION : Items.POTION, potion), uses);
    }

    private static Trade trade(ItemLike pay, int count, ItemLike sold, int amount, int uses) {
        return new Trade(new ItemCost(pay, count), new ItemStack(sold, amount), uses);
    }

    private static Trade trade(ItemLike pay, int count, ItemStack sold, int uses) {
        return new Trade(new ItemCost(pay, count), sold, uses);
    }

    private static DeferredHolder<EntityType<?>, EntityType<RealmCreature>> creature(CreatureKind kind, MobCategory category, int shell, int spots) {
        var type = ENTITIES.register(kind.id(), () -> {
            EntityType<RealmCreature> built = EntityType.Builder.<RealmCreature>of(AncientCreature::new, category)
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

    private static DeferredHolder<EntityType<?>, EntityType<RealmVillager>> villager(String id, java.util.function.Supplier<List<Trade>> trades,
            List<Chart> maps, int shell, int spots) {
        var type = ENTITIES.register(id, () -> {
            EntityType<RealmVillager> built = EntityType.Builder.<RealmVillager>of(TempleVillager::new, MobCategory.MISC)
                    .sized(.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build(id);
            TempleVillager.define(built, trades, maps);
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
        track(ITEMS.register("ancient_guardian_spawn_egg", () -> new DeferredSpawnEggItem(GUARDIAN, 0x5C6B50, 0x6CE08A, new Item.Properties())));
        bus.addListener(ModAncient::attributes);
        bus.addListener(ModAncient::placements);
        NeoForge.EVENT_BUS.addListener((RegisterBrewingRecipesEvent event) ->
                event.getBuilder().addMix(Potions.AWKWARD, AMBER.get(), ROOTBANE_POTION));
        AncientSites.register();
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(GUARDIAN.get(), BossEntity.attributes(AncientGuardian.STATS).build());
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
