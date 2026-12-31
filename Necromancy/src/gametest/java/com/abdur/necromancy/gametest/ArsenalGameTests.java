package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.arsenal.Ability;
import com.abdur.necromancy.arsenal.GraveServant;
import com.abdur.necromancy.arsenal.NecroAnimated;
import com.abdur.necromancy.arsenal.NecroArmor;
import com.abdur.necromancy.arsenal.NecroCrate;
import com.abdur.necromancy.arsenal.SetBonus;
import com.abdur.necromancy.arsenal.SoulArrows;
import com.abdur.necromancy.arsenal.SoulCombat;
import com.abdur.necromancy.arsenal.Theme;
import com.abdur.necromancy.arsenal.ThrownStar;
import com.abdur.necromancy.arsenal.ToolLuck;
import com.abdur.necromancy.registry.ModArsenal;
import com.abdur.necromancy.registry.ModAttachments;
import com.abdur.necromancy.registry.ModEffects;
import com.abdur.necromancy.registry.ModSets;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runs the Necro arsenal on a real server: recipes, abilities, chances, tool luck and armor powers. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class ArsenalGameTests {
    /** A spot in the test's own chunk (0 to 16). Mobs and arrows outside of that chunk would not move. */
    private static Vec3 at(GameTestHelper helper, double x, double y, double z) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        return new Vec3((origin.getX() & ~15) + x, origin.getY() + y, (origin.getZ() & ~15) + z);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); // Peaceful would remove the test zombies
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.moveTo(at(helper, 6.5, 2, 7.5));
        return player;
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T mob = type.create(helper.getLevel());
        mob.moveTo(at(helper, x, 2, z));
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void done(GameTestHelper helper, ServerPlayer player, LivingEntity... mobs) {
        for (LivingEntity mob : mobs)
            mob.discard();
        helper.getLevel().getEntitiesOfClass(GraveServant.class, player.getBoundingBox().inflate(40)).forEach(GraveServant::discard);
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "recipes")
    public static void everyItemCanBeCrafted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (var entry : ModArsenal.ITEMS.getEntries()) {
            Item item = entry.get();
            String name = BuiltInRegistries.ITEM.getKey(item).toString();
            RecipeHolder<?> holder = level.getRecipeManager().byKey(entry.getId()).orElse(null);
            helper.assertTrue(holder != null && holder.value() instanceof ShapedRecipe, "No recipe loaded for " + name);
            ShapedRecipe recipe = (ShapedRecipe) holder.value();
            List<ItemStack> grid = new ArrayList<>();
            boolean godTech = false;
            for (var ingredient : recipe.getIngredients()) {
                helper.assertTrue(ingredient.isEmpty() || ingredient.getItems().length > 0 && !ingredient.getItems()[0].is(Items.BARRIER), name + " has an ingredient that doesn't exist");
                grid.add(ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copy());
                godTech |= !ingredient.isEmpty() && BuiltInRegistries.ITEM.getKey(ingredient.getItems()[0].getItem()).getNamespace().equals("godtechascension");
            }
            // The fire and frost armour are the story's road: made from its own ores
            boolean story = name.matches("necromancy:(inferno|frost)_(helmet|chestplate|leggings|boots)");
            helper.assertTrue(story ? !godTech : godTech, name + (story ? " should not" : " should") + " need a GodTech material");
            CraftingInput input = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), grid);
            var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(matches.size() == 1, name + " grid matches " + matches.size() + " recipes");
            ItemStack made = matches.getFirst().value().assemble(input, level.registryAccess());
            helper.assertTrue(made.is(item) && made.getCount() == (name.endsWith("_arrow") ? 8 : 1), name + " grid crafts " + made);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "grip")
    public static void graveGripHoldsForARandomTime(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var husk = mob(helper, EntityType.HUSK, 8.5, 7.5);
        int min = 99, max = 0;
        for (int i = 0; i < 300; i++) {
            husk.removeAllEffects();
            husk.setData(ModAttachments.GRIP_IMMUNE_UNTIL, 0L);
            Ability.GRAVE_GRIP.trigger(player, husk);
            int ticks = husk.getEffect(ModEffects.GRAVE_GRIP).getDuration();
            min = Math.min(min, ticks);
            max = Math.max(max, ticks);
        }
        helper.assertTrue(min == 10 && max == 40, "Grave Grip lasted " + min + " to " + max + " ticks, expected 10 to 40");
        helper.assertTrue(husk.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0 && husk.getAttributeValue(Attributes.JUMP_STRENGTH) == 0, "A held target must not walk or jump");
        helper.assertFalse(Ability.GRAVE_GRIP.usable(player, husk), "The target must be immune right after a grip");
        husk.removeAllEffects();
        helper.assertTrue(husk.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "The target must walk again afterwards");
        done(helper, player, husk);
    }

    @GameTest(template = "empty", batch = "abilities")
    public static void drainBurstRotAndTerrorWork(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var zombie = mob(helper, EntityType.ZOMBIE, 8.5, 7.5);
        var second = mob(helper, EntityType.ZOMBIE, 9.5, 8.5);
        Wolf pet = mob(helper, EntityType.WOLF, 8.5, 8.5);
        pet.tame(player);
        float pets = pet.getHealth();

        player.setHealth(4);
        Ability.SOUL_DRAIN.trigger(player, zombie);
        float stolen = 20 - zombie.getHealth();
        helper.assertTrue(stolen >= 1.5 && stolen <= 6 && Math.abs(player.getHealth() - 4 - stolen) < .01, "Soul Drain took " + stolen + ", player has " + player.getHealth());

        float a = zombie.getHealth(), b = second.getHealth();
        Ability.BONE_BURST.trigger(player, zombie);
        helper.assertTrue(zombie.getHealth() < a && second.getHealth() < b, "Bone Burst must hurt both zombies");
        helper.assertTrue(pet.getHealth() == pets, "Bone Burst must not hurt the player's wolf");

        Ability.ROT_CURSE.trigger(player, second);
        helper.assertTrue(second.hasEffect(MobEffects.WITHER) && second.hasEffect(ModEffects.ROT_CURSE), "Rot Curse effects missing");
        second.setHealth(5);
        second.heal(4);
        helper.assertTrue(Math.abs(second.getHealth() - 7) < .01, "Rot Curse must halve healing, health is " + second.getHealth());

        second.setTarget(player);
        Ability.TERROR.trigger(player, second);
        second.setTarget(player);
        helper.assertTrue(second.getTarget() == null, "A terrified mob must not pick a target");
        done(helper, player, zombie, second, pet);
    }

    // The fight reaches past the small test structure. The test server runs without pauses, so the chunks it covers can
    // need thousands of ticks before their entities tick: the fight only starts once they do.
    @GameTest(template = "empty", batch = "servant", timeoutTicks = 6260)
    public static void graveServantFightsAndLeaves(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        Iterable<BlockPos> floor = BlockPos.betweenClosed(player.blockPosition().offset(-6, -1, -6), player.blockPosition().offset(8, -1, 7));
        for (BlockPos p : floor)
            level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (BlockPos p : floor)
                        helper.assertTrue(level.isPositionEntityTicking(p), "The arena never started ticking");
                })
                .thenExecute(() -> graveServantFight(helper, player));
    }

    private static void graveServantFight(GameTestHelper helper, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        for (BlockPos p : BlockPos.betweenClosed(player.blockPosition().offset(-6, -1, -6), player.blockPosition().offset(8, -1, 7)))
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        var husk = mob(helper, EntityType.HUSK, 9.5, 7.5);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        husk.setHealth(200);
        Ability.GRAVE_CALL.trigger(player, husk);
        helper.assertTrue(Ability.GRAVE_CALL.usable(player, husk), "A second servant must be allowed");
        Ability.GRAVE_CALL.trigger(player, husk);
        helper.assertFalse(Ability.GRAVE_CALL.usable(player, husk), "A third servant must not be allowed");
        var servant = level.getEntitiesOfClass(GraveServant.class, player.getBoundingBox().inflate(8)).getFirst();
        helper.assertFalse(servant.canAttack(player), "A servant must not attack its owner");
        long started = level.getGameTime();
        helper.runAfterDelay(150, () -> helper.assertTrue(husk.getHealth() < 200, "The servants never hit the target: waited " + (level.getGameTime() - started)
                + ", difficulty " + level.getDifficulty() + ", husk " + husk.position() + " alive " + husk.isAlive() + ", servants " + level.getEntitiesOfClass(GraveServant.class, player.getBoundingBox().inflate(60))
                        .stream().map(g -> g.position() + " age " + g.tickCount + " ground " + g.onGround() + " target " + (g.getTarget() == husk) + " ticking " + level.isPositionEntityTicking(g.blockPosition())
                                + " path " + g.getNavigation().isInProgress() + " goals " + g.goalSelector.getAvailableGoals().stream().filter(w -> w.isRunning()).map(w -> w.getGoal().getClass().getSimpleName()).toList()).toList()));
        helper.runAfterDelay(175, () -> {
            helper.assertTrue(level.getEntitiesOfClass(GraveServant.class, player.getBoundingBox().inflate(40)).isEmpty(), "Servants must leave after 8 seconds");
            done(helper, player, husk);
        });
    }

    @GameTest(template = "empty", batch = "chances")
    public static void hitsRollAbilitiesAtTheRightRate(GameTestHelper helper) throws Exception {
        ServerPlayer player = player(helper);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModArsenal.HAMMER.get()));
        Field ticker = LivingEntity.class.getDeclaredField("attackStrengthTicker");
        ticker.setAccessible(true);
        ticker.setInt(player, 100);
        var husk = mob(helper, EntityType.HUSK, 8.5, 7.5);
        var combat = player.getData(ModAttachments.COMBAT);
        int hits = 3000, rolled = 0;
        for (int i = 0; i < hits; i++) {
            husk.setHealth(20);
            husk.invulnerableTime = 0;
            combat.lastRoll = -1;
            combat.nextAbility = 0;
            husk.hurt(player.damageSources().playerAttack(player), 1);
            if (combat.nextAbility > 0)
                rolled++;
        }
        float rate = rolled / (float) hits;
        helper.assertTrue(Math.abs(rate - SoulCombat.ABILITY_CHANCE) < .04, "Abilities triggered on " + rate + " of the hits");

        Map<Ability, Integer> count = new EnumMap<>(Ability.class);
        husk.setData(ModAttachments.GRIP_IMMUNE_UNTIL, 0L);
        for (int i = 0; i < 4000; i++)
            count.merge(Ability.roll(player, husk, Ability.BONE_BURST), 1, Integer::sum);
        helper.assertTrue(count.size() == 6, "All six abilities must be possible, got " + count);
        for (Ability ability : Ability.pool(Theme.NECRO))
            helper.assertTrue(Math.abs(count.get(ability) / 4000f - (ability == Ability.BONE_BURST ? .375f : .125f)) < .04, "Uneven roll " + count);

        // Ten souls make the next hit certain
        player.setData(ModAttachments.SOULS, SoulCombat.SOULS_FOR_ABILITY);
        combat.lastRoll = -1;
        husk.setHealth(20);
        husk.invulnerableTime = 0;
        husk.hurt(player.damageSources().playerAttack(player), 1);
        helper.assertTrue(player.getData(ModAttachments.SOULS) == 0, "Full souls must be spent on the next hit");
        var victim = mob(helper, EntityType.ZOMBIE, 9.5, 7.5);
        victim.hurt(player.damageSources().playerAttack(player), 500);
        helper.assertTrue(player.getData(ModAttachments.SOULS) == 1, "A kill must give one soul");
        done(helper, player, husk, victim);
    }

    @GameTest(template = "empty", batch = "armor")
    public static void armorDodgesAndFoolsTheUndead(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var wearer = mob(helper, EntityType.PIGLIN_BRUTE, 8.5, 7.5);
        var zombie = mob(helper, EntityType.ZOMBIE, 9.5, 7.5);
        Map<EquipmentSlot, Item> set = Map.of(EquipmentSlot.HEAD, ModArsenal.HELMET.get(), EquipmentSlot.CHEST, ModArsenal.CHESTPLATE.get(), EquipmentSlot.LEGS, ModArsenal.LEGGINGS.get(), EquipmentSlot.FEET, ModArsenal.BOOTS.get());
        zombie.setTarget(player);
        helper.assertTrue(zombie.getTarget() == player, "Without the armor a zombie must target the player");
        zombie.setTarget(null);
        set.forEach((slot, item) -> {
            wearer.setItemSlot(slot, new ItemStack(item));
            player.setItemSlot(slot, new ItemStack(item));
        });
        helper.assertTrue(NecroArmor.fullSet(player), "Full set not recognized");
        zombie.setTarget(player);
        helper.assertTrue(zombie.getTarget() == null, "Zombies must ignore the full set");
        zombie.setLastHurtByMob(player);
        zombie.setTarget(player);
        helper.assertTrue(zombie.getTarget() == player, "A zombie must fight back when attacked");
        int dodged = 0;
        for (int i = 0; i < 3000; i++) {
            wearer.setHealth(50);
            wearer.invulnerableTime = 0;
            if (!wearer.hurt(zombie.damageSources().mobAttack(zombie), 2))
                dodged++;
        }
        helper.assertTrue(Math.abs(dodged / 3000f - .1f) < .03, "Full set dodged " + dodged + " of 3000 hits");
        done(helper, player, wearer, zombie);
    }

    @GameTest(template = "empty", batch = "tools")
    public static void axeFellsTreesButNotHouses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos base = helper.absolutePos(new BlockPos(6, 3, 6));
        List<BlockPos> placed = new ArrayList<>();
        for (int y = 0; y < 5; y++) {
            level.setBlockAndUpdate(base.above(y), Blocks.OAK_LOG.defaultBlockState());
            placed.add(base.above(y));
        }
        helper.assertTrue(ToolLuck.tree(level, base, Blocks.OAK_LOG.defaultBlockState()).isEmpty(), "A bare log pillar is not a tree");
        level.setBlockAndUpdate(base.above(4).north(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        placed.add(base.above(4).north());
        helper.assertTrue(ToolLuck.tree(level, base, Blocks.OAK_LOG.defaultBlockState()).isEmpty(), "Leaves placed by a player don't make a tree");
        level.setBlockAndUpdate(base.above(4).north(), Blocks.OAK_LEAVES.defaultBlockState());
        helper.assertTrue(ToolLuck.tree(level, base, Blocks.OAK_LOG.defaultBlockState()).size() == 4, "A natural tree must be found");
        placed.forEach(p -> level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState()));

        for (int i = 0; i < 200; i++) {
            player.removeAllEffects();
            ToolLuck.haste(player);
            double speed = player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED);
            helper.assertTrue(speed >= 1.5 && speed <= 3, "Lucky mining speed was " + speed);
        }
        done(helper, player);
    }

    @GameTest(template = "empty", batch = "arrows", timeoutTicks = 80)
    public static void soulArrowBendsToItsTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        var husk = mob(helper, EntityType.HUSK, 12.5, 6.5);
        husk.moveTo(at(helper, 12.5, 12, 6.5)); // high above the blocks the test framework places
        for (int i = 0; i < 2; i++) {
            Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(ModArsenal.BOW.get()));
            arrow.setPos(at(helper, 1.5, 13.4 + i * .4, 1.5));
            arrow.shoot(1, .05, 0, 2, 0); // straight ahead, well past the husk
            level.addFreshEntity(arrow);
            if (i == 0)
                SoulArrows.track(arrow);
            arrow.setCustomName(net.minecraft.network.chat.Component.literal(i == 0 ? "soul" : "plain"));
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < 20 && husk.getLastDamageSource() != null && husk.getLastDamageSource().getDirectEntity() != null && "soul".equals(husk.getLastDamageSource().getDirectEntity().getName().getString()), "The soul arrow missed");
            husk.discard();
            level.getServer().getPlayerList().remove(player);
        });
    }

    @GameTest(template = "empty", batch = "themes")
    public static void everySetHasItsOwnAbility(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var husk = mob(helper, EntityType.HUSK, 8.5, 7.5);
        for (Theme theme : Theme.values()) {
            Map<Ability, Integer> count = new EnumMap<>(Ability.class);
            for (int i = 0; i < 4000; i++)
                count.merge(Ability.roll(player, husk, theme.signature(), theme), 1, Integer::sum);
            helper.assertTrue(count.size() == 6 && Math.abs(count.get(theme.signature()) / 4000f - .375f) < .04, theme + " rolled " + count);
        }
        for (var entry : ModArsenal.ITEMS.getEntries())
            if (entry.get() instanceof NecroAnimated item) {
                String name = entry.getId().getPath();
                helper.assertTrue(item.modelName().equals(name) && name.startsWith(item.theme().id()), name + " uses the model " + item.modelName());
                helper.assertTrue(!item.rollsAbilities() || item.theme() == Theme.NECRO || item.favourite() == item.theme().signature(), name + " favours " + item.favourite());
            }
        done(helper, player, husk);
    }

    @GameTest(template = "empty", batch = "signatures")
    public static void signatureAbilitiesWork(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var pig = mob(helper, EntityType.PIGLIN_BRUTE, 8.5, 7.5);
        var second = mob(helper, EntityType.PIGLIN_BRUTE, 9.5, 8.5);
        var zombie = mob(helper, EntityType.ZOMBIE, 8.5, 9);
        Wolf pet = mob(helper, EntityType.WOLF, 8.5, 6.5);
        pet.tame(player);
        float pets = pet.getHealth();
        for (Ability ability : List.of(Ability.HELLFIRE, Ability.VOID_PULL, Ability.BLOOD_RAGE, Ability.DEEP_FREEZE, Ability.VENOM_CLOUD, Ability.ROYAL_SMITE, Ability.BLESSING)) {
            for (LivingEntity mob : List.of(pig, second, zombie)) {
                mob.removeAllEffects();
                mob.setHealth(mob.getMaxHealth());
                mob.setDeltaMovement(Vec3.ZERO);
                mob.clearFire();
            }
            player.removeAllEffects();
            player.setHealth(6);
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            SoulCombat.trigger(player, pig, ability, Theme.of("seraph_bow"));
            float lost = pig.getMaxHealth() - pig.getHealth();
            boolean works = switch (ability) {
                case HELLFIRE -> pig.isOnFire() && second.isOnFire() && lost > 0;
                case VOID_PULL -> pig.hasEffect(MobEffects.WEAKNESS) && second.hasEffect(MobEffects.WEAKNESS) && second.getDeltaMovement().x < 0 && second.getDeltaMovement().z < 0;
                case BLOOD_RAGE -> player.hasEffect(MobEffects.DAMAGE_BOOST) && player.hasEffect(MobEffects.MOVEMENT_SPEED) && lost > 0;
                case DEEP_FREEZE -> pig.isFullyFrozen() && pig.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 3 && lost > 0;
                case VENOM_CLOUD -> pig.hasEffect(MobEffects.POISON) && second.hasEffect(MobEffects.POISON) && !zombie.hasEffect(MobEffects.POISON) && zombie.getHealth() < 20;
                case ROYAL_SMITE -> lost > 3 && !pig.isOnFire();
                default -> player.getHealth() == 12 && !player.hasEffect(MobEffects.POISON) && player.hasEffect(MobEffects.ABSORPTION);
            };
            helper.assertTrue(works, ability + " does not work, target lost " + lost + ", player has " + player.getHealth());
            helper.assertTrue(pet.getHealth() == pets && !pet.isOnFire() && pet.getActiveEffects().isEmpty(), ability + " must not touch the player's wolf");
        }
        done(helper, player, pig, second, zombie, pet);
    }

    @GameTest(template = "empty", batch = "sets")
    public static void fullSetsGiveTheirBonus(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var wearer = mob(helper, EntityType.PIGLIN_BRUTE, 8.5, 7.5);
        var attacker = mob(helper, EntityType.PILLAGER, 9.5, 7.5);
        Map<Theme, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> bonus = Map.of(Theme.INFERNO, MobEffects.FIRE_RESISTANCE, Theme.SHADOW, MobEffects.NIGHT_VISION, Theme.CRIMSON, MobEffects.DAMAGE_BOOST,
                Theme.FROST, MobEffects.DAMAGE_RESISTANCE, Theme.VENOM, MobEffects.JUMP, Theme.ROYAL, MobEffects.DIG_SPEED, Theme.SERAPH, MobEffects.REGENERATION);
        List<List<net.neoforged.neoforge.registries.DeferredItem<Item>>> sets = new ArrayList<>(ModSets.ARMORS);
        sets.add(ModSets.INFERNO_ARMOR);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (var set : sets) {
            Theme theme = ((NecroArmor) set.getFirst().get()).theme();
            for (int i = 0; i < 4; i++) {
                helper.assertTrue(NecroArmor.set(player) == null || i == 0, "Mixed armor must not count as a set");
                player.setItemSlot(slots[i], new ItemStack(set.get(i).get()));
                wearer.setItemSlot(slots[i], new ItemStack(set.get(i).get()));
            }
            helper.assertTrue(NecroArmor.set(player) == theme && !NecroArmor.fullSet(player), theme + " set not recognized");
            player.removeAllEffects();
            player.setHealth(5);
            SetBonus.apply(player, theme);
            helper.assertTrue(player.hasEffect(bonus.get(theme)), theme + " gives " + player.getActiveEffects());
            int punished = 0;
            for (int i = 0; i < 1200; i++) {
                attacker.removeAllEffects();
                attacker.clearFire();
                attacker.setDeltaMovement(Vec3.ZERO);
                wearer.setHealth(20);
                wearer.invulnerableTime = 0;
                if (wearer.hurt(attacker.damageSources().mobAttack(attacker), 1) && (attacker.isOnFire() || !attacker.getActiveEffects().isEmpty() || attacker.getDeltaMovement().lengthSqr() > 0 || theme == Theme.CRIMSON && wearer.getHealth() > 20))
                    punished++;
            }
            helper.assertTrue(Math.abs(punished / 1200f - .9f * SetBonus.REVENGE_CHANCE) < .06, theme + " punished " + punished + " of 1200 hits");
        }
        // Wings replace the chestplate, and two-coloured wings fit two sets
        Map<Item, List<Theme>> wings = Map.of(ModSets.DEMON_WINGS.get(), List.of(Theme.SHADOW, Theme.CRIMSON), ModSets.GRIFFIN_WINGS.get(), List.of(Theme.VENOM, Theme.ROYAL), ModSets.FROST_WINGS.get(), List.of(Theme.FROST), ModSets.SERAPH_WINGS.get(), List.of(Theme.SERAPH));
        for (var set : sets) {
            Theme theme = ((NecroArmor) set.getFirst().get()).theme();
            for (int i = 0; i < 4; i++)
                player.setItemSlot(slots[i], new ItemStack(set.get(i).get()));
            wings.forEach((item, themes) -> {
                player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(item));
                helper.assertTrue((NecroArmor.set(player) == theme) == themes.contains(theme), item + " with the " + theme + " set gives " + NecroArmor.set(player));
            });
        }
        done(helper, player, wearer, attacker);
    }

    @GameTest(template = "empty", batch = "wings")
    public static void wingsGlideAndWearOut(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (var item : List.of(ModSets.DEMON_WINGS, ModSets.FROST_WINGS, ModSets.GRIFFIN_WINGS, ModSets.SERAPH_WINGS)) {
            ItemStack stack = new ItemStack(item.get());
            player.setItemSlot(EquipmentSlot.CHEST, stack);
            player.setOnGround(false);
            helper.assertTrue(player.tryToStartFallFlying() && player.isFallFlying(), item.getId() + " must glide");
            for (int tick = 0; tick < 200; tick++)
                helper.assertTrue(stack.elytraFlightTick(player, tick), item.getId() + " stopped gliding");
            helper.assertTrue(player.isCreative() || stack.getDamageValue() == 10, item.getId() + " lost " + stack.getDamageValue() + " uses in ten seconds");
            stack.setDamageValue(stack.getMaxDamage() - 1);
            helper.assertFalse(stack.canElytraFly(player), "Broken wings must not glide");
            player.stopFallFlying();
        }
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModSets.ARMORS.getLast().get(1).get()));
        helper.assertFalse(player.tryToStartFallFlying(), "A chestplate must not glide");
        done(helper, player);
    }

    @GameTest(template = "empty", batch = "star", timeoutTicks = 60)
    public static void starHitsAndStaysInTheHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        player.moveTo(at(helper, 4.5, 12, 7.5));
        player.setYRot(-90); // looks along +x
        player.setXRot(0);
        var pig = mob(helper, EntityType.PIGLIN_BRUTE, 10.5, 7.5);
        pig.moveTo(at(helper, 10.5, 12.2, 7.5));
        ItemStack star = new ItemStack(ModSets.STAR.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, star);
        ThrownStar thrown = new ThrownStar(level, player, star);
        thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.9f, 0);
        level.addFreshEntity(thrown);
        helper.assertTrue(star.getCount() == 1, "The star must stay in the hand");
        helper.assertTrue(thrown.getWeaponItem().is(star.getItem()), "The thrown star must count as the star");
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth() && pig.getLastDamageSource().getDirectEntity() instanceof ThrownStar && thrown.isRemoved(), "The star missed");
            pig.discard();
            level.getServer().getPlayerList().remove(player);
        });
    }

    @GameTest(template = "empty", batch = "seraph_arrow", timeoutTicks = 80)
    public static void seraphArrowFollowsFromAnyBow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        var pig = mob(helper, EntityType.PIGLIN_BRUTE, 12.5, 6.5);
        pig.moveTo(at(helper, 12.5, 12, 6.5));
        var arrow = ModSets.SERAPH_ARROW.get() instanceof net.minecraft.world.item.ArrowItem item ? item.createArrow(level, new ItemStack(item), player, new ItemStack(Items.BOW)) : null;
        arrow.setPos(at(helper, 1.5, 13.4, 1.5));
        arrow.shoot(1, .05, 0, 2, 0);
        level.addFreshEntity(arrow);
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "The seraph arrow missed");
            pig.discard();
            level.getServer().getPlayerList().remove(player);
        });
    }

    @GameTest(template = "empty", batch = "storage")
    public static void cratesKeepTheirItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 3, 3));
        for (var block : List.of(ModArsenal.CRATE, ModSets.INFERNO_CRATE, ModSets.INFERNO_CHEST)) {
            level.setBlockAndUpdate(pos, block.get().defaultBlockState());
            int size = block == ModSets.INFERNO_CHEST ? 54 : 27;
            NecroCrate.Storage crate = (NecroCrate.Storage) level.getBlockEntity(pos);
            helper.assertTrue(crate.getContainerSize() == size, block.getId() + " has " + crate.getContainerSize() + " slots");
            crate.setItem(size - 1, new ItemStack(Items.DIAMOND, 5));
            var saved = crate.saveWithFullMetadata(level.registryAccess());
            var loaded = (NecroCrate.Storage) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess());
            helper.assertTrue(loaded.getItem(size - 1).getCount() == 5, block.getId() + " lost its items");
            helper.assertTrue(crate.createMenu(1, player.getInventory(), player).slots.size() == size + 36, block.getId() + " opens the wrong menu");
            crate.clearContent();
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        done(helper, player);
    }
}
