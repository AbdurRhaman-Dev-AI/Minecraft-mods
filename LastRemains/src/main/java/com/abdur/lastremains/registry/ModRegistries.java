package com.abdur.lastremains.registry;

import com.abdur.lastremains.LastRemainsMod;
import com.abdur.lastremains.entity.PlayerCorpseEntity;
import com.abdur.lastremains.grave.GraveBlock;
import com.abdur.lastremains.grave.GraveBlockEntity;
import com.abdur.lastremains.inventory.CorpseMenu;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistries {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LastRemainsMod.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LastRemainsMod.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, LastRemainsMod.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, LastRemainsMod.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, LastRemainsMod.MODID);

    public static final DeferredBlock<GraveBlock> GRAVE_BLOCK = BLOCKS.register("grave", () -> new GraveBlock());
    public static final DeferredItem<BlockItem> GRAVE_ITEM = ITEMS.register("grave",
            () -> new BlockItem(GRAVE_BLOCK.get(), new Item.Properties()));

    public static final Supplier<BlockEntityType<GraveBlockEntity>> GRAVE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("grave",
                    () -> BlockEntityType.Builder.of(GraveBlockEntity::new, GRAVE_BLOCK.get()).build(null));

    public static final Supplier<EntityType<PlayerCorpseEntity>> PLAYER_CORPSE =
            ENTITIES.register("player_corpse",
                    () -> EntityType.Builder.<PlayerCorpseEntity>of(PlayerCorpseEntity::new, MobCategory.MISC)
                            .sized(1.35F, 0.48F)
                            .clientTrackingRange(8)
                            .updateInterval(10)
                            .fireImmune()
                            .build(LastRemainsMod.MODID + ":player_corpse"));

    public static final Supplier<MenuType<CorpseMenu>> CORPSE_MENU =
            MENUS.register("corpse_menu", () -> IMenuTypeExtension.create(CorpseMenu::fromNetwork));

    private ModRegistries() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        MENUS.register(modBus);
    }
}
