package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.arsenal.Theme;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Small values stored on entities. */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, NecromancyMod.MODID);

    /** Souls a player has collected. Saved with the player, lost on death. */
    public static final Supplier<AttachmentType<Integer>> SOULS = ATTACHMENTS.register("souls", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());
    /** Game time until which Grave Grip can't hold this entity again. */
    public static final Supplier<AttachmentType<Long>> GRIP_IMMUNE_UNTIL = ATTACHMENTS.register("grip_immune_until", () -> AttachmentType.builder(() -> 0L).build());
    public static final Supplier<AttachmentType<Combat>> COMBAT = ATTACHMENTS.register("combat", () -> AttachmentType.builder(Combat::new).build());

    /** The set whose ability hit this entity last. Its effects glow in that colour. */
    public static final Supplier<AttachmentType<Theme>> THEME = ATTACHMENTS.register("theme", () -> AttachmentType.builder(() -> Theme.NECRO).build());

    /** Keeps fast clicking and sweep attacks from rolling many abilities at once. */
    public static final class Combat {
        public long lastRoll = -1;
        public long nextAbility;
    }

    private ModAttachments() {
    }
}
