package com.abdur.necromancy;

import com.abdur.necromancy.arsenal.SetBonus;
import com.abdur.necromancy.arsenal.SoulCombat;
import com.abdur.necromancy.arsenal.ToolLuck;
import com.abdur.necromancy.event.NecromancyEvents;
import com.abdur.necromancy.registry.ModArsenal;
import com.abdur.necromancy.registry.ModAttachments;
import com.abdur.necromancy.registry.ModBosses;
import com.abdur.necromancy.registry.ModCreativeTabs;
import com.abdur.necromancy.registry.ModEffects;
import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModFrost;
import com.abdur.necromancy.registry.ModItems;
import com.abdur.necromancy.registry.ModParticles;
import com.abdur.necromancy.registry.ModPrep;
import com.abdur.necromancy.registry.ModRealm;
import com.abdur.necromancy.registry.ModSounds;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * Main entrypoint for the Necromancy mod (Minecraft 1.21.1 NeoForge).
 */
@Mod(NecromancyMod.MODID)
public class NecromancyMod {

    public static final String MODID = "necromancy";

    public NecromancyMod(IEventBus modEventBus) {
        ModItems.ITEMS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModParticles.PARTICLE_TYPES.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);
        ModEffects.EFFECTS.register(modEventBus);
        ModAttachments.ATTACHMENTS.register(modEventBus);
        ModArsenal.register(modEventBus);
        ModBosses.register(modEventBus);
        ModRealm.register(modEventBus);
        ModFrost.register(modEventBus);
        com.abdur.necromancy.frost.FrostStory.register(modEventBus);
        com.abdur.necromancy.registry.ModVoid.register(modEventBus);
        com.abdur.necromancy.guide.ModGuide.register(modEventBus);
        com.abdur.necromancy.overworld.OverworldRegistry.register(modEventBus);
        com.abdur.necromancy.demonworld.DemonWorld.register(modEventBus);
        com.abdur.necromancy.voidworld.VoidWorldRegistry.register(modEventBus);
        com.abdur.necromancy.voidvillage.VoidVillage.register(modEventBus);
        com.abdur.necromancy.water.WaterLife.register(modEventBus);
        com.abdur.necromancy.wildlife.Wildlife.register(modEventBus);
        com.abdur.necromancy.giants.ModGiants.register(modEventBus);
        com.abdur.necromancy.grove.GroveRegistry.register(modEventBus);
        com.abdur.necromancy.wolf.ModWolf.register(modEventBus);
        com.abdur.necromancy.abyss.Abyss.register(modEventBus);
        ModPrep.register(modEventBus);
        com.abdur.necromancy.registry.ModDemon.register(modEventBus);
        com.abdur.necromancy.demon.DemonStory.register(modEventBus);
        com.abdur.necromancy.registry.ModAncient.register(modEventBus);
        com.abdur.necromancy.temple.TempleStory.register(modEventBus);
        com.abdur.necromancy.realm.RealmZone.register(modEventBus);
        com.abdur.necromancy.frostworld.RedShipbreakerPayload.register(modEventBus);
        SoulCombat.register();
        ToolLuck.register();
        SetBonus.register();
        com.abdur.necromancy.realm.MoreVillages.register();
        com.abdur.necromancy.realm.RealmSites.register();
        com.abdur.necromancy.mobs.Feuds.register();
        com.abdur.necromancy.story.ModStory.register(modEventBus);
        com.abdur.necromancy.ending.ModEnding.register(modEventBus);
        NecromancyEvents.register(modEventBus);
    }
}
