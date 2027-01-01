package com.abdur.lastremains.data;

import com.abdur.lastremains.animation.CorpsePose;
import com.abdur.lastremains.config.CorpseConfig;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Persistent metadata describing a dead player's corpse or grave.
 * Uses {@link ResolvableProfile} (the same component as Player Heads) so skins resolve
 * reliably even after the owner logs out or the server restarts.
 */
public final class CorpseData {
    public static final int STAGE_FRESH = 0;
    public static final int STAGE_DECAYED = 1;
    public static final int STAGE_SKELETON = 2;

    private static final UUID ZERO_UUID = new UUID(0L, 0L);

    private UUID corpseId;
    private UUID ownerUuid;
    private String ownerName;
    private ResolvableProfile profile;
    private long deathGameTime;
    private long deathEpochMillis;
    private BlockPos deathPos;
    private ResourceLocation dimensionId;
    private CorpsePose pose;
    private float deathYaw;
    private boolean slimModel;

    public CorpseData(
            UUID corpseId,
            UUID ownerUuid,
            String ownerName,
            ResolvableProfile profile,
            long deathGameTime,
            long deathEpochMillis,
            BlockPos deathPos,
            ResourceLocation dimensionId,
            CorpsePose pose,
            float deathYaw,
            boolean slimModel
    ) {
        this.corpseId = corpseId != null ? corpseId : UUID.randomUUID();
        this.ownerUuid = ownerUuid != null ? ownerUuid : ZERO_UUID;
        this.ownerName = ownerName != null && !ownerName.isBlank() ? ownerName : "Unknown";
        this.profile = profile != null ? profile : new ResolvableProfile(new GameProfile(this.ownerUuid, this.ownerName));
        this.deathGameTime = Math.max(0L, deathGameTime);
        this.deathEpochMillis = deathEpochMillis;
        this.deathPos = deathPos != null ? deathPos.immutable() : BlockPos.ZERO;
        this.dimensionId = dimensionId != null ? dimensionId : ResourceLocation.withDefaultNamespace("overworld");
        this.pose = pose != null ? pose : CorpsePose.BACK_DEATH;
        this.deathYaw = deathYaw;
        this.slimModel = slimModel;
    }

    public static CorpseData createDefault() {
        return new CorpseData(
                UUID.randomUUID(),
                ZERO_UUID,
                "Unknown",
                null,
                0L,
                0L,
                BlockPos.ZERO,
                ResourceLocation.withDefaultNamespace("overworld"),
                CorpsePose.BACK_DEATH,
                0.0F,
                false
        );
    }

    public static CorpseData copyOf(CorpseData src) {
        return new CorpseData(
                src.corpseId,
                src.ownerUuid,
                src.ownerName,
                src.profile,
                src.deathGameTime,
                src.deathEpochMillis,
                src.deathPos,
                src.dimensionId,
                src.pose,
                src.deathYaw,
                src.slimModel
        );
    }

    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putUUID("CorpseId", corpseId);
        tag.putUUID("OwnerUuid", ownerUuid);
        tag.putString("OwnerName", ownerName);
        tag.putLong("DeathGameTime", deathGameTime);
        tag.putLong("DeathEpochMillis", deathEpochMillis);
        tag.putInt("DeathX", deathPos.getX());
        tag.putInt("DeathY", deathPos.getY());
        tag.putInt("DeathZ", deathPos.getZ());
        tag.putString("Dimension", dimensionId.toString());
        tag.putInt("Pose", pose.getId());
        tag.putFloat("DeathYaw", deathYaw);
        tag.putBoolean("SlimModel", slimModel);
        CompoundTag profileTag = encodeProfile(profile);
        if (!profileTag.isEmpty()) {
            tag.put("Profile", profileTag);
        }
        return tag;
    }

    public static CorpseData load(CompoundTag tag, HolderLookup.Provider registries) {
        UUID corpseId = tag.hasUUID("CorpseId") ? tag.getUUID("CorpseId") : UUID.randomUUID();
        UUID ownerUuid = tag.hasUUID("OwnerUuid") ? tag.getUUID("OwnerUuid") : ZERO_UUID;
        String ownerName = tag.contains("OwnerName", Tag.TAG_STRING) ? tag.getString("OwnerName") : "Unknown";
        long deathGameTime = tag.getLong("DeathGameTime");
        long deathEpochMillis = tag.getLong("DeathEpochMillis");
        BlockPos deathPos = new BlockPos(tag.getInt("DeathX"), tag.getInt("DeathY"), tag.getInt("DeathZ"));
        ResourceLocation dim = ResourceLocation.tryParse(tag.getString("Dimension"));
        if (dim == null) {
            dim = ResourceLocation.withDefaultNamespace("overworld");
        }
        CorpsePose pose = CorpsePose.byId(tag.getInt("Pose"));
        float deathYaw = tag.getFloat("DeathYaw");
        boolean slim = tag.getBoolean("SlimModel");
        ResolvableProfile profile = tag.contains("Profile", Tag.TAG_COMPOUND)
                ? decodeProfile(tag.getCompound("Profile"), ownerUuid, ownerName)
                : new ResolvableProfile(new GameProfile(ownerUuid, ownerName));
        return new CorpseData(corpseId, ownerUuid, ownerName, profile, deathGameTime, deathEpochMillis, deathPos, dim, pose, deathYaw, slim);
    }

    public static CompoundTag encodeProfile(ResolvableProfile profile) {
        if (profile == null) {
            return new CompoundTag();
        }
        return ResolvableProfile.CODEC.encodeStart(NbtOps.INSTANCE, profile)
                .result()
                .filter(CompoundTag.class::isInstance)
                .map(CompoundTag.class::cast)
                .orElseGet(CompoundTag::new);
    }

    public static ResolvableProfile decodeProfile(CompoundTag tag, UUID fallbackUuid, String fallbackName) {
        if (tag != null && !tag.isEmpty()) {
            Optional<ResolvableProfile> parsed = ResolvableProfile.CODEC.parse(NbtOps.INSTANCE, tag).result();
            if (parsed.isPresent()) {
                return parsed.get();
            }
        }
        return new ResolvableProfile(new GameProfile(fallbackUuid != null ? fallbackUuid : ZERO_UUID,
                fallbackName != null && !fallbackName.isBlank() ? fallbackName : "Unknown"));
    }

    /**
     * Computes decay stage purely from server-side world time (never deletes items).
     */
    public int computeDecayStage(long currentGameTime) {
        long elapsedTicks = Math.max(0L, currentGameTime - deathGameTime);
        long stage2Ticks = CorpseConfig.getDecayStage2Minutes() * 60L * 20L;
        long stage3Ticks = CorpseConfig.getDecayStage3Minutes() * 60L * 20L;
        if (elapsedTicks >= stage3Ticks) {
            return STAGE_SKELETON;
        }
        if (elapsedTicks >= stage2Ticks) {
            return STAGE_DECAYED;
        }
        return STAGE_FRESH;
    }

    public boolean isExpired(long currentGameTime) {
        long elapsedTicks = Math.max(0L, currentGameTime - deathGameTime);
        long lifetimeTicks = CorpseConfig.getCorpseLifetimeMinutes() * 60L * 20L;
        return elapsedTicks >= lifetimeTicks;
    }

    public long remainingProtectionSeconds(long currentGameTime) {
        return remainingProtectionSeconds(
                currentGameTime,
                CorpseConfig.getAccessMode(),
                CorpseConfig.getLootProtectionSeconds()
        );
    }

    public long remainingProtectionSeconds(long currentGameTime, CorpseConfig.AccessMode mode, int protectionSeconds) {
        if (mode == CorpseConfig.AccessMode.PUBLIC) {
            return 0L;
        }
        if (mode == CorpseConfig.AccessMode.OWNER_ONLY || mode == CorpseConfig.AccessMode.TEAM_OR_OWNER) {
            return -1L; // Permanently restricted (until grave conversion/OP override)
        }
        long elapsedSeconds = Math.max(0L, (currentGameTime - deathGameTime) / 20L);
        return Math.max(0L, protectionSeconds - elapsedSeconds);
    }

    public boolean canAccess(Player player, long currentGameTime) {
        return canAccess(
                player.getUUID(),
                player.hasPermissions(2),
                isSameTeam(player),
                currentGameTime,
                CorpseConfig.getAccessMode(),
                CorpseConfig.getLootProtectionSeconds()
        );
    }

    public boolean canAccess(
            UUID actorUuid,
            boolean isOperator,
            boolean sameTeam,
            long currentGameTime,
            CorpseConfig.AccessMode mode,
            int protectionSeconds
    ) {
        if (isOperator || ownerUuid.equals(actorUuid)) {
            return true;
        }
        return switch (mode) {
            case PUBLIC -> true;
            case OWNER_ONLY -> false;
            case TEAM_OR_OWNER -> sameTeam;
            case OWNER_THEN_PUBLIC -> sameTeam || remainingProtectionSeconds(currentGameTime, mode, protectionSeconds) <= 0L;
        };
    }

    private boolean isSameTeam(Player player) {
        if (player.level() == null) {
            return false;
        }
        Scoreboard scoreboard = player.level().getScoreboard();
        PlayerTeam actorTeam = scoreboard.getPlayersTeam(player.getScoreboardName());
        PlayerTeam ownerTeam = scoreboard.getPlayersTeam(ownerName);
        return actorTeam != null && actorTeam.equals(ownerTeam);
    }

    public UUID getCorpseId() {
        return corpseId;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public ResolvableProfile getProfile() {
        return profile;
    }

    public long getDeathGameTime() {
        return deathGameTime;
    }

    public long getDeathEpochMillis() {
        return deathEpochMillis;
    }

    public BlockPos getDeathPos() {
        return deathPos;
    }

    public ResourceLocation getDimensionId() {
        return dimensionId;
    }

    public CorpsePose getPose() {
        return pose;
    }

    public void setPose(CorpsePose pose) {
        this.pose = pose != null ? pose : CorpsePose.BACK_DEATH;
    }

    public float getDeathYaw() {
        return deathYaw;
    }

    public boolean isSlimModel() {
        return slimModel;
    }
}
