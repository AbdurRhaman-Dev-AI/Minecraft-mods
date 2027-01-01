package com.abdur.necromancy.client;

import com.abdur.necromancy.overworld.EarlyLowSpecConfig;
import com.abdur.necromancy.registry.ModParticles;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Gently spawns biome- and texture-matched falling leaf particles below exposed canopies.
 * Designed for low-spec / 8 GB RAM PCs: zero per-tick allocations, automatic low-FPS pause,
 * and Sodium-safe texture sampling via {@code ResourceManager} (never {@code getOriginalImage()}).
 */
public final class FallingLeavesHandler {

    private static final int DEFAULT_LEAF_ARGB = 0xFF68A844;
    private static final int MAX_CACHE_SIZE = 256;
    private static final float SPAWN_CHANCE = 0.18F;
    private static final int MIN_FPS_THRESHOLD = 25;
    private static final boolean LOW_RAM = EarlyLowSpecConfig.isLowRamJvm();

    private static final Map<Block, Integer> TEXTURE_COLOR_CACHE = new HashMap<>();
    private static final BlockPos.MutableBlockPos PROBE_POS = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos BELOW_POS = new BlockPos.MutableBlockPos();

    private FallingLeavesHandler() {
    }

    public static void clearColorCache() {
        TEXTURE_COLOR_CACHE.clear();
    }

    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clearColorCache();
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        ParticleStatus particleStatus = mc.options.particles().get();
        if (particleStatus == ParticleStatus.MINIMAL) {
            return;
        }
        int fps = mc.getFps();
        if (fps > 0 && fps < MIN_FPS_THRESHOLD) {
            return;
        }

        int probes = (particleStatus == ParticleStatus.DECREASED || LOW_RAM) ? 4 : 8;
        RandomSource rng = level.getRandom();
        int px = Mth.floor(mc.player.getX());
        int py = Mth.floor(mc.player.getY());
        int pz = Mth.floor(mc.player.getZ());

        for (int i = 0; i < probes; i++) {
            int x = px + rng.nextInt(33) - 16;
            int y = py + rng.nextInt(18) - 3;
            int z = pz + rng.nextInt(33) - 16;
            PROBE_POS.set(x, y, z);

            BlockState state = level.getBlockState(PROBE_POS);
            // Skip vanilla cherry leaves since CherryLeavesBlock already spawns petal particles
            if (!state.is(BlockTags.LEAVES) || state.is(Blocks.CHERRY_LEAVES)) {
                continue;
            }
            BELOW_POS.set(x, y - 1, z);
            if (!level.isEmptyBlock(BELOW_POS)) {
                continue;
            }
            if (rng.nextFloat() >= SPAWN_CHANCE) {
                continue;
            }

            int rgb = resolveLeafColor(mc, level, state, PROBE_POS);
            float jitter = 0.94F + rng.nextFloat() * 0.12F;
            float r = Mth.clamp(((rgb >> 16) & 0xFF) / 255.0F * jitter, 0.0F, 1.0F);
            float g = Mth.clamp(((rgb >> 8) & 0xFF) / 255.0F * jitter, 0.0F, 1.0F);
            float b = Mth.clamp((rgb & 0xFF) / 255.0F * jitter, 0.0F, 1.0F);

            double sx = x + 0.1D + rng.nextDouble() * 0.8D;
            double sy = y - 0.05D;
            double sz = z + 0.1D + rng.nextDouble() * 0.8D;
            level.addParticle(
                    ColorParticleOption.create(ModParticles.FALLING_LEAF.get(), r, g, b),
                    sx, sy, sz,
                    0.0D, 0.0D, 0.0D
            );
        }
    }

    private static int resolveLeafColor(Minecraft mc, ClientLevel level, BlockState state, BlockPos pos) {
        int tint = mc.getBlockColors().getColor(state, level, pos, 0);
        if (tint != -1 && (tint & 0xFFFFFF) != 0xFFFFFF) {
            return tint;
        }
        Block block = state.getBlock();
        Integer cached = TEXTURE_COLOR_CACHE.get(block);
        if (cached != null) {
            return cached;
        }
        int sampled = sampleLeafTextureColor(mc, state);
        if (TEXTURE_COLOR_CACHE.size() >= MAX_CACHE_SIZE) {
            TEXTURE_COLOR_CACHE.clear();
        }
        TEXTURE_COLOR_CACHE.put(block, sampled);
        return sampled;
    }

    /**
     * Reads the leaf PNG directly through {@link net.minecraft.server.packs.resources.ResourceManager}
     * because Sodium frees {@code SpriteContents.getOriginalImage()} after atlas upload.
     * {@link NativeImage#getPixelRGBA(int, int)} returns packed ABGR in Minecraft 1.21.1.
     */
    private static int sampleLeafTextureColor(Minecraft mc, BlockState state) {
        try {
            TextureAtlasSprite sprite = mc.getBlockRenderer().getBlockModelShaper().getBlockModel(state).getParticleIcon(ModelData.EMPTY);
            ResourceLocation spriteName = sprite.contents().name();
            ResourceLocation texLoc = spriteName.withPath(p -> "textures/" + p + ".png");
            Optional<Resource> res = mc.getResourceManager().getResource(texLoc);
            if (res.isEmpty()) {
                return DEFAULT_LEAF_ARGB;
            }
            try (InputStream in = res.get().open(); NativeImage image = NativeImage.read(in)) {
                int w = image.getWidth();
                int h = image.getHeight();
                long sumR = 0L;
                long sumG = 0L;
                long sumB = 0L;
                int count = 0;
                for (int py = 0; py < h; py++) {
                    for (int px = 0; px < w; px++) {
                        int abgr = image.getPixelRGBA(px, py);
                        if (FastColor.ABGR32.alpha(abgr) >= 128) {
                            sumR += FastColor.ABGR32.red(abgr);
                            sumG += FastColor.ABGR32.green(abgr);
                            sumB += FastColor.ABGR32.blue(abgr);
                            count++;
                        }
                    }
                }
                if (count == 0) {
                    return DEFAULT_LEAF_ARGB;
                }
                return FastColor.ARGB32.color(255, (int) (sumR / count), (int) (sumG / count), (int) (sumB / count));
            }
        } catch (IOException | RuntimeException e) {
            return DEFAULT_LEAF_ARGB;
        }
    }
}
