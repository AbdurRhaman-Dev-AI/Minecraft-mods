package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.entity.HellWolfEntity;
import com.abdur.necromancy.registry.ModAttachments;
import com.abdur.necromancy.registry.ModEffects;
import com.abdur.necromancy.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/** Rolls the abilities, counts souls, and handles the armor and shield powers. */
public final class SoulCombat {
    /** Change these to balance the mod. */
    public static final float ABILITY_CHANCE = .25f;
    public static final int SOULS_FOR_ABILITY = 10;
    public static final int ABILITY_COOLDOWN = 20;
    public static final float DODGE_PER_PIECE = .025f;
    public static final float SHIELD_GRIP_CHANCE = .25f;
    public static final float WOLF_BONUS = 1.5f;

    private SoulCombat() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SoulCombat::onHit);
        NeoForge.EVENT_BUS.addListener(SoulCombat::onKill);
        NeoForge.EVENT_BUS.addListener(SoulCombat::onHeal);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, SoulCombat::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(SoulCombat::onShieldBlock);
        NeoForge.EVENT_BUS.addListener(SoulCombat::onChangeTarget);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> SoulArrows.tick());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> SoulArrows.clear());
    }

    /** The Necro weapon behind this damage: a direct player hit or an arrow shot from a Necro bow. */
    @Nullable
    private static NecroAnimated weapon(DamageSource source) {
        if (!source.is(DamageTypes.PLAYER_ATTACK) && !(source.getDirectEntity() instanceof AbstractArrow) && !(source.getDirectEntity() instanceof ThrownStar))
            return null;
        ItemStack stack = source.getWeaponItem();
        return stack != null && stack.getItem() instanceof NecroAnimated item && item.rollsAbilities() ? item : null;
    }

    private static void onHit(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        if (event.getNewDamage() <= 0 || target == source.getEntity() || !(source.getEntity() instanceof ServerPlayer user))
            return;
        NecroAnimated weapon = weapon(source);
        if (weapon == null)
            return;
        ModAttachments.Combat combat = user.getData(ModAttachments.COMBAT);
        long now = user.level().getGameTime();
        if (combat.lastRoll == now)
            return; // one roll per swing, even when a sweep hits a whole group
        combat.lastRoll = now;
        ModSounds.play(target, ModSounds.HIT, .7f);
        if (!target.isAlive() || source.getDirectEntity() == user && user.getAttackStrengthScale(.5f) < .9f)
            return;
        boolean charged = user.getData(ModAttachments.SOULS) >= SOULS_FOR_ABILITY;
        if (!charged && (now < combat.nextAbility || user.getRandom().nextFloat() >= ABILITY_CHANCE))
            return;
        combat.nextAbility = now + ABILITY_COOLDOWN;
        if (charged)
            user.setData(ModAttachments.SOULS, 0);
        // Run it after this hit is completely finished
        user.server.tell(new TickTask(user.server.getTickCount(), () -> {
            if (target.isAlive() && user.isAlive() && target.level() == user.level())
                trigger(user, target, Ability.roll(user, target, weapon.favourite(), weapon.theme()), weapon.theme());
        }));
    }

    public static void trigger(ServerPlayer user, LivingEntity target, Ability ability, Theme theme) {
        ability.trigger(user, target, theme);
        user.displayClientMessage(ability.title().copy().withStyle(theme.bright, ChatFormatting.BOLD), true);
    }

    private static void onKill(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer user) || victim == user || victim instanceof GraveServant)
            return;
        ItemStack stack = event.getSource().getWeaponItem();
        if (stack == null || !(stack.getItem() instanceof NecroAnimated item) || !item.rollsAbilities())
            return;
        int before = user.getData(ModAttachments.SOULS), souls = Math.min(SOULS_FOR_ABILITY, before + 1);
        user.setData(ModAttachments.SOULS, souls);
        user.displayClientMessage((souls == SOULS_FOR_ABILITY ? Component.translatable("message.necromancy.souls_full")
                : Component.translatable("message.necromancy.souls", souls, SOULS_FOR_ABILITY)).withStyle(item.theme().bright), true);
        ServerLevel level = user.serverLevel();
        level.sendParticles(item.theme().ghost(), victim.getX(), victim.getY(.7), victim.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(item.theme().spark(), victim.getX(), victim.getY(.5), victim.getZ(), 8, .3, .4, .3, .04);
        if (souls > before)
            ModSounds.play(victim, ModSounds.SOUL_COLLECT, .5f);
    }

    private static void onHeal(LivingHealEvent event) {
        if (event.getEntity().hasEffect(ModEffects.ROT_CURSE))
            event.setAmount(event.getAmount() * .5f);
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        if (!(target.level() instanceof ServerLevel level) || source.getEntity() == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return;
        if (source.getEntity() instanceof HellWolfEntity wolf && wolf.getOwner() != null && NecroArmor.fullSet(wolf.getOwner()))
            event.setAmount(event.getAmount() * WOLF_BONUS);
        int pieces = NecroArmor.pieces(target);
        if (pieces > 0 && target.invulnerableTime <= 10 && target.getRandom().nextFloat() < pieces * DODGE_PER_PIECE) {
            event.setCanceled(true);
            target.invulnerableTime = 20;
            level.sendParticles(NecroArmor.theme(target).smoke(), target.getX(), target.getY(.5), target.getZ(), 24, .35, .5, .35, .03);
            ModSounds.play(target, ModSounds.ARMOR_DODGE, .8f);
        }
    }

    private static void onShieldBlock(LivingShieldBlockEvent event) {
        LivingEntity holder = event.getEntity();
        if (holder.level().isClientSide || !event.getBlocked() || !(holder.getUseItem().getItem() instanceof NecroItems.Shield shield))
            return;
        ModSounds.play(holder, ModSounds.SHIELD_BLOCK, .9f);
        if (event.getDamageSource().getDirectEntity() instanceof LivingEntity attacker && attacker != holder && holder.getRandom().nextFloat() < SHIELD_GRIP_CHANCE && Ability.canGrip(attacker))
            Ability.grip(attacker, holder, shield.theme());
    }

    private static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity mob = event.getEntity(), target = event.getNewAboutToBeSetTarget();
        if (target == null)
            return;
        boolean afraid = mob.hasEffect(ModEffects.TERROR);
        boolean fooled = target instanceof ServerPlayer && mob.getType().is(EntityTypeTags.UNDEAD) && !mob.getType().is(Tags.EntityTypes.BOSSES)
                && !(mob instanceof GraveServant) && mob.getLastHurtByMob() != target && NecroArmor.fullSet(target);
        if (afraid || fooled)
            event.setNewAboutToBeSetTarget(null);
    }
}
