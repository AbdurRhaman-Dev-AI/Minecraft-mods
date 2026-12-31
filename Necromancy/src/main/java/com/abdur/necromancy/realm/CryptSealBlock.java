package com.abdur.necromancy.realm;

import com.abdur.necromancy.boss.FrostQueen;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** The seal in the crypt: touching it wakes the queen's shade. */
public class CryptSealBlock extends ThroneBlock {
    public CryptSealBlock(Supplier<Act> act, Properties properties) {
        super(act, properties);
    }

    @Override
    protected Component touch(ServerLevel level, BlockPos pos) {
        return ThroneBlock.wake(level, pos, act(), 8, boss -> {
            if (boss instanceof FrostQueen queen)
                queen.makeShade();
        });
    }
}
