package com.abdur.necromancy.abyss;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModCreativeTabs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The road of Act IV between the arenas: the Corrupted Temple over the stair to the Red Leviathan's cavern, the Void
 * Ocean with its wreck and rune skiff, the Etheric Spire up to the Golden Leviathan, and the Golden one's shield.
 */
public final class Abyss {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);

    public static final DeferredBlock<RuneMooringBlock> MOORING = BLOCKS.register("rune_mooring",
            () -> new RuneMooringBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).sound(SoundType.STONE)
                    .strength(-1, 3600000).noLootTable().lightLevel(state -> 10).pushReaction(PushReaction.BLOCK)));

    public static final DeferredItem<BlockItem> MOORING_ITEM = ITEMS.registerSimpleBlockItem(MOORING);

    private Abyss() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == ModCreativeTabs.NECROMANCY_TAB.getKey())
                event.accept(MOORING_ITEM.get());
        });
        NeoForge.EVENT_BUS.addListener(AbyssSites::tick);
        NeoForge.EVENT_BUS.addListener(DivineShield::tick);
        NeoForge.EVENT_BUS.addListener(DivineShield::save);
    }
}
