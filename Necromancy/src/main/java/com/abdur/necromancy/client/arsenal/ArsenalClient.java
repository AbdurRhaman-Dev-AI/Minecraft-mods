package com.abdur.necromancy.client.arsenal;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.arsenal.NecroAnimated;
import com.abdur.necromancy.arsenal.NecroArmor;
import com.abdur.necromancy.arsenal.NecroCrate;
import com.abdur.necromancy.arsenal.NecroItems;
import com.abdur.necromancy.arsenal.Theme;
import com.abdur.necromancy.client.NearGlowLayer;
import com.abdur.necromancy.client.PurpleSmokeParticle;
import com.abdur.necromancy.client.PurpleSparkParticle;
import com.abdur.necromancy.registry.ModArsenal;
import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModParticles;
import com.abdur.necromancy.registry.ModSets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/** Client side of the Necro arsenal: renderers, particles and tooltips. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class ArsenalClient {
    private ArsenalClient() {
    }

    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        NeoForge.EVENT_BUS.addListener(ArsenalClient::onTooltip);
        // Lets the item model switch to its raised pose while blocking
        event.enqueueWork(() -> ModArsenal.ITEMS.getEntries().stream().filter(item -> item.get() instanceof NecroItems.Shield).forEach(shield ->
                ItemProperties.register(shield.get(), ResourceLocation.withDefaultNamespace("blocking"), (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1 : 0)));
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GRAVE_SERVANT.get(), GraveServantRenderer::new);
        event.registerEntityRenderer(ModEntities.THROWN_STAR.get(), ThrownStarRenderer::new);
        crate(event, ModArsenal.CRATE_ENTITY.get(), "necro_crate");
        crate(event, ModSets.INFERNO_CRATE_ENTITY.get(), "inferno_crate");
        crate(event, ModSets.INFERNO_CHEST_ENTITY.get(), "inferno_chest");
    }

    private static void crate(EntityRenderersEvent.RegisterRenderers event, BlockEntityType<NecroCrate.Storage> type, String model) {
        event.registerBlockEntityRenderer(type, context -> {
            GeoBlockRenderer<NecroCrate.Storage> renderer = new GeoBlockRenderer<>(new DefaultedBlockGeoModel<>(ModArsenal.id(model))) {
                @Override
                public int getViewDistance() {
                    return 32;
                }
            };
            renderer.addRenderLayer(new NearGlowLayer<>(renderer, 20.0));
            return renderer;
        });
    }

    @SubscribeEvent
    public static void onParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.SOUL_SMOKE.get(), PurpleSmokeParticle.Provider::new);
        event.registerSpriteSet(ModParticles.SOUL_SPARK.get(), PurpleSparkParticle.Provider::new);
        event.registerSpriteSet(ModParticles.SOUL_GHOST.get(), SoulGhostParticle.Provider::new);
        event.registerSpriteSet(ModParticles.GLOW_SMOKE.get(), sprites -> tinted(new PurpleSmokeParticle.Provider(sprites), ModParticles.SOUL_SMOKE.get()));
        event.registerSpriteSet(ModParticles.GLOW_SPARK.get(), sprites -> tinted(new PurpleSparkParticle.Provider(sprites), ModParticles.SOUL_SPARK.get()));
        event.registerSpriteSet(ModParticles.GLOW_GHOST.get(), sprites -> tinted(new SoulGhostParticle.Provider(sprites), ModParticles.SOUL_GHOST.get()));
    }

    /** The same particle in the colour the server asked for. */
    private static ParticleProvider<ColorParticleOption> tinted(ParticleProvider<SimpleParticleType> shape, SimpleParticleType type) {
        return (option, level, x, y, z, dx, dy, dz) -> {
            Particle particle = shape.createParticle(type, level, x, y, z, dx, dy, dz);
            if (particle != null)
                particle.setColor(option.getRed(), option.getGreen(), option.getBlue());
            return particle;
        };
    }

    private static void onTooltip(ItemTooltipEvent event) {
        List<Component> lines = event.getToolTip();
        List<Component> added = lines(event.getItemStack().getItem());
        lines.addAll(Math.min(1, lines.size()), added);
    }

    /** The coloured text under an item's name. JEI pages use the same lines. */
    public static List<Component> lines(Item item) {
        List<Component> out = new ArrayList<>();
        if (item instanceof NecroAnimated necro) {
            Theme theme = necro.theme();
            if (necro.rollsAbilities()) {
                out.add(line("tooltip.necromancy.hit", theme.bright));
                if (necro.favourite() != null)
                    out.add(Component.translatable("tooltip.necromancy.favours", necro.favourite().title()).withStyle(theme.dark));
                out.add(line("tooltip.necromancy.souls", theme.dark));
            }
            String own = "tooltip.necromancy." + BuiltInRegistries.ITEM.getKey(item).getPath(), shared = "tooltip.necromancy." + kind(item);
            if (Language.getInstance().has(own))
                out.add(line(own, theme.bright));
            else if (Language.getInstance().has(shared))
                out.add(line(shared, theme.bright));
        } else if (item instanceof NecroArmor armor) {
            Theme theme = armor.theme();
            if (armor instanceof NecroArmor.Wings)
                out.add(line("tooltip.necromancy.wings", theme.bright));
            out.add(line("tooltip.necromancy.armor", theme.bright));
            out.add(line("tooltip.necromancy.armor_set" + (theme == Theme.NECRO ? "" : "_" + theme.id()), theme.dark));
            if (theme == Theme.NECRO)
                out.add(line("tooltip.necromancy.armor_wolf", theme.dark));
        }
        return out;
    }

    /** Tools of every set share the text of their Necro version. */
    private static String kind(Item item) {
        return switch (item) {
            case NecroItems.Pickaxe i -> "necro_pickaxe";
            case NecroItems.Shovel i -> "necro_shovel";
            case NecroItems.Axe i -> "necro_axe";
            case NecroItems.Hoe i -> "necro_hoe";
            case NecroItems.Rod i -> "necro_fishing_rod";
            case NecroItems.Bow i -> "necro_bow";
            case NecroItems.Crossbow i -> "necro_crossbow";
            case NecroItems.Shield i -> "necro_shield";
            default -> "none";
        };
    }

    private static Component line(String key, ChatFormatting color) {
        return Component.translatable(key).withStyle(color);
    }
}
