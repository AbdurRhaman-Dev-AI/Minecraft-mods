package com.abdur.necromancy.mobs;

import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.BossMinion;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Who fights whom besides the player. The wild creatures of different realms are enemies, and so are they and the
 * ordinary monsters of the game. Those of one realm stand together.
 */
public final class Feuds {
    private static final Set<String> FROST = Set.of("frost_pales", "frost_wisp", "frost_golem", "ice_deer", "snow_spirit", "frost_cacel"),
            DEMON = Set.of(DemonMoves.SOLDIER, DemonMoves.GOLEM, DemonMoves.SPIRIT, DemonMoves.WANDERER),
            TEMPLE = Set.of("moss_sentinel", "ancestral_spirit", "thorn_stalker", "crystal_shardling", "blossom_stag");
    private static final Set<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> SEEN_REALM_MOBS =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private Feuds() {
    }

    private static int realm(RealmCreature creature) {
        String id = creature.kind().id();
        return FROST.contains(id) ? 0 : DEMON.contains(id) ? 1 : TEMPLE.contains(id) ? 2 : 3;
    }

    private static boolean wild(RealmCreature creature) {
        return creature.owner() == null && creature.kind().temper() == CreatureKind.Temper.HOSTILE;
    }

    /** A monster of the game itself. Creepers are left out: a fight with one would blow holes in the villages. */
    private static boolean ordinary(LivingEntity e) {
        return e instanceof Monster && !(e instanceof RealmCreature) && !(e instanceof BossEntity) && !(e instanceof BossMinion)
                && !(e instanceof Creeper) && !(e instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("minecraft");
    }

    /** Whether a wild realm creature goes after this one on sight. */
    public static boolean enemy(RealmCreature creature, LivingEntity other) {
        if (!wild(creature) || other == creature)
            return false;
        if (other instanceof RealmCreature rival)
            return wild(rival) && realm(rival) != realm(creature);
        return ordinary(other);
    }

    /** The ordinary monsters are told to fight back, and to start it, once a realm creature is present in that dimension. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> SEEN_REALM_MOBS.clear());
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) -> {
            if (event.getLevel().isClientSide())
                return;
            if (event.getEntity() instanceof RealmCreature) {
                SEEN_REALM_MOBS.add(event.getLevel().dimension());
                return;
            }
            if (event.getEntity() instanceof Monster monster && ordinary(monster)) {
                boolean has = monster.targetSelector.getAvailableGoals().stream()
                        .anyMatch(g -> g.getGoal() instanceof RealmRivalGoal);
                if (!has)
                    monster.targetSelector.addGoal(3, new RealmRivalGoal(monster));
            }
        });
    }

    private static final class RealmRivalGoal extends NearestAttackableTargetGoal<RealmCreature> {
        private RealmRivalGoal(Monster monster) {
            super(monster, RealmCreature.class, 20, true, false,
                    other -> other instanceof RealmCreature creature && wild(creature));
        }

        @Override
        public boolean canUse() {
            if (mob.level() != null && !SEEN_REALM_MOBS.contains(mob.level().dimension()))
                return false;
            return super.canUse();
        }
    }
}
