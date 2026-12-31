package com.abdur.necromancy.realm;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Three further villages for each of the first three realms, each its own shape: a small hamlet round a well, a large
 * market town and a watch post. They share their act's building blocks and people.
 */
public final class MoreVillages {
    private static final String[] NAMES = {"village_hamlet", "village_market", "village_watch"};

    private MoreVillages() {
    }

    public static void register() {
        for (String act : new String[] {"frost", "demon", "ancient"}) {
            Outposts.register(act,
                    new Outposts.Site(NAMES[0], 430, 0, (brush, floor) -> build(brush, act, 0)),
                    new Outposts.Site(NAMES[1], 490, .34, (brush, floor) -> build(brush, act, 1)),
                    new Outposts.Site(NAMES[2], 540, .67, (brush, floor) -> build(brush, act, 2)));
        }
    }

    private static Act act(String id) {
        return Act.all().stream().filter(a -> a.id().equals(id)).findFirst().orElseThrow();
    }

    private static void build(Brush brush, String id, int kind) {
        Village.Plan base = act(id).village().get();
        List<Village.Home> homes = new ArrayList<>(base.homes());
        if (kind == 0)
            homes = homes.subList(0, Math.min(2, homes.size()));
        else if (kind == 1)
            // The town has a second house for two of its trades
            homes.addAll(List.copyOf(homes.subList(0, Math.min(3, homes.size()))));
        else
            homes = new ArrayList<>(List.of(homes.get(homes.size() - 1), homes.get(1)));
        Village.build(brush, new Village.Plan(base.wall(), base.beam(), base.roof(), base.ridge(), base.floor(), base.path(),
                base.foundation(), base.window(), base.door(), base.bed(), base.fence(), base.lamp(), homes, (b, floor) -> {
                    if (id.equals("demon"))
                        com.abdur.necromancy.demonworld.DemonTown.build(b, floor);
                    if (RealmTown.has(id))
                        RealmTown.queue(b, id, floor);
                    if (kind == 0)
                        well(b, base, floor);
                    else if (kind == 1)
                        market(b, base, floor);
                    else
                        tower(b, base, floor);
                }));
    }

    private static void well(Brush brush, Village.Plan plan, int floor) {
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                boolean rim = Math.abs(x) == 2 || Math.abs(z) == 2;
                brush.set(x, floor, z, rim ? plan.path() : Blocks.WATER.defaultBlockState());
                brush.set(x, floor - 1, z, plan.foundation());
                if (rim)
                    brush.set(x, floor + 1, z, plan.wall());
            }
        for (int[] post : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}})
            brush.fill(post[0], post[0], floor + 2, floor + 3, post[1], post[1], plan.fence());
        brush.fill(-2, 2, floor + 4, floor + 4, -2, 2, plan.ridge());
        brush.set(0, floor + 3, 0, plan.lamp());
    }

    /** Four covered stalls with goods on the counters, and a lamp post between them. */
    private static void market(Brush brush, Village.Plan plan, int floor) {
        BlockState[] goods = {Blocks.BARREL.defaultBlockState(), Blocks.HAY_BLOCK.defaultBlockState(),
                Blocks.PUMPKIN.defaultBlockState(), Blocks.MELON.defaultBlockState()};
        int stall = 0;
        for (int[] at : new int[][] {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            for (int x : new int[] {-1, 1})
                for (int z : new int[] {-1, 1})
                    brush.fill(at[0] + x, at[0] + x, floor + 1, floor + 2, at[1] + z, at[1] + z, plan.fence());
            brush.fill(at[0] - 1, at[0] + 1, floor + 3, floor + 3, at[1] - 1, at[1] + 1, stall % 2 == 0 ? plan.ridge() : plan.wall());
            brush.set(at[0], floor + 1, at[1], goods[stall]);
            stall++;
        }
        brush.fill(0, 0, floor + 1, floor + 3, 0, 0, plan.fence());
        brush.set(0, floor + 4, 0, plan.lamp());
    }

    /** A tower to climb and look for the next landmark from, with a few supplies at the top. */
    private static void tower(Brush brush, Village.Plan plan, int floor) {
        int top = floor + 12;
        for (int[] post : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}})
            brush.fill(post[0], post[0], floor + 1, top + 3, post[1], post[1], plan.beam());
        brush.fill(0, 0, floor + 1, top, -1, -1, plan.wall());
        brush.fill(-3, 3, top, top, -3, 3, plan.floor());
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        brush.fill(0, 0, floor + 1, top, 0, 0, ladder);
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 3; z++)
                if (Math.abs(x) == 3 ^ Math.abs(z) == 3)
                    brush.set(x, top + 1, z, plan.fence());
        brush.fill(-3, 3, top + 4, top + 4, -3, 3, plan.ridge());
        brush.set(0, top + 3, 0, plan.lamp());
        brush.set(2, top + 1, 2, Blocks.CHEST.defaultBlockState());
        BlockPos at = brush.at(2, top + 1, 2);
        if (brush.level().getBlockEntity(at) instanceof ChestBlockEntity chest) {
            chest.setItem(11, new ItemStack(Items.BREAD, 8));
            chest.setItem(13, new ItemStack(Items.EMERALD, 4));
            chest.setItem(15, new ItemStack(Items.TORCH, 16));
        }
    }
}
