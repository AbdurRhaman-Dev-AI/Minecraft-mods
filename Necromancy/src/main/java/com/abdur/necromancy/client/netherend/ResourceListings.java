package com.abdur.necromancy.client.netherend;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.mobs.VoidCreature;
import com.abdur.necromancy.registry.ModItems;
import com.abdur.necromancy.registry.ModVoid;
import com.abdur.necromancy.wildlife.VoidBeetle;
import com.abdur.necromancy.wildlife.VoidButterfly;
import com.abdur.necromancy.wildlife.VoidFirefly;
import com.abdur.necromancy.wolf.ModWolf;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.slf4j.Logger;

/**
 * Tells Just Enough Resources what our mobs drop and what our chests hold; it only lists vanilla ones by itself.
 * JER is called by reflection so the mod builds and runs without it.
 */
@EventBusSubscriber(value = Dist.CLIENT, modid = NecromancyMod.MODID)
public final class ResourceListings {
    private static final Logger LOG = LogUtils.getLogger();
    private static boolean done;

    @SubscribeEvent
    public static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        if (done || !ModList.get().isLoaded("jeresources"))
            return;
        done = true;
        try {
            register();
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.warn("Could not add listings to Just Enough Resources", e);
        }
    }

    private static void register() throws ReflectiveOperationException {
        Object api = Class.forName("jeresources.compatibility.api.JERAPI").getMethod("getInstance").invoke(null);
        Class<?> apiType = Class.forName("jeresources.api.IJERAPI");
        Object mobs = apiType.getMethod("getMobRegistry").invoke(api);
        Object dungeons = apiType.getMethod("getDungeonRegistry").invoke(api);
        Class<?> dropType = Class.forName("jeresources.api.drop.LootDrop");
        Class<?> conditions = Class.forName("jeresources.api.conditionals.Conditional").arrayType();
        var newDrop = dropType.getConstructor(ItemStack.class, int.class, int.class, float.class, conditions);
        Class<?> mobType = Class.forName("jeresources.api.IMobRegistry");
        Method byDrops = mobType.getMethod("register", LivingEntity.class, dropType.arrayType());
        Method byTable = mobType.getMethod("register", LivingEntity.class, ResourceKey.class);
        Method chest = Class.forName("jeresources.api.IDungeonRegistry")
                .getMethod("registerChest", String.class, ResourceKey.class);

        // Only a world run by this game can read loot tables
        var server = Minecraft.getInstance().getSingleplayerServer();
        Collection<ResourceLocation> tables = server == null ? List.of()
                : server.reloadableRegistries().getKeys(Registries.LOOT_TABLE);

        for (ResourceLocation id : tables)
            if (id.getNamespace().equals(NecromancyMod.MODID) && id.getPath().startsWith("chests/"))
                chest.invoke(dungeons, "Necromancy: " + id.getPath().substring(7).replace('_', ' '),
                        ResourceKey.create(Registries.LOOT_TABLE, id));

        var level = Minecraft.getInstance().level;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (!ours(type) && type != EntityType.WITHER_SKELETON)
                continue;
            if (!(type.create(level) instanceof LivingEntity mob))
                continue;
            List<Drop> drops = drops(mob);
            if (!drops.isEmpty()) {
                Object array = Array.newInstance(dropType, drops.size());
                for (int i = 0; i < drops.size(); i++) {
                    Drop d = drops.get(i);
                    Array.set(array, i, newDrop.newInstance(new ItemStack(d.item), d.min, d.max, d.chance,
                            Array.newInstance(conditions.getComponentType(), 0)));
                }
                byDrops.invoke(mobs, mob, array);
            } else if (tables.contains(mob.getType().getDefaultLootTable().location()) && ours(type)) {
                byTable.invoke(mobs, mob, mob.getType().getDefaultLootTable());
            }
        }
    }

    private static boolean ours(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(NecromancyMod.MODID);
    }

    private record Drop(Item item, int min, int max, float chance) {
        static Drop of(ItemStack stack, float chance) {
            return new Drop(stack.getItem(), stack.getCount(), stack.getCount(), chance);
        }
    }

    /** The drops that are made in code, mirrored from the classes that make them. */
    private static List<Drop> drops(LivingEntity mob) throws ReflectiveOperationException {
        List<Drop> drops = new ArrayList<>();
        if (mob instanceof BossEntity boss) {
            Method signature = BossEntity.class.getDeclaredMethod("signatureDrop");
            Method levelLoot = BossEntity.class.getDeclaredMethod("levelLoot", int.class);
            signature.setAccessible(true);
            levelLoot.setAccessible(true);
            drops.add(Drop.of((ItemStack) signature.invoke(boss), 1));
            for (int phase = 1; phase <= 3; phase++)
                for (Object stack : (List<?>) levelLoot.invoke(boss, phase))
                    drops.add(Drop.of((ItemStack) stack, 1));
        } else if (mob instanceof VoidCreature creature && creature.serpent()) {
            creature.kind().drops().get().forEach(stack -> drops.add(Drop.of(stack, 1)));
        } else if (mob instanceof RealmCreature creature) {
            // A common one; stronger forms drop more often
            creature.kind().drops().get().forEach(stack -> drops.add(Drop.of(stack, 1F / 3)));
        } else if (mob instanceof VoidBeetle) {
            drops.add(new Drop(ModVoid.VOID_CRYSTAL.get().asItem(), 1, 4, 1));
        } else if (mob instanceof VoidButterfly || mob instanceof VoidFirefly) {
            drops.add(new Drop(Items.GLOWSTONE_DUST, 1, 1, .5F));
        }
        switch (BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath()) {
            case "demon_golem" -> drops.add(new Drop(ModWolf.DEMON_BONE.get(), 1, 3, 1));
            case "demon_soldier" -> drops.add(new Drop(ModWolf.DEMON_BONE.get(), 1, 1, .35F));
            case "demon_spirit" -> drops.add(new Drop(ModWolf.DEMON_BONE.get(), 1, 1, .25F));
            case "wither_skeleton" -> drops.add(new Drop(ModItems.BLACK_BONE.get(), 1, 1, .35F));
            default -> {
            }
        }
        drops.removeIf(drop -> drop.item == Items.AIR);
        return drops;
    }

    private ResourceListings() {
    }
}
