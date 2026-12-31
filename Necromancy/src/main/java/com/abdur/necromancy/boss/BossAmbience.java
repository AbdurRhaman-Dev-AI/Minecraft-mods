package com.abdur.necromancy.boss;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * What always hangs about a boss, made on each player's own game so that it costs the server nothing: two strands of
 * light circling it, motes of its element, and while it casts, power being drawn in from around it.
 */
public final class BossAmbience {
    private static final DustParticleOptions FROST_GLOW = glow(0x78D2FF);
    private static final DustParticleOptions DEMON_GLOW = glow(0xFF4A1E);
    private static final DustParticleOptions ANCIENT_GLOW = glow(0x7DF06A);
    private static final DustParticleOptions VOID_GLOW_1 = glow(0xA04CFF);
    private static final DustParticleOptions VOID_GLOW_2 = glow(0x3CA0FF);
    private static final DustParticleOptions VOID_GLOW_3 = glow(0xFF2A66);
    private static final double MAX_DIST_SQ = 64.0 * 64.0;

    private BossAmbience() {
    }

    private static DustParticleOptions glow(int colour) {
        return new DustParticleOptions(
                new Vector3f((colour >> 16 & 255) / 255f, (colour >> 8 & 255) / 255f, (colour & 255) / 255f), 1.4f);
    }

    /** The boss's colour as 0xRRGGBB. */
    public static int colour(BossEntity boss) {
        return switch (boss.stats.id()) {
            case "frost_queen" -> 0x78D2FF;
            case "demon_general" -> 0xFF4A1E;
            case "ancient_guardian" -> 0x7DF06A;
            default -> boss.phase() == 1 ? 0xA04CFF : boss.phase() == 2 ? 0x3CA0FF : 0xFF2A66;
        };
    }

    private static DustParticleOptions glow(BossEntity boss) {
        return switch (boss.stats.id()) {
            case "frost_queen" -> FROST_GLOW;
            case "demon_general" -> DEMON_GLOW;
            case "ancient_guardian" -> ANCIENT_GLOW;
            default -> boss.phase() == 1 ? VOID_GLOW_1 : boss.phase() == 2 ? VOID_GLOW_2 : VOID_GLOW_3;
        };
    }

    private static ParticleOptions mote(BossEntity boss) {
        return switch (boss.stats.id()) {
            case "frost_queen" -> ParticleTypes.SNOWFLAKE;
            case "demon_general" -> ParticleTypes.FLAME;
            case "ancient_guardian" -> ParticleTypes.HAPPY_VILLAGER;
            default -> ParticleTypes.REVERSE_PORTAL;
        };
    }

    static void tick(BossEntity boss) {
        Level level = boss.level();
        if (level.getNearestPlayer(boss, 64.0) == null)
            return;
        RandomSource random = boss.getRandom();
        DustParticleOptions glow = glow(boss);
        double wide = boss.getBbWidth() * .75 + .8, tall = boss.getBbHeight();
        // Two strands winding up around the body, more of them on the higher levels
        for (int strand = 0; strand < 1 + boss.phase() && !boss.isEcho(); strand++) {
            double turn = boss.tickCount * .13 + strand * Math.PI * 2 / (1 + boss.phase());
            double up = (boss.tickCount * .012 + (double) strand / (1 + boss.phase())) % 1;
            level.addParticle(glow, boss.getX() + Math.cos(turn) * wide, boss.getY() + up * tall, boss.getZ() + Math.sin(turn) * wide, 0, 0, 0);
        }
        if (boss.tickCount % 2 == 0)
            level.addParticle(mote(boss), boss.getX() + (random.nextDouble() - .5) * wide * 2, boss.getY() + random.nextDouble() * tall,
                    boss.getZ() + (random.nextDouble() - .5) * wide * 2, 0, .03, 0);
        if (boss.flag(BossEntity.CASTING | BossEntity.TRANSFORMING))
            for (int i = 0; i < 3; i++) {
                double turn = random.nextDouble() * Math.PI * 2, out = wide + 3, y = boss.getY() + random.nextDouble() * tall * .8;
                double x = boss.getX() + Math.cos(turn) * out, z = boss.getZ() + Math.sin(turn) * out;
                level.addParticle(ParticleTypes.END_ROD, x, y, z, (boss.getX() - x) * .06, (boss.getY() + tall * .6 - y) * .06, (boss.getZ() - z) * .06);
            }
        if (boss.flag(BossEntity.ENRAGED) && boss.tickCount % 3 == 0)
            level.addParticle(ParticleTypes.ANGRY_VILLAGER, boss.getX() + (random.nextDouble() - .5) * wide, boss.getY() + tall,
                    boss.getZ() + (random.nextDouble() - .5) * wide, 0, 0, 0);
    }
}
