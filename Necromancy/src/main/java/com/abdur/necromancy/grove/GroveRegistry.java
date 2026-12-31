package com.abdur.necromancy.grove;

import com.abdur.necromancy.NecromancyMod;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class GroveRegistry {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, NecromancyMod.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, NecromancyMod.MODID);
    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();
    public static final Map<GroveKind, TreeBlocks> TREES = new EnumMap<>(GroveKind.class);
    public record TreeBlocks(DeferredBlock<RotatedPillarBlock> log, DeferredBlock<GroveLeaves> leaves,
                             DeferredBlock<Block> planks, DeferredBlock<GroveSapling> sapling,
                             DeferredBlock<GroveRoot> root, DeferredHolder<ParticleType<?>, SimpleParticleType> particle) {}

    static {
        for (GroveKind kind : GroveKind.values()) {
            var log = block(kind.id + "_log", () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG)
                    .mapColor(kind.color).lightLevel(s -> 8)));
            var leaves = block(kind.id + "_leaves", () -> new GroveLeaves(kind, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES)
                    .mapColor(kind.color).lightLevel(s -> kind.light).emissiveRendering((s, l, p) -> true)));
            var planks = block(kind.id + "_planks", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).mapColor(kind.color)));
            var key = ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, kind.id + "_tree"));
            var sapling = block(kind.id + "_sapling", () -> new GroveSapling(
                    new TreeGrower(kind.id, Optional.empty(), Optional.of(key), Optional.empty()),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING).lightLevel(s -> 5)));
            var root = block(kind.id + "_root", () -> new GroveRoot(BlockBehaviour.Properties.of().mapColor(kind.color)
                    .strength(.5f).sound(SoundType.WOOD).noOcclusion().noCollission().lightLevel(s -> 9)));
            var particle = PARTICLES.register(kind.id + "_mote", () -> new SimpleParticleType(false));
            TREES.put(kind, new TreeBlocks(log, leaves, planks, sapling, root, particle));
            FEATURES.register(kind.id + "_tree", () -> new GroveFeature(kind));
        }
    }
    public static final DeferredBlock<GroveVine> VINE = block("grove_aurora_vine",
            () -> new GroveVine(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(.2f)
                    .sound(SoundType.VINE).noCollission().noOcclusion().lightLevel(s -> 10)));
    public static final DeferredHolder<Feature<?>, GroveFeature> GROVE = FEATURES.register("grove_cluster", () -> new GroveFeature(null));

    private static <T extends Block> DeferredBlock<T> block(String name, Supplier<T> supplier) {
        var block = BLOCKS.register(name, supplier);
        TAB_ITEMS.add(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        return block;
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FEATURES.register(bus);
        PARTICLES.register(bus);
    }

    private GroveRegistry() {}
}
