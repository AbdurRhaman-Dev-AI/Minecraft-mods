package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.client.arsenal.NecroRenderers;
import com.abdur.necromancy.registry.ModSounds;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

/** The four pieces of a set share one model. The wings on a model belong to the chestplate. */
public class NecroArmor extends ArmorItem implements GeoItem {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String model;
    private final Theme theme;

    public NecroArmor(Holder<ArmorMaterial> material, Type type, Theme theme, Properties properties) {
        this(material, type, theme, theme.id() + "_armor", properties);
    }

    protected NecroArmor(Holder<ArmorMaterial> material, Type type, Theme theme, String model, Properties properties) {
        super(material, type, properties);
        this.theme = theme;
        this.model = model;
    }

    public Theme theme() {
        return theme;
    }

    public String modelName() {
        return model;
    }

    /** Whether this piece counts for the full set of that colour. */
    protected boolean belongsTo(Theme set) {
        return set == theme;
    }

    /** The colour of the first piece someone wears, from the feet up. */
    public static Theme theme(LivingEntity entity) {
        for (ItemStack stack : entity.getArmorSlots())
            if (stack.getItem() instanceof NecroArmor armor)
                return armor.theme;
        return Theme.NECRO;
    }

    /** The set someone wears completely, or null. */
    @Nullable
    public static Theme set(LivingEntity entity) {
        Theme set = null;
        for (ItemStack stack : entity.getArmorSlots()) { // the boots come first and always have one colour
            if (!(stack.getItem() instanceof NecroArmor armor) || set != null && !armor.belongsTo(set))
                return null;
            if (set == null)
                set = armor.theme;
        }
        return set;
    }

    /** How many pieces of any set someone wears, 0 to 4. */
    public static int pieces(LivingEntity entity) {
        int count = 0;
        for (ItemStack stack : entity.getArmorSlots())
            if (stack.getItem() instanceof NecroArmor)
                count++;
        return count;
    }

    /** The complete green Necro set. */
    public static boolean fullSet(LivingEntity entity) {
        return set(entity) == Theme.NECRO;
    }

    /** Necro, Inferno and Seraph chestplates have wings. */
    protected boolean flaps() {
        return getType() == Type.CHESTPLATE && (theme == Theme.NECRO || theme == Theme.INFERNO || theme == Theme.SERAPH);
    }

    /** The wing sound, in time with the flap animation. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide && flaps() && entity.tickCount % 16 == 0 && entity instanceof Player player && player.getItemBySlot(EquipmentSlot.CHEST) == stack
                && !player.onGround() && !player.isPassenger() && !player.isInWater() && (player.fallDistance > .5f || player.getAbilities().flying))
            ModSounds.play(player, ModSounds.WING_FLAP, .3f);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = loop("idle"), walk = loop("walk"), fly = loop("fly"), glide = loop("glide"), fold = RawAnimation.begin().thenPlayAndHold("animation." + model + ".fold");
        controllers.add(new AnimationController<>(this, "wings", 5, state -> {
            Entity wearer = state.getData(DataTickets.ENTITY);
            if (wearer == null)
                return state.setAndContinue(idle);
            if (this instanceof Wings && wearer instanceof LivingEntity flyer && flyer.isFallFlying())
                return state.setAndContinue(glide);
            if (wearer.isCrouching())
                return state.setAndContinue(fold);
            if (!wearer.onGround() && !wearer.isPassenger() && !wearer.isInWater())
                return state.setAndContinue(fly);
            return state.setAndContinue(wearer instanceof LivingEntity living && living.walkAnimation.speed() > 0.05F ? walk : idle);
        }));
    }

    private RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop("animation." + model + "." + name);
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(NecroRenderers.armor(model));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** Worn instead of a chestplate. Glides like an elytra. */
    public static class Wings extends NecroArmor {
        private final Theme second;

        public Wings(Holder<ArmorMaterial> material, String model, Theme first, Theme second, Properties properties) {
            super(material, Type.CHESTPLATE, first, model, properties);
            this.second = second;
        }

        @Override
        protected boolean belongsTo(Theme set) {
            return super.belongsTo(set) || set == second;
        }

        @Override
        protected boolean flaps() {
            return true;
        }

        @Override
        public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
            return stack.getDamageValue() < stack.getMaxDamage() - 1;
        }

        @Override
        public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
            if (!entity.level().isClientSide && (flightTicks + 1) % 10 == 0) {
                if ((flightTicks + 1) % 20 == 0)
                    stack.hurtAndBreak(1, entity, EquipmentSlot.CHEST);
                entity.gameEvent(net.minecraft.world.level.gameevent.GameEvent.ELYTRA_GLIDE);
            }
            return true;
        }
    }
}
