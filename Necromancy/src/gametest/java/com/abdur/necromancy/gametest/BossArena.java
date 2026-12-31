package com.abdur.necromancy.gametest;

import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.BossMinion;
import com.abdur.necromancy.boss.BossProjectile;
import com.abdur.necromancy.boss.TempBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntConsumer;
import com.abdur.necromancy.NecromancyMod;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A flat floor of its own, high above the test structure, with the chunks around it kept ticking. */
final class BossArena {
    static final int HALF = 30;
    /** Chunks are kept ticking this far out, so that projectiles flying off the floor still end. */
    private static final int TICKING = HALF + 24;
    /** Ticks the chunks get to start ticking. The test server does not pause between ticks, so loading takes many of them. */
    private static final int LOAD_TICKS = 6000;

    final GameTestHelper helper;
    final ServerLevel level;
    /** The middle block of the floor; creatures stand one block above it. */
    final BlockPos middle;
    private final List<ChunkPos> forced = new ArrayList<>();
    private boolean closed;

    BossArena(GameTestHelper helper) {
        this.helper = helper;
        this.level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        this.middle = helper.absolutePos(BlockPos.ZERO).above(30);
        force();
        floor(Blocks.STONE);
    }

    /** Clears leftover bosses, projectiles, minions, and temporary blocks after forced chunks finish loading. */
    void clearStrays() {
        List<Entity> left = new ArrayList<>();
        level.getAllEntities().forEach(e -> {
            if (e instanceof BossEntity || e instanceof BossProjectile || e instanceof BossMinion)
                left.add(e);
        });
        left.forEach(Entity::discard);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-HALF, 1, -HALF), middle.offset(HALF, 14, HALF)))
            if (level.getBlockState(pos).getBlock() instanceof TempBlock)
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /**
     * A test in an arena of its own. {@code setup} runs once the arena is ready, and what it returns runs every tick after
     * that, counting from 0, until it calls {@code succeed}. A test that runs out of ticks still cleans up its arena.
     */
    static TestFunction test(String name, int ticks, Function<BossArena, IntConsumer> setup) {
        return new TestFunction(name, name, NecromancyMod.MODID + ":empty", Rotation.NONE, ticks + LOAD_TICKS + 20, 0, true, false, 1, 1, true,
                helper -> {
                    BossArena arena = new BossArena(helper);
                    IntConsumer[] step = {null};
                    int[] age = {0};
                    helper.onEachTick(() -> {
                        if (step[0] == null) {
                            if (arena.ready()) {
                                arena.clearStrays();
                                step[0] = setup.apply(arena);
                                age[0] = 0;
                            } else
                                arena.check(++age[0] < LOAD_TICKS, "The arena never started ticking");
                        } else {
                            arena.check(age[0] < ticks, "Not finished after " + ticks + " ticks");
                            step[0].accept(age[0]++);
                        }
                    });
                });
    }

    /** Forces the chunks that are not forced yet, and remembers them: the test framework forces some of its own. */
    private void force() {
        for (int x = (middle.getX() - TICKING) >> 4; x <= (middle.getX() + TICKING) >> 4; x++)
            for (int z = (middle.getZ() - TICKING) >> 4; z <= (middle.getZ() + TICKING) >> 4; z++)
                if (level.setChunkForced(x, z, true))
                    forced.add(new ChunkPos(x, z));
    }

    private void floor(Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-HALF, 0, -HALF), middle.offset(HALF, 0, HALF)))
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    boolean ready() {
        return level.isPositionEntityTicking(middle.offset(-HALF, 1, -HALF)) && level.isPositionEntityTicking(middle.offset(HALF, 1, HALF))
                && level.isPositionEntityTicking(middle.offset(-HALF, 1, HALF)) && level.isPositionEntityTicking(middle.offset(HALF, 1, -HALF));
    }

    /** Feet position at an offset from the middle. */
    Vec3 at(double x, double z) {
        return new Vec3(middle.getX() + .5 + x, middle.getY() + 1, middle.getZ() + .5 + z);
    }

    <T extends BossEntity> T boss(EntityType<T> type, double x, double z) {
        T boss = type.create(level);
        boss.moveTo(at(x, z));
        boss.setAutonomous(false);
        level.addFreshEntity(boss);
        return boss;
    }

    /** A husk that stands still and lives through anything. */
    Husk victim(double x, double z) {
        Husk husk = EntityType.HUSK.create(level);
        husk.moveTo(at(x, z));
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        husk.setHealth(1024);
        level.addFreshEntity(husk);
        return husk;
    }

    AABB volume() {
        return new AABB(middle.offset(-HALF, 0, -HALF)).minmax(new AABB(middle.offset(HALF, 24, HALF)));
    }

    <T extends Entity> List<T> entities(Class<T> type) {
        return level.getEntitiesOfClass(type, volume().inflate(8));
    }

    List<BlockPos> tempBlocks() {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-HALF, 1, -HALF), middle.offset(HALF, 14, HALF)))
            if (level.getBlockState(pos).getBlock() instanceof TempBlock)
                found.add(pos.immutable());
        return found;
    }

    void check(boolean ok, String message) {
        if (!ok) {
            close();
            throw new GameTestAssertException(message);
        }
    }

    /** Takes everything away again. */
    void close() {
        if (closed)
            return;
        closed = true;
        entities(Entity.class).stream().filter(e -> e instanceof BossEntity || e instanceof BossMinion || e instanceof BossProjectile
                || e instanceof Husk || e instanceof ItemEntity || e instanceof net.minecraft.world.entity.ExperienceOrb).forEach(Entity::discard);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-HALF, 1, -HALF), middle.offset(HALF, 14, HALF)))
            if (!level.getBlockState(pos).isAir())
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        floor(Blocks.AIR);
        forced.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
    }
}
