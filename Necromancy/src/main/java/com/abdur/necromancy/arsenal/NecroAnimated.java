package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.client.arsenal.NecroRenderers;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;

/** Shared animation code for every held item. The model name equals the item's registry name. */
public interface NecroAnimated extends GeoItem {
    String[] ONCE = {"attack", "cast", "block", "release", "fire"};
    String[] HOLD = {"draw", "load"};

    String modelName();

    default Theme theme() {
        return Theme.of(modelName());
    }

    /** Weapons and tools can trigger a random {@link Ability} when they hit something. */
    default boolean rollsAbilities() {
        return false;
    }

    /** The ability this item triggers more often than the others. */
    @Nullable
    default Ability favourite() {
        return null;
    }

    default RawAnimation anim(String name) {
        return RawAnimation.begin().thenLoop("animation." + modelName() + "." + name);
    }

    @Override
    default void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = anim("idle");
        RawAnimation loaded = anim("loaded");
        AnimationController<NecroAnimated> main = new AnimationController<>(this, "main", 0, state -> {
            ItemStack stack = state.getData(DataTickets.ITEMSTACK);
            boolean charged = stack != null && stack.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(stack);
            return state.setAndContinue(charged ? loaded : idle);
        });
        for (String name : ONCE)
            main.triggerableAnim(name, RawAnimation.begin().thenPlay("animation." + modelName() + "." + name));
        for (String name : HOLD)
            main.triggerableAnim(name, RawAnimation.begin().thenPlayAndHold("animation." + modelName() + "." + name));
        controllers.add(main);
    }

    /** Starts an animation for everyone who can see the holder. Only does something on the server. */
    default void play(LivingEntity holder, ItemStack stack, String name) {
        if (holder.level() instanceof ServerLevel level)
            triggerAnim(holder, GeoItem.getOrAssignId(stack, level), "main", name);
    }

    default void stop(LivingEntity holder, ItemStack stack, String name) {
        if (holder.level() instanceof ServerLevel level)
            stopTriggeredAnim(holder, GeoItem.getOrAssignId(stack, level), "main", name);
    }

    @Override
    default void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(NecroRenderers.item((Item & NecroAnimated) this));
    }
}
