package com.abdur.necromancy.story;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModCreativeTabs;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The prologue: the Vault of the Seal, the Codex and what happens to the Overworld as the story goes on. */
public final class ModStory {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);

    public static final DeferredBlock<VaultDoorBlock> VAULT_DOOR = BLOCKS.register("vault_door",
            () -> new VaultDoorBlock(sealed(MapColor.DEEPSLATE).lightLevel(state -> 5)));
    public static final DeferredBlock<SealedChestBlock> SEALED_CHEST = BLOCKS.register("sealed_chest",
            () -> new SealedChestBlock(sealed(MapColor.COLOR_PURPLE).noOcclusion().lightLevel(state -> 9)));

    public static final DeferredItem<Item> CODEX = ITEMS.register("codex_of_the_broken_seal",
            () -> new CodexItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()
                    .component(DataComponents.WRITTEN_BOOK_CONTENT, Books.codex())));
    private static final DeferredItem<BlockItem> VAULT_DOOR_ITEM = blockItem("vault_door", VAULT_DOOR);
    private static final DeferredItem<BlockItem> SEALED_CHEST_ITEM = blockItem("sealed_chest", SEALED_CHEST);

    private ModStory() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener(ModStory::creative);
        Progress.register();
        Corruption.register();
    }

    /** The epilogue's choice has been made: the Overworld is quiet for good. */
    public static void endCorruption(net.minecraft.server.MinecraftServer server) {
        Progress.restore(server);
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().equals(ModCreativeTabs.NECROMANCY_TAB.getKey()))
            return;
        event.accept(CODEX.get());
        event.accept(VAULT_DOOR_ITEM.get());
        event.accept(SEALED_CHEST_ITEM.get());
    }

    private static BlockBehaviour.Properties sealed(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).sound(SoundType.DEEPSLATE).strength(-1, 3600000).noLootTable()
                .pushReaction(PushReaction.BLOCK);
    }

    private static DeferredItem<BlockItem> blockItem(String name, DeferredBlock<? extends Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }
}
