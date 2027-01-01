package com.abdur.necromancy.client.demonworld;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModDemon;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

/** Red motes of light rising from the rivers and lakes of the Demon Realm. */
@EventBusSubscriber(value = Dist.CLIENT, modid = NecromancyMod.MODID)
public final class DemonworldGlow {
    private static final DustParticleOptions MOTE = new DustParticleOptions(new Vector3f(1f, .16f, .08f), 1.3f);
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    private DemonworldGlow() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null || game.player == null || game.isPaused() || game.level.dimension() != ModDemon.DEMON_REALM)
            return;
        if ((game.level.getGameTime() & 1L) != 0L)
            return;
        int count = switch (game.options.particles().get()) {
            case ALL -> 6;
            case DECREASED -> 3;
            case MINIMAL -> 0;
        };
        if (count == 0)
            return;
        RandomSource random = game.level.random;
        for (int i = 0; i < count; i++) {
            int x = game.player.getBlockX() + random.nextInt(49) - 24, z = game.player.getBlockZ() + random.nextInt(49) - 24;
            POS.set(x, game.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
            if (game.level.getFluidState(POS).is(FluidTags.WATER))
                game.level.addParticle(MOTE, x + random.nextDouble(), POS.getY() + 1.05, z + random.nextDouble(), 0, .02, 0);
        }
    }
}
