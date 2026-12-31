package com.abdur.necromancy.boss;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * An ability of a boss.
 *
 * @param id      also the key of its numbers in {@link BossTuning}
 * @param anim    name of the model animation, without the "animation.&lt;boss&gt;." prefix
 * @param impact  ticks into that animation where the blow lands, so it can be lined up with the warning
 * @param usable  extra condition for the boss to pick it
 * @param script  fills the timeline of one cast
 */
public record BossAbility(String id, String anim, int impact, Predicate<BossEntity> usable, Consumer<Cast> script) {
    public BossAbility(String id, String anim, int impact, Consumer<Cast> script) {
        this(id, anim, impact, boss -> true, script);
    }

    public BossTuning.Move numbers() {
        return BossTuning.move(id);
    }
}
