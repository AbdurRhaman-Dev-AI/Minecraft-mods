package com.abdur.lastremains.animation;

import net.minecraft.util.Mth;

/**
 * Lightweight settling animation curve for newly spawned corpses.
 */
public final class CorpseAnimation {
    public static final int SETTLE_DURATION_TICKS = 20;

    private CorpseAnimation() {
    }

    /**
     * Returns eased progress in {@code [0..1]} with a subtle bounce near impact.
     * At {@code t = 0} the corpse begins falling; at {@code t >= 20} it rests in its final pose.
     */
    public static float getSettleProgress(int animTicks, float partialTick) {
        float t = Mth.clamp((animTicks + partialTick) / (float) SETTLE_DURATION_TICKS, 0.0F, 1.0F);
        if (t >= 1.0F) {
            return 1.0F;
        }
        // Fast ease-in drop with a gentle settling rebound
        float fall;
        if (t < 0.72F) {
            float u = t / 0.72F;
            fall = u * u * 1.04F;
        } else {
            float u = (t - 0.72F) / 0.28F;
            fall = 1.04F - 0.04F * (float) Math.sin(u * Math.PI * 0.5F);
        }
        return Mth.clamp(fall, 0.0F, 1.04F);
    }

    public static boolean shouldEmitImpactDust(int animTicks) {
        return animTicks >= 10 && animTicks <= 15;
    }
}
