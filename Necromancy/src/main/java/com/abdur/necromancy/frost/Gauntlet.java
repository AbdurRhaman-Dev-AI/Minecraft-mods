package com.abdur.necromancy.frost;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.FrostCastle;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModFrost;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * The golem gauntlet on the ice bridge to the castle, fought once per world: halfway across, the castle doors freeze
 * shut and three small waves of frost golems wake between the traveller and the gate.
 */
final class Gauntlet {
    private static final String TAG = "necromancy_bridge_golem", DONE = "gauntlet";
    /** The golems of each wave: how many, and their form. Never more than two at once. */
    private static final int[][] WAVES = {{2, 0}, {2, 0}, {1, 1}};
    /** Ticks with nobody by the bridge before the golems go back to sleep. */
    private static final int PATIENCE = 200;

    private static int wave = -1, away;

    private Gauntlet() {
    }

    static void clear() {
        wave = -1;
        away = 0;
    }

    /** Called every ten ticks for the frost realm. */
    static void tick(ServerLevel level) {
        FrostData data = FrostData.of(level.getServer());
        BlockPos arena = RealmSites.arena(level, Act.FROST);
        if (data.done(DONE) || arena == null)
            return;
        List<ServerPlayer> near = level.players().stream().filter(p -> p.isAlive() && !p.isSpectator()
                && Math.abs(p.getX() - arena.getX()) < 24 && p.getZ() - arena.getZ() > 20 && p.getZ() - arena.getZ() < 90
                && Math.abs(p.getY() - arena.getY()) < 16).toList();
        if (wave < 0) {
            if (level.getDifficulty() == Difficulty.PEACEFUL || near.stream().noneMatch(p -> onBridge(p, arena)))
                return;
            // Somebody already inside, fighting the queen perhaps, is not to be shut in
            if (level.players().stream().anyMatch(p -> !p.isSpectator() && flat(p, arena) < FrostCastle.RADIUS * FrostCastle.RADIUS))
                return;
            golems(level, arena).forEach(RealmCreature::discard);
            doors(level, arena, true);
            wave = 0;
            away = 0;
            say(near, "frost.necromancy.bridge.wake", ChatFormatting.AQUA);
            say(near, "frost.necromancy.bridge.queen", ChatFormatting.AQUA);
            spawn(level, arena, near);
            return;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL || near.isEmpty() && (away += 10) >= PATIENCE) {
            golems(level, arena).forEach(RealmCreature::discard);
            doors(level, arena, false);
            clear();
            return;
        }
        if (near.isEmpty())
            return;
        away = 0;
        List<RealmCreature> alive = golems(level, arena);
        for (RealmCreature golem : alive)
            if (golem.getY() < arena.getY() - 3)
                golem.teleportTo(arena.getX() + .5, arena.getY() + 1, arena.getZ() + 37.5);
        if (!alive.isEmpty())
            return;
        if (++wave < WAVES.length) {
            spawn(level, arena, near);
            return;
        }
        clear();
        data.done(DONE, true);
        doors(level, arena, false);
        say(near, "frost.necromancy.bridge.open", ChatFormatting.GOLD);
    }

    private static boolean onBridge(ServerPlayer player, BlockPos arena) {
        double z = player.getZ() - arena.getZ();
        return Math.abs(player.getX() - arena.getX() - .5) < 4 && z > 40 && z < 58
                && player.getY() >= arena.getY() && player.getY() < arena.getY() + 6;
    }

    private static double flat(ServerPlayer player, BlockPos at) {
        double x = player.getX() - at.getX(), z = player.getZ() - at.getZ();
        return x * x + z * z;
    }

    private static List<RealmCreature> golems(ServerLevel level, BlockPos arena) {
        AABB bridge = new AABB(arena).inflate(100, 80, 100);
        return level.getEntitiesOfClass(RealmCreature.class, bridge, c -> c.isAlive() && c.getTags().contains(TAG));
    }

    private static void spawn(ServerLevel level, BlockPos arena, List<ServerPlayer> near) {
        int count = WAVES[wave][0];
        for (int i = 0; i < count; i++) {
            RealmCreature golem = ModFrost.FROST_GOLEM.get().create(level);
            if (golem == null)
                continue;
            double x = arena.getX() + .5 + (count == 1 ? 0 : i == 0 ? -1.1 : 1.1), y = arena.getY() + 1, z = arena.getZ() + 35.5;
            golem.moveTo(x, y, z, 0, 0);
            golem.finalizeSpawn(level, level.getCurrentDifficultyAt(arena), MobSpawnType.EVENT, null);
            golem.setForm(WAVES[wave][1]);
            golem.setPersistenceRequired();
            golem.addTag(TAG);
            golem.setTarget(near.get(level.random.nextInt(near.size())));
            level.addFreshEntity(golem);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                    x, y + 2, z, 80, 1, 1.5, 1, .1);
        }
        level.playSound(null, arena.offset(0, 2, 35), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3, .5f);
        say(near, "frost.necromancy.bridge.wave", ChatFormatting.GRAY, wave + 1, WAVES.length);
    }

    /** Ice across the gate arch; only the open air is filled and only that ice is taken away again. */
    private static void doors(ServerLevel level, BlockPos arena, boolean shut) {
        for (int x = -3; x <= 3; x++)
            for (int up = 1; up <= 6; up++) {
                BlockPos at = arena.offset(x, up, FrostCastle.RADIUS);
                if (shut && level.getBlockState(at).isAir())
                    level.setBlock(at, Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
                else if (!shut && level.getBlockState(at).is(Blocks.PACKED_ICE)) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.sendParticles(ParticleTypes.SNOWFLAKE, at.getX() + .5, at.getY() + .5, at.getZ() + .5, 6, .4, .4, .4, .08);
                }
            }
    }

    private static void say(List<ServerPlayer> players, String key, ChatFormatting colour, Object... with) {
        for (ServerPlayer player : players)
            player.sendSystemMessage(Component.translatable(key, with).withStyle(colour));
    }
}
