package com.abdur.necromancy.frostworld;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModRealm;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Frost creatures have twice the health and hit twice as hard. Bosses are not in the lists. The sea creatures of the
 * ice maze mod are only strengthened inside the frost realm, so elsewhere that mod plays as it always did.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID)
public final class FrostworldStrength {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "frost_strength");

    private static final Set<String> OWN = Set.of("frost_pales", "frost_wisp", "frost_golem", "frost_cacel", "ice_deer",
            "snow_spirit", "abyssal_fish", "abyssal_lanternfish");
    /** Captain Cornelia and the Maze Mother are bosses and keep their strength. */
    private static final Set<String> MAZE = Set.of("maw", "anglerfish", "eel", "spinefish", "abyssal_scyphoid", "scuttler",
            "shellback", "tortured_soul", "golden_moth");

    private FrostworldStrength() {
    }

    @SubscribeEvent
    public static void joining(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof LivingEntity living))
            return;
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType());
        boolean own = type.getNamespace().equals(NecromancyMod.MODID) && OWN.contains(type.getPath());
        boolean maze = type.getNamespace().equals("aquamirae") && MAZE.contains(type.getPath())
                && event.getLevel().dimension() == ModRealm.FROST_REALM;
        if (own || maze)
            strengthen(living);
    }

    private static void strengthen(LivingEntity living) {
        float share = living.getHealth() / living.getMaxHealth();
        boolean fresh = twice(living, Attributes.MAX_HEALTH);
        twice(living, Attributes.ATTACK_DAMAGE);
        // One loaded from a save already carries the change, and its wounds with it
        if (fresh)
            living.setHealth(living.getMaxHealth() * share);
    }

    /** True when the attribute was doubled just now. */
    private static boolean twice(LivingEntity living, Holder<Attribute> attribute) {
        AttributeInstance instance = living.getAttribute(attribute);
        if (instance == null || instance.hasModifier(ID))
            return false;
        instance.addPermanentModifier(new AttributeModifier(ID, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        return true;
    }
}
