package com.abdur.necromancy.frost;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModCreativeTabs;
import com.abdur.necromancy.registry.ModFrost;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The road of the first act: the Frozen Lake, the Crystal Cave, the Mystic Grove where Luma is cornered, the Frost
 * Shrine and the Ice Bridge. The places are built when somebody comes near; each encounter happens once.
 */
public final class FrostStory {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);

    public static final DeferredBlock<FrostPlaqueBlock> PLAQUE = BLOCKS.register("frost_plaque",
            () -> new FrostPlaqueBlock(BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).sound(SoundType.CALCITE)
                    .strength(-1, 3600000).noLootTable().noOcclusion().lightLevel(state -> 7).pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> PLAQUE_ITEM = ITEMS.registerSimpleBlockItem("frost_plaque", PLAQUE);

    /** The wolves that corner Luma; the corrupted one leads them. */
    private static final String PACK = "necromancy_grove_pack", ALPHA = "necromancy_grove_alpha";

    private FrostStory() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == ModCreativeTabs.NECROMANCY_TAB.getKey())
                event.accept(PLAQUE_ITEM.get());
        });
        Outposts.register("frost",
                new Outposts.Site("frost_lake", 130, 0, FrostPlaces::lake),
                new Outposts.Site("mystic_grove", 160, .2, FrostPlaces::grove));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            Luma.travel(event.getServer());
            if (event.getServer().getTickCount() % 10 != 0)
                return;
            ServerLevel level = event.getServer().getLevel(Act.FROST.dimension());
            if (level == null || level.players().isEmpty())
                return;
            lake(level);
            cave(level);
            grove(level);
            Gauntlet.tick(level);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract event) -> {
            Luma.interact(event);
            villagerPoints(event);
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            Luma.fell(event);
            packFell(event);
        });
        NeoForge.EVENT_BUS.addListener(Luma::joining);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            Luma.changedRealm(event);
            if (event.getTo() == Act.FROST.dimension() && event.getEntity() instanceof ServerPlayer player)
                pointToLake(player);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            Luma.clear();
            Gauntlet.clear();
        });
    }

    private static void pointToLake(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos lake = Outposts.where(level, Act.FROST, "frost_lake");
        if (lake != null && !FrostData.of(level.getServer()).friends.containsKey(player.getUUID()))
            player.sendSystemMessage(Component.translatable("frost.necromancy.to_lake", RealmSites.way(player, lake))
                    .append(" (x " + lake.getX() + ", z " + lake.getZ() + ")").withStyle(ChatFormatting.AQUA));
    }

    /** The people of the villages know the way too. */
    private static void villagerPoints(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getTarget() instanceof RealmVillager
                && event.getEntity() instanceof ServerPlayer player && player.serverLevel().dimension() == Act.FROST.dimension())
            pointToLake(player);
    }

    // ------------------------------------------------------------------ encounters

    /** A traveller within reach of a built place whose creatures are already loaded, or null. */
    private static ServerPlayer visitor(ServerLevel level, BlockPos at, double range) {
        if (at == null || !level.areEntitiesLoaded(new ChunkPos(at).toLong()))
            return null;
        for (ServerPlayer player : level.players()) {
            double x = player.getX() - at.getX(), z = player.getZ() - at.getZ();
            if (player.isAlive() && !player.isSpectator() && x * x + z * z < range * range && Math.abs(player.getY() - at.getY()) < 30)
                return player;
        }
        return null;
    }

    private static void lake(ServerLevel level) {
        FrostData data = FrostData.of(level.getServer());
        BlockPos at = data.place("lake");
        if (data.done("lake_met") || level.getDifficulty() == Difficulty.PEACEFUL)
            return;
        ServerPlayer player = visitor(level, at, 20);
        if (player == null)
            return;
        data.done("lake_met", true);
        for (int i = 0; i < 3; i++)
            summon(level, ModFrost.FROST_WISP.get(), at.offset(i * 6 - 6, 6, -6 + Math.abs(i - 1) * 4));
        summon(level, ModFrost.SNOW_SPIRIT.get(), at.offset(-21, 1, -7));
        summon(level, ModFrost.SNOW_SPIRIT.get(), at.offset(21, 1, -7));
        summon(level, ModFrost.ICE_DEER.get(), at.offset(19, 1, 12));
        player.sendSystemMessage(Component.translatable("frost.necromancy.lake").withStyle(ChatFormatting.AQUA));
        BlockPos grove = Outposts.where(level, Act.FROST, "mystic_grove");
        if (grove != null)
            player.sendSystemMessage(Component.translatable("frost.necromancy.to_grove", RealmSites.way(player, grove))
                    .append(" (x " + grove.getX() + ", z " + grove.getZ() + ")"));
    }

    private static void cave(ServerLevel level) {
        FrostData data = FrostData.of(level.getServer());
        BlockPos lake = data.place("lake");
        if (lake == null || data.done("cave_met") || level.getDifficulty() == Difficulty.PEACEFUL)
            return;
        BlockPos hall = lake.offset(FrostPlaces.HALL[0], 1 - FrostPlaces.HALL_DEPTH, FrostPlaces.HALL[1]);
        ServerPlayer player = visitor(level, hall, 16);
        // Only once somebody has actually come down
        if (player == null || player.getY() > lake.getY() - 6)
            return;
        data.done("cave_met", true);
        summon(level, ModFrost.FROST_WISP.get(), hall.offset(-4, 2, -3));
        summon(level, ModFrost.FROST_WISP.get(), hall.offset(4, 2, -3));
        summon(level, ModFrost.FROST_PALES.get(), lake.offset(FrostPlaces.HOLLOW[0], 1 - FrostPlaces.HOLLOW_DEPTH, FrostPlaces.HOLLOW[1]));
        summon(level, ModFrost.FROST_GOLEM.get(), lake.offset(FrostPlaces.HEART[0], 1 - FrostPlaces.HEART_DEPTH, FrostPlaces.HEART[1]));
        player.sendSystemMessage(Component.translatable("frost.necromancy.cave").withStyle(ChatFormatting.AQUA));
    }

    /**
     * Luma stands cornered until the whole pack has fallen. The pack is counted by its deaths, so switching to
     * peaceful or losing one some other way only brings it back.
     */
    private static void grove(ServerLevel level) {
        FrostData data = FrostData.of(level.getServer());
        if (level.getDifficulty() == Difficulty.PEACEFUL)
            return;
        BlockPos at = data.place("grove");
        ServerPlayer player = visitor(level, at, 30);
        if (player == null || data.friends.containsKey(player.getUUID()))
            return;
        AABB around = new AABB(at).inflate(40, 24, 40);
        List<RealmCreature> nearby = level.getEntitiesOfClass(RealmCreature.class, around,
                c -> c.isAlive() && (c.getTags().contains(Luma.CORNERED) || c.getTags().contains(PACK)));
        RealmCreature luma = null;
        List<RealmCreature> pack = new java.util.ArrayList<>();
        for (RealmCreature c : nearby) {
            if (c.getTags().contains(Luma.CORNERED) && luma == null)
                luma = c;
            if (c.getTags().contains(PACK))
                pack.add(c);
        }
        if (luma == null) {
            RealmCreature cornered = Luma.spawn(level, at.offset(0, 1, -3));
            if (cornered == null)
                return;
            cornered.addTag(Luma.CORNERED);
            cornered.setNoAi(true);
            cornered.setInvulnerable(true);
            pack.forEach(RealmCreature::discard);
            data.number("pack_left", 3);
            pack(level, at, 3);
            player.sendSystemMessage(Component.translatable("frost.necromancy.grove").withStyle(ChatFormatting.LIGHT_PURPLE));
            // The corrupted guardian that slips away over the ridge
            level.sendParticles(ParticleTypes.WITCH, at.getX() - 16, at.getY() + 9, at.getZ() - 16, 90, .8, 2, .8, 0);
        } else if (!luma.getTags().contains(Luma.FREED)) {
            int left = data.number("pack_left");
            if (left <= 0) {
                luma.addTag(Luma.FREED);
                player.sendSystemMessage(Component.translatable("frost.necromancy.luma.freed").withStyle(ChatFormatting.AQUA));
                level.playSound(null, luma.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 2, 1);
            } else if (pack.size() < left)
                pack(level, at, left - pack.size());
            for (RealmCreature wolf : pack)
                if (wolf.getTags().contains(ALPHA))
                    level.sendParticles(ParticleTypes.WITCH, wolf.getX(), wolf.getY(.6), wolf.getZ(), 8, .7, .8, .7, 0);
        }
    }

    /** Brings {@code count} of the pack; the alpha is the last to be replaced, so it comes only with a full pack. */
    private static void pack(ServerLevel level, BlockPos at, int count) {
        int[][] spots = {{-7, 4}, {7, 4}, {0, 9}};
        for (int i = 0; i < count && i < 3; i++) {
            RealmCreature wolf = summon(level, ModFrost.FROST_PALES.get(), at.offset(spots[i][0], 1, spots[i][1]));
            if (wolf == null)
                continue;
            wolf.addTag(PACK);
            if (i == 2) {
                wolf.addTag(ALPHA);
                wolf.setForm(2);
                wolf.setCustomName(Component.translatable("entity.necromancy.frost_pales.corrupted")
                        .withStyle(ChatFormatting.DARK_PURPLE));
                wolf.setCustomNameVisible(true);
                wolf.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(ModFrost.KINDS.stream()
                        .filter(k -> k.id().equals("frost_pales")).findFirst().orElseThrow().damage() * 1.4);
            } else
                wolf.setForm(0);
        }
    }

    private static RealmCreature summon(ServerLevel level, EntityType<RealmCreature> type, BlockPos at) {
        RealmCreature creature = type.create(level);
        if (creature == null)
            return null;
        creature.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, level.random.nextFloat() * 360, 0);
        creature.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        creature.setPersistenceRequired();
        level.addFreshEntity(creature);
        return creature;
    }

    /** Counts the pack's dead. */
    static void packFell(LivingDeathEvent event) {
        if (event.getEntity() instanceof RealmCreature wolf && wolf.getTags().contains(PACK)
                && wolf.level() instanceof ServerLevel level) {
            FrostData data = FrostData.of(level.getServer());
            data.number("pack_left", data.number("pack_left") - 1);
        }
    }

    // ------------------------------------------------------------------ the shrine

    static void read(ServerLevel level, BlockPos pos, ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("frost.necromancy.plaque").withStyle(ChatFormatting.ITALIC, ChatFormatting.AQUA));
        BlockPos castle = level.dimension() == Act.FROST.dimension() ? RealmSites.arena(level, Act.FROST) : null;
        if (castle != null)
            player.sendSystemMessage(Component.translatable("compass.necromancy.arena", RealmSites.way(player, castle)));
        Luma.recall(level, pos, player);
    }
}
