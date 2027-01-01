package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.frostworld.FrostVineBlock;
import com.abdur.necromancy.frostworld.RunicFrostTreeFeature;
import com.abdur.necromancy.realm.DragonsSealKeyItem;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.CryptSealBlock;
import com.abdur.necromancy.realm.RealmPortalBlock;
import com.abdur.necromancy.realm.ThroneBlock;
import com.abdur.necromancy.realm.StoryEvents;
import com.abdur.necromancy.realm.VoidAnchorBlock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Act I of the story: the key, the portal, the Frost Pastel Realm, the Frost Queen's throne, her sounds and music. */
public final class ModRealm {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NecromancyMod.MODID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, NecromancyMod.MODID);

    public static final ResourceKey<Level> FROST_REALM = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "frost_realm"));

    /** Story events in the world: for now the Ender Dragon leaving its Seal Key. */
    public static GameRules.Key<GameRules.BooleanValue> STORY_EVENTS;

    // ------------------------------------------------------------------ blocks

    public static final DeferredBlock<Block> PASTEL_LEAVES_PURPLE = leaves("pastel_leaves_purple", MapColor.COLOR_PURPLE);
    public static final DeferredBlock<Block> PASTEL_LEAVES_BLUE = leaves("pastel_leaves_blue", MapColor.COLOR_LIGHT_BLUE);
    public static final DeferredBlock<RotatedPillarBlock> FROST_RUNIC_LOG = BLOCKS.register("frost_runic_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DARK_OAK_LOG)
                    .mapColor(MapColor.COLOR_CYAN).lightLevel(state -> 4)));
    public static final DeferredBlock<RotatedPillarBlock> BLOSSOM_RUNIC_LOG = BLOCKS.register("blossom_runic_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_LOG)
                    .mapColor(MapColor.COLOR_MAGENTA).lightLevel(state -> 4)));
    public static final DeferredBlock<FrostVineBlock> FROST_WILLOW_VINE = BLOCKS.register("frost_willow_vine",
            () -> new FrostVineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .noCollission().noOcclusion().instabreak().sound(SoundType.GRASS)
                    .lightLevel(state -> 5).pushReaction(PushReaction.DESTROY)));

    public static final DeferredHolder<Feature<?>, RunicFrostTreeFeature> RUNIC_FROST_TREE_BLUE =
            FEATURES.register("runic_frost_tree_blue", () -> new RunicFrostTreeFeature(true));
    public static final DeferredHolder<Feature<?>, RunicFrostTreeFeature> RUNIC_FROST_TREE_PURPLE =
            FEATURES.register("runic_frost_tree_purple", () -> new RunicFrostTreeFeature(false));
    public static final DeferredBlock<ThroneBlock> FROST_THRONE = BLOCKS.register("frost_throne",
            () -> new ThroneBlock(() -> Act.FROST, BlockBehaviour.Properties.of().mapColor(MapColor.ICE).sound(SoundType.GLASS)
                    .strength(-1, 3600000).noLootTable().noOcclusion().lightLevel(state -> 10).pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<CryptSealBlock> CRYPT_SEAL = BLOCKS.register("crypt_seal",
            () -> new CryptSealBlock(() -> Act.FROST, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).sound(SoundType.STONE)
                    .strength(-1, 3600000).noLootTable().noOcclusion().lightLevel(state -> 9).pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<VoidAnchorBlock> VOID_ANCHOR = BLOCKS.register("void_anchor",
            () -> new VoidAnchorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).sound(SoundType.AMETHYST)
                    .strength(-1, 3600000).noLootTable().pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(VoidAnchorBlock.ACTIVE) ? 12 : 2)));
    public static final DeferredBlock<RealmPortalBlock> FROST_PORTAL = BLOCKS.register("frost_portal",
            () -> new RealmPortalBlock(() -> Act.FROST, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).sound(SoundType.GLASS)
                    .strength(-1).noCollission().noLootTable().lightLevel(state -> 14)
                    .emissiveRendering((s, l, p) -> true).pushReaction(PushReaction.BLOCK)));

    // ------------------------------------------------------------------ items

    public static final DeferredItem<Item> DRAGONS_SEAL_KEY = ITEMS.register("dragons_seal_key",
            () -> new DragonsSealKeyItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = List.of(
            DRAGONS_SEAL_KEY,
            blockItem("frost_throne", FROST_THRONE),
            blockItem("void_anchor", VOID_ANCHOR),
            blockItem("crypt_seal", CRYPT_SEAL),
            blockItem("frost_runic_log", FROST_RUNIC_LOG),
            blockItem("blossom_runic_log", BLOSSOM_RUNIC_LOG),
            blockItem("frost_willow_vine", FROST_WILLOW_VINE),
            blockItem("pastel_leaves_purple", PASTEL_LEAVES_PURPLE),
            blockItem("pastel_leaves_blue", PASTEL_LEAVES_BLUE));

    // ------------------------------------------------------------------ sounds

    private static final String[] TIERS = {"basic", "medium", "hard"};
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> VOICES = new HashMap<>();

    static {
        for (String tier : TIERS)
            for (String what : new String[] {"attack", "cast", "death", "hurt", "idle", "roar"})
                VOICES.put(tier + "_" + what, sound("frost_queen_" + tier + "_" + what));
    }

    public static final DeferredHolder<SoundEvent, SoundEvent> FROST_SHOT = sound("frost_queen_shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> FROST_STEP = sound("frost_queen_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> FROST_STRIKE = sound("frost_queen_strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> FROST_ULTIMATE = sound("frost_queen_ultimate");
    public static final DeferredHolder<SoundEvent, SoundEvent> FROST_ZONE = sound("frost_queen_zone");

    /** Background music of level 1, 2 and 3. */
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> MUSIC = List.of(
            sound("music_frost_queen_1"), sound("music_frost_queen_2"), sound("music_frost_queen_3"));

    private ModRealm() {
    }

    /** The queen's voice at a level (1 to 3). */
    public static SoundEvent voice(int level, String what) {
        return VOICES.get(TIERS[level - 1] + "_" + what).get();
    }

    public static void register(IEventBus bus) {
        STORY_EVENTS = GameRules.register("necromancyStoryEvents", GameRules.Category.MISC, GameRules.BooleanValue.create(true));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        FEATURES.register(bus);
        StoryEvents.register();
    }

    private static DeferredBlock<Block> leaves(String name, MapColor color) {
        return BLOCKS.register(name, () -> new LeavesBlock(
                BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(color).lightLevel(state -> 3)));
    }

    private static DeferredItem<BlockItem> blockItem(String name, DeferredBlock<?> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name)));
    }
}
