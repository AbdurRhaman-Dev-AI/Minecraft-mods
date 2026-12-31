package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.BossTuning;
import com.abdur.necromancy.demon.DemonGeneral;
import com.abdur.necromancy.demon.DemonPlaces;
import com.abdur.necromancy.demon.KatanaItem;
import com.abdur.necromancy.demon.OniShrineBlock;
import com.abdur.necromancy.demon.WarBannerBlock;
import com.abdur.necromancy.mobs.CreatureKind;
import com.abdur.necromancy.mobs.CreatureKind.Temper;
import com.abdur.necromancy.mobs.DemonMoves;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.people.VillagerKind;
import com.abdur.necromancy.people.VillagerMaps;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.RealmPortalBlock;
import com.abdur.necromancy.realm.Village;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Act II of the story: the Demon Realm, its creatures, the samurai village and the Demon General. */
public final class ModDemon {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NecromancyMod.MODID);

    public static final ResourceKey<Level> DEMON_REALM = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "demon_realm"));

    public static final DeferredHolder<EntityType<?>, EntityType<DemonGeneral>> DEMON_GENERAL = ENTITIES.register("demon_general",
            () -> EntityType.Builder.<DemonGeneral>of(DemonGeneral::new, MobCategory.MONSTER)
                    .sized(4.5f, 12).eyeHeight(10).fireImmune().clientTrackingRange(12).updateInterval(1).build("demon_general"));

    // ------------------------------------------------------------------ blocks

    public static final DeferredBlock<WarBannerBlock> WAR_BANNER = BLOCKS.register("war_banner",
            () -> new WarBannerBlock(ModDemon::act, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).sound(SoundType.METAL)
                    .strength(-1, 3600000).noLootTable().noOcclusion().lightLevel(state -> 10).pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<OniShrineBlock> ONI_SHRINE = BLOCKS.register("oni_shrine",
            () -> new OniShrineBlock(ModDemon::act, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).sound(SoundType.STONE)
                    .strength(-1, 3600000).noLootTable().noOcclusion().lightLevel(state -> 9).pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<RealmPortalBlock> DEMON_PORTAL = BLOCKS.register("demon_portal",
            () -> new RealmPortalBlock(ModDemon::act, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).sound(SoundType.GLASS)
                    .strength(-1).noCollission().noLootTable().lightLevel(state -> 11).pushReaction(PushReaction.BLOCK)));

    // ------------------------------------------------------------------ items

    public static final DeferredItem<Item> DEMON_ESSENCE = ITEMS.register("demon_essence", () -> new Item(new Item.Properties().fireResistant()));
    public static final DeferredItem<Item> SOUL_SHARD = ITEMS.register("soul_shard", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> DEMON_CORE = ITEMS.register("demon_core",
            () -> new Item(new Item.Properties().fireResistant().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> ONI_HEART = ITEMS.register("oni_heart",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> DEMON_BLADE = ITEMS.register("demon_blade", () -> new KatanaItem(Tiers.IRON,
            new Item.Properties().attributes(SwordItem.createAttributes(Tiers.IRON, 3, -2.2f)), 3, 0));
    public static final DeferredItem<Item> INFERNAL_KATANA = ITEMS.register("infernal_katana", () -> new KatanaItem(Tiers.NETHERITE,
            new Item.Properties().attributes(SwordItem.createAttributes(Tiers.NETHERITE, 6, -2.2f)).fireResistant().rarity(Rarity.EPIC), 6, 1));
    public static final DeferredItem<Item> GENERAL_EGG = ITEMS.register("demon_general_spawn_egg",
            () -> new DeferredSpawnEggItem(DEMON_GENERAL, 0x8A0F18, 0xE8B22C, new Item.Properties()));

    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = List.of(
            blockItem("war_banner", WAR_BANNER), blockItem("oni_shrine", ONI_SHRINE),
            DEMON_ESSENCE, SOUL_SHARD, DEMON_CORE, ONI_HEART, DEMON_BLADE, INFERNAL_KATANA, GENERAL_EGG);

    // ------------------------------------------------------------------ creatures

    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> SOLDIER = ModFrost.creature(
            new CreatureKind(DemonMoves.SOLDIER, 30, 7, .28, 1.2f, 3f, Temper.HOSTILE, false, null, null,
                    () -> List.of(new ItemStack(DEMON_ESSENCE.get()), new ItemStack(SOUL_SHARD.get()), new ItemStack(DEMON_BLADE.get()))),
            MobCategory.MONSTER, 0x7A0E12, 0x1A1014);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> GOLEM = ModFrost.creature(
            new CreatureKind(DemonMoves.GOLEM, 150, 18, .22, 3f, 5.5f, Temper.HOSTILE, false, null, null,
                    () -> List.of(new ItemStack(DEMON_CORE.get()), new ItemStack(DEMON_ESSENCE.get(), 4), new ItemStack(Items.NETHERITE_SCRAP))),
            MobCategory.MONSTER, 0x2A1A1A, 0xFF7A1C);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> SPIRIT = ModFrost.creature(
            new CreatureKind(DemonMoves.SPIRIT, 24, 6, .30, 1.2f, 2.6f, Temper.HOSTILE, true, null, null,
                    () -> List.of(new ItemStack(SOUL_SHARD.get(), 2), new ItemStack(DEMON_ESSENCE.get()), new ItemStack(Items.SOUL_SAND, 2))),
            MobCategory.MONSTER, 0x3A0A14, 0xB8202C);
    /** The mysterious creature of the shrine trial: it can only be hurt in the light of a soul lantern. */
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCreature>> WANDERER = ModFrost.creature(
            new CreatureKind(DemonMoves.WANDERER, 90, 8, .32, 1.3f, 2.8f, Temper.HOSTILE, true, null, null,
                    () -> List.of(new ItemStack(ONI_HEART.get()))),
            MobCategory.MISC, 0xE8E2F0, 0x5A1A6A);

    // ------------------------------------------------------------------ samurai

    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> MERCHANT = ModFrost.villager(new VillagerKind("samurai_merchant",
            () -> List.of(
                    ModFrost.trade(DEMON_ESSENCE.get(), 4, Items.EMERALD, 1, 16),
                    ModFrost.trade(SOUL_SHARD.get(), 3, Items.EMERALD, 1, 12),
                    ModFrost.trade(Items.EMERALD, 3, Items.COOKED_BEEF, 8, 8),
                    ModFrost.trade(Items.EMERALD, 4, Items.IRON_INGOT, 6, 8),
                    ModFrost.trade(Items.EMERALD, 4, Items.SOUL_LANTERN, 2, 4),
                    ModFrost.trade(Items.EMERALD, 6, Items.QUARTZ, 8, 8)), VillagerMaps.Chart.FOUNDRY), 0x7A1F1F, 0xE0C070);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> SWORDSMITH = ModFrost.villager(new VillagerKind("samurai_swordsmith",
            () -> List.of(
                    ModFrost.trade(DEMON_CORE.get(), 1, Items.EMERALD, 12, 6),
                    ModFrost.trade(Items.EMERALD, 10, DEMON_BLADE.get(), 1, 2),
                    ModFrost.trade(Items.EMERALD, 28, Items.NETHERITE_SCRAP, 1, 4),
                    ModFrost.trade(Items.EMERALD, 8, Items.DIAMOND, 2, 6),
                    ModFrost.trade(Items.EMERALD, 4, Items.OBSIDIAN, 4, 8),
                    ModFrost.trade(Items.COAL, 16, Items.EMERALD, 1, 12)), null), 0x3A2A24, 0xC04A20);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> SHRINE_KEEPER = ModFrost.villager(new VillagerKind(
            "samurai_shrine_keeper", () -> List.of(
                    ModFrost.brewed(12, ModPrep.CINDER_WARD_POTION, 6),
                    ModFrost.brewed(10, ModPrep.SUNDERING_POTION, 4),
                    ModFrost.brewed(11, ModPrep.MENDING_POTION, 6),
                    ModFrost.brewed(11, ModPrep.WARBANE_POTION, 4),
                    ModFrost.trade(Items.EMERALD, 6, Items.GOLDEN_APPLE, 1, 4),
                    ModFrost.trade(Items.PINK_PETALS, 8, Items.EMERALD, 1, 8)), VillagerMaps.Chart.ONI), 0xF0ECE4, 0xB02030);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> CAPTAIN = ModFrost.villager(new VillagerKind(
            "samurai_archer_captain", () -> List.of(
                    ModFrost.trade(Items.EMERALD, 1, Items.ARROW, 12, 16),
                    ModFrost.trade(Items.EMERALD, 4, Items.SPECTRAL_ARROW, 12, 8),
                    ModFrost.trade(Items.EMERALD, 7, Items.BOW, 1, 2),
                    ModFrost.trade(Items.EMERALD, 9, Items.CROSSBOW, 1, 2),
                    ModFrost.trade(Items.STRING, 14, Items.EMERALD, 1, 12),
                    ModFrost.trade(Items.EMERALD, 14, Items.ENDER_PEARL, 4, 3)), null), 0x24304A, 0xD0A030);

    // ------------------------------------------------------------------ sounds

    private static final String[] TIERS = {"basic", "medium", "hard"};
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> VOICES = new HashMap<>();

    static {
        for (String tier : TIERS)
            for (String what : new String[] {"attack", "cast", "death", "hurt", "idle", "roar"})
                VOICES.put(tier + "_" + what, sound("demon_general_" + tier + "_" + what));
    }

    public static final DeferredHolder<SoundEvent, SoundEvent> SHOT = sound("demon_general_shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEP = sound("demon_general_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> STRIKE = sound("demon_general_strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> ULTIMATE = sound("demon_general_ultimate");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZONE = sound("demon_general_zone");
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> MUSIC = List.of(
            sound("music_demon_general_1"), sound("music_demon_general_2"), sound("music_demon_general_3"));

    /** Opened from a frame of red nether brick on magma with shroomlight above, by one who holds the Frost Queen's crown. */
    public static final Act ACT = Act.register(new Act("demon", DEMON_REALM, () -> ModDemon.DEMON_PORTAL.get(),
            state -> state.is(Blocks.MAGMA_BLOCK), state -> state.is(Blocks.RED_NETHER_BRICKS), state -> state.is(Blocks.SHROOMLIGHT),
            () -> ModBosses.ETERNAL_FROST_CROWN.get(), DemonPlaces.ARENA, new BlockPos(0, 3, -23), () -> ModDemon.DEMON_GENERAL.get(),
            () -> ModDemon.village()));

    private ModDemon() {
    }

    private static Act act() {
        return ACT;
    }

    public static SoundEvent voice(int level, String what) {
        return VOICES.get(TIERS[level - 1] + "_" + what).get();
    }

    // ------------------------------------------------------------------ the village

    public static Village.Plan village() {
        return new Village.Plan(
                Blocks.WHITE_TERRACOTTA.defaultBlockState(), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(),
                Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState(), Blocks.DEEPSLATE_TILES.defaultBlockState(),
                Blocks.BAMBOO_PLANKS.defaultBlockState(), Blocks.SMOOTH_STONE.defaultBlockState(),
                Blocks.STONE_BRICKS.defaultBlockState(), Blocks.WHITE_STAINED_GLASS_PANE.defaultBlockState(),
                Blocks.SPRUCE_DOOR.defaultBlockState(), Blocks.RED_BED.defaultBlockState(), Blocks.DARK_OAK_FENCE.defaultBlockState(),
                Blocks.SHROOMLIGHT.defaultBlockState(),
                List.of(new Village.Home(MERCHANT, Blocks.BARREL.defaultBlockState()),
                        new Village.Home(SWORDSMITH, Blocks.ANVIL.defaultBlockState()),
                        new Village.Home(SHRINE_KEEPER, Blocks.BREWING_STAND.defaultBlockState()),
                        new Village.Home(CAPTAIN, Blocks.FLETCHING_TABLE.defaultBlockState())),
                (brush, floor) -> {
                    com.abdur.necromancy.demonworld.DemonTown.build(brush, floor);
                    villageExtras(brush, floor);
                });
    }

    /** The great gate, a pond, the war bell and two cherry trees. */
    private static void villageExtras(Brush brush, int floor) {
        BlockState post = Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState(), beam = Blocks.RED_NETHER_BRICKS.defaultBlockState();
        for (int x : new int[] {-5, 5})
            brush.fill(x, x, floor + 1, floor + 8, 22, 22, post);
        brush.fill(-6, 6, floor + 7, floor + 7, 22, 22, beam);
        brush.fill(-7, 7, floor + 9, floor + 9, 22, 22, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        for (int x = 9; x <= 17; x++)
            for (int z = 10; z <= 17; z++) {
                boolean edge = x == 9 || x == 17 || z == 10 || z == 17;
                brush.set(x, floor, z, edge ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.WATER.defaultBlockState());
                if (!edge)
                    brush.set(x, floor - 1, z, Blocks.PRISMARINE.defaultBlockState());
            }
        for (int x : new int[] {-2, 2})
            brush.fill(x, x, floor + 1, floor + 4, 0, 0, post);
        brush.fill(-2, 2, floor + 5, floor + 5, 0, 0, beam);
        brush.set(0, floor + 4, 0, Blocks.BELL.defaultBlockState()
                .setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
        for (int[] tree : new int[][] {{-14, 13}, {-13, -13}}) {
            brush.fill(tree[0], tree[0], floor + 1, floor + 4, tree[1], tree[1], Blocks.CHERRY_LOG.defaultBlockState());
            for (int x = -3; x <= 3; x++)
                for (int y = 4; y <= 7; y++)
                    for (int z = -3; z <= 3; z++)
                        if (x * x + z * z + (y - 5) * (y - 5) * 3 <= 11 && !(x == 0 && z == 0 && y == 4))
                            brush.set(tree[0] + x, floor + y, tree[1] + z, Blocks.CHERRY_LEAVES.defaultBlockState()
                                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        }
    }

    // ------------------------------------------------------------------ registration

    private static DeferredItem<BlockItem> blockItem(String name, DeferredBlock<?> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name)));
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        DemonMoves.register();
        for (String who : new String[] {"samurai_merchant", "samurai_swordsmith", "samurai_shrine_keeper", "samurai_archer_captain"})
            RealmVillager.GREETINGS.put(who, who.endsWith("keeper") ? "bless" : who.endsWith("captain") ? "command"
                    : who.endsWith("merchant") ? "greet" : "work");
        bus.addListener((EntityAttributeCreationEvent event) ->
                event.put(DEMON_GENERAL.get(), BossEntity.attributes(BossTuning.DEMON_GENERAL).build()));
    }
}
