package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Every sound of the Necro arsenal. The files are listed in assets/necromancy/sounds.json. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NecromancyMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> SWING_LIGHT = sound("swing_light");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWING_HEAVY = sound("swing_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> HIT = sound("hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRAVE_GRIP = sound("grave_grip");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_DRAIN = sound("soul_drain");
    public static final DeferredHolder<SoundEvent, SoundEvent> BONE_BURST = sound("bone_burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROT_CURSE = sound("rot_curse");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRAVE_CALL = sound("grave_call");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERROR = sound("terror");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_COLLECT = sound("soul_collect");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOW_DRAW = sound("bow_draw");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOW_SHOOT = sound("bow_shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROSSBOW_LOAD = sound("crossbow_load");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROSSBOW_SHOOT = sound("crossbow_shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_ARROW = sound("soul_arrow");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHIELD_BLOCK = sound("shield_block");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_EQUIP = sound("armor_equip");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_DODGE = sound("armor_dodge");
    public static final DeferredHolder<SoundEvent, SoundEvent> WING_FLAP = sound("wing_flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_LUCK = sound("tool_luck");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROD_CAST = sound("rod_cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRATE_OPEN = sound("crate_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRATE_CLOSE = sound("crate_close");

    // Signature abilities of the Inferno and Knight sets
    public static final DeferredHolder<SoundEvent, SoundEvent> SWING_FIRE = sound("swing_fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> HELLFIRE = sound("hellfire");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOID_PULL = sound("void_pull");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOD_RAGE = sound("blood_rage");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEEP_FREEZE = sound("deep_freeze");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENOM_CLOUD = sound("venom_cloud");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROYAL_SMITE = sound("royal_smite");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLESSING = sound("blessing");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_THROW = sound("star_throw");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name)));
    }

    /** Plays a sound at an entity for everyone nearby, with a slightly different pitch each time. Call it on the server. */
    public static void play(Entity at, DeferredHolder<SoundEvent, SoundEvent> sound, float volume) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(), sound.get(), SoundSource.PLAYERS, volume, .92f + at.level().random.nextFloat() * .16f);
    }
}
