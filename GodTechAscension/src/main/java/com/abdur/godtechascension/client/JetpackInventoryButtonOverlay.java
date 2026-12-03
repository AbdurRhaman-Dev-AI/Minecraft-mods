package com.abdur.godtechascension.client;

import com.abdur.godtechascension.item.AscensionJetpackItem;
import com.abdur.godtechascension.network.GodTechNetwork;
import com.abdur.godtechascension.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Renders a clickable Ascension Jetpack icon button right below active potion effects
 * on the right edge of the player's Inventory screen so clicking (Right or Left)
 * opens the 64-slot Jetpack Storage directly.
 */
public final class JetpackInventoryButtonOverlay {

    public static final int BUTTON_SIZE = 32;

    private JetpackInventoryButtonOverlay() {
    }

    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }
        Screen screen = event.getScreen();
        if (!isSupportedInventoryScreen(screen)) {
            return;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.is(ModItems.ASCENSION_JETPACK.get())) {
            return;
        }

        AbstractContainerScreen<?> containerScreen = (AbstractContainerScreen<?>) screen;
        int[] bounds = computeButtonBounds(containerScreen, player);
        int bx = bounds[0];
        int by = bounds[1];

        int mouseX = event.getMouseX();
        int mouseY = event.getMouseY();
        boolean hovered = isInside(mouseX, mouseY, bx, by);

        GuiGraphics g = event.getGuiGraphics();
        int bg = hovered ? 0xE0212D40 : 0xCC131B26;
        int border = hovered ? 0xFF66EEFF : 0xFF39C5E8;

        g.fill(bx, by, bx + BUTTON_SIZE, by + BUTTON_SIZE, bg);
        g.renderOutline(bx, by, BUTTON_SIZE, BUTTON_SIZE, border);
        g.renderItem(chest, bx + 8, by + 4);

        int used = AscensionJetpackItem.countUsedStorageSlots(chest);
        String badge = used + "/64";
        g.drawCenteredString(mc.font, badge, bx + BUTTON_SIZE / 2, by + 21, hovered ? 0xFF55FFAA : 0xFF39C5E8);

        if (hovered) {
            g.renderComponentTooltip(
                    mc.font,
                    List.of(
                            Component.literal("Ascension Jetpack Storage (" + used + " / 64)")
                                    .withStyle(ChatFormatting.AQUA),
                            Component.literal("Right-Click or Left-Click to Open [B]")
                                    .withStyle(ChatFormatting.GRAY)
                    ),
                    mouseX,
                    mouseY
            );
        }
    }

    public static void onMouseButtonPressedPre(ScreenEvent.MouseButtonPressed.Pre event) {
        int btn = event.getButton();
        if (btn != 0 && btn != 1) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }
        Screen screen = event.getScreen();
        if (!isSupportedInventoryScreen(screen)) {
            return;
        }
        if (!player.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.ASCENSION_JETPACK.get())) {
            return;
        }

        AbstractContainerScreen<?> containerScreen = (AbstractContainerScreen<?>) screen;
        int[] bounds = computeButtonBounds(containerScreen, player);
        if (isInside(event.getMouseX(), event.getMouseY(), bounds[0], bounds[1])) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            PacketDistributor.sendToServer(new GodTechNetwork.OpenJetpackStoragePayload());
            event.setCanceled(true);
        }
    }

    private static boolean isSupportedInventoryScreen(Screen screen) {
        return screen instanceof InventoryScreen
                || (screen instanceof CreativeModeInventoryScreen creative && creative.isInventoryOpen());
    }

    public static int[] computeButtonBounds(AbstractContainerScreen<?> screen, Player player) {
        int left = screen.getGuiLeft() + screen.getXSize() + 2;
        int visibleEffects = (int) player.getActiveEffects().stream()
                .filter(inst -> inst.showIcon())
                .count();
        int top = screen.getGuiTop() + visibleEffects * 33;
        if (top + BUTTON_SIZE > screen.height - 4) {
            top = screen.getGuiTop();
            left = Math.max(4, screen.getGuiLeft() - BUTTON_SIZE - 4);
        }
        return new int[]{left, top};
    }

    private static boolean isInside(double mx, double my, int bx, int by) {
        return mx >= bx && mx < bx + BUTTON_SIZE && my >= by && my < by + BUTTON_SIZE;
    }
}
