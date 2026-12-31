package com.abdur.necromancy.client.boss;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModBosses;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client side of the bosses: renderers only; all behaviour runs on the server. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class BossClient {
    private BossClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModBosses.FROST_QUEEN.get(), context -> new BossRenderer<>(context, "frost_queen", 1.2f));
        event.registerEntityRenderer(ModBosses.PROJECTILE.get(), BossProjectileRenderer::new);
        event.registerEntityRenderer(ModBosses.ICE_MIRROR.get(),
                context -> new BlockShapeRenderer<>(context, Blocks.PACKED_ICE.defaultBlockState(), 1.3f, .2f, 1, 0));
    }
}
