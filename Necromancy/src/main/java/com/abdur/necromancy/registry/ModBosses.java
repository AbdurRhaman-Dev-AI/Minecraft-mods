package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossEffects;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.BossMinion;
import com.abdur.necromancy.boss.BossProjectile;
import com.abdur.necromancy.boss.BossTuning;
import com.abdur.necromancy.boss.FrostQueen;
import com.abdur.necromancy.boss.TempBlock;
import com.abdur.necromancy.item.BossTrophyItem;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The bosses, what they summon and throw, their temporary blocks, effects and drops. */
public final class ModBosses {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, NecromancyMod.MODID);

    // ------------------------------------------------------------------ bosses

    public static final DeferredHolder<EntityType<?>, EntityType<FrostQueen>> FROST_QUEEN = boss("frost_queen", FrostQueen::new, 1.6F, 5F, 3.8F);
    // ------------------------------------------------------------------ summons and projectiles; never saved

    public static final DeferredHolder<EntityType<?>, EntityType<BossMinion>> ICE_MIRROR = minion("ice_mirror", BossMinion::new, 1.2F, 2.8F);

    public static final DeferredHolder<EntityType<?>, EntityType<BossProjectile>> PROJECTILE = ENTITIES.register("boss_projectile",
            () -> EntityType.Builder.<BossProjectile>of(BossProjectile::new, MobCategory.MISC)
                    .sized(.6F, .6F).noSave().noSummon().clientTrackingRange(8).updateInterval(2).build("boss_projectile"));

    // ------------------------------------------------------------------ temporary blocks: no item, no drops

    public static final DeferredBlock<TempBlock> ICE = block("boss_ice", MapColor.ICE, SoundType.GLASS, .6F, 16, true, false, 0);
    public static final DeferredBlock<TempBlock> FROST_COVER = block("frost_cover", MapColor.SNOW, SoundType.SNOW, .2F, 1, false, false, 0);

    // ------------------------------------------------------------------ effects

    public static final DeferredHolder<MobEffect, MobEffect> SNARED = EFFECTS.register("snared", BossEffects.Snared::new);

    // ------------------------------------------------------------------ drops and spawn eggs

    public static final DeferredItem<Item> ETERNAL_FROST_CROWN = ITEMS.register("eternal_frost_crown", () -> new BossTrophyItem("eternal_frost_crown"));

    public static final List<DeferredItem<Item>> SPAWN_EGGS = List.of(
            ITEMS.register("frost_queen_spawn_egg", () -> new DeferredSpawnEggItem(FROST_QUEEN, 0x2F62D0, 0xEEF6FF, new Item.Properties())));

    public static final List<DeferredItem<Item>> DROPS = List.of(ETERNAL_FROST_CROWN);

    private ModBosses() {
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        EFFECTS.register(bus);
        bus.addListener(ModBosses::attributes);
    }

    private static <T extends BossEntity> DeferredHolder<EntityType<?>, EntityType<T>> boss(String name, EntityType.EntityFactory<T> factory,
            float width, float height, float eyes) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).eyeHeight(eyes).fireImmune().clientTrackingRange(12).updateInterval(1).build(name));
    }

    private static <T extends BossMinion> DeferredHolder<EntityType<?>, EntityType<T>> minion(String name, EntityType.EntityFactory<T> factory,
            float width, float height) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC)
                .sized(width, height).fireImmune().noSave().noSummon().clientTrackingRange(8).build(name));
    }

    private static DeferredBlock<TempBlock> block(String name, MapColor color, SoundType sound, float strength, double height, boolean solid,
            boolean blastProof, int light) {
        return BLOCKS.register(name, () -> {
            BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().mapColor(color).sound(sound)
                    .strength(strength, blastProof ? 1200 : strength).noLootTable().pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> light).isValidSpawn((s, l, p, e) -> false);
            if (!solid)
                properties.noCollission().noOcclusion();
            else
                properties.noOcclusion();
            return new TempBlock(properties, height);
        });
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(FROST_QUEEN.get(), BossEntity.attributes(BossTuning.FROST_QUEEN).build());
        event.put(ICE_MIRROR.get(), BossMinion.attributes(BossTuning.ICE_MIRROR_HEALTH, BossTuning.ICE_MIRROR_DAMAGE, 0).build());
    }
}
