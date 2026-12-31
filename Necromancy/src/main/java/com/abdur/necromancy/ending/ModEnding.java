package com.abdur.necromancy.ending;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModCreativeTabs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The epilogue: the relic pedestals, the Dragon Egg nest, the final choice and the hatchling. */
public final class ModEnding {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);

    public static final DeferredBlock<RelicPedestalBlock> RELIC_PEDESTAL = BLOCKS.register("relic_pedestal",
            () -> new RelicPedestalBlock(sealed(MapColor.DEEPSLATE).lightLevel(state -> 6)));
    public static final DeferredBlock<DragonNestBlock> DRAGON_NEST = BLOCKS.register("dragon_nest",
            () -> new DragonNestBlock(sealed(MapColor.COLOR_BLACK)
                    .lightLevel(state -> state.getValue(DragonNestBlock.HATCHED) ? 10 : 3)));
    private static final DeferredItem<BlockItem> RELIC_PEDESTAL_ITEM = blockItem("relic_pedestal", RELIC_PEDESTAL);
    private static final DeferredItem<BlockItem> DRAGON_NEST_ITEM = blockItem("dragon_nest", DRAGON_NEST);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RelicPedestalBlockEntity>> PEDESTAL_ENTITY =
            BLOCK_ENTITIES.register("relic_pedestal",
                    () -> BlockEntityType.Builder.of(RelicPedestalBlockEntity::new, RELIC_PEDESTAL.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<GuardianHatchling>> HATCHLING = ENTITIES.register(
            "guardian_hatchling", () -> EntityType.Builder.of(GuardianHatchling::new, MobCategory.CREATURE)
                    .sized(0.7F, 0.8F).eyeHeight(0.65F).fireImmune().clientTrackingRange(10).build("guardian_hatchling"));

    private ModEnding() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
        bus.addListener(ModEnding::creative);
        bus.addListener(ModEnding::attributes);
        Ending.register();
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(HATCHLING.get(), GuardianHatchling.createAttributes().build());
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().equals(ModCreativeTabs.NECROMANCY_TAB.getKey()))
            return;
        event.accept(RELIC_PEDESTAL_ITEM.get());
        event.accept(DRAGON_NEST_ITEM.get());
    }

    private static BlockBehaviour.Properties sealed(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).sound(SoundType.DEEPSLATE).strength(-1, 3600000).noLootTable()
                .noOcclusion().pushReaction(PushReaction.BLOCK);
    }

    private static DeferredItem<BlockItem> blockItem(String name, DeferredBlock<? extends Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }
}
