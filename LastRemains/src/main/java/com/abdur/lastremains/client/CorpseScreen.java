package com.abdur.lastremains.client;

import com.abdur.lastremains.data.CorpseData;
import com.abdur.lastremains.inventory.CorpseMenu;
import com.abdur.lastremains.network.CorpsePayloads;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Clean custom dark-slate recovery GUI displaying the dead player's skin portrait,
 * name, decay/grave status, all 41 slots, and server-authoritative Take All / Bury buttons.
 */
public final class CorpseScreen extends AbstractContainerScreen<CorpseMenu> {
    public CorpseScreen(CorpseMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = CorpseMenu.IMAGE_WIDTH;
        this.imageHeight = CorpseMenu.IMAGE_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        int btnY = topPos + 10;
        addRenderableWidget(Button.builder(Component.translatable("gui.lastremains.take_all"), btn ->
                        PacketDistributor.sendToServer(new CorpsePayloads.TakeAllPayload(menu.containerId)))
                .bounds(leftPos + 112, btnY, 56, 16)
                .build());

        if (menu.canBury()) {
            addRenderableWidget(Button.builder(Component.translatable("gui.lastremains.bury"), btn ->
                            PacketDistributor.sendToServer(new CorpsePayloads.BuryCorpsePayload(menu.containerId)))
                    .bounds(leftPos + 112, topPos + 39, 56, 18)
                    .build());
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        // Main outer panel (crisp dark-slate frame)
        graphics.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, 0xFF1A191F);
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF2B2933);
        // Header strip
        graphics.fill(x + 2, y + 2, x + imageWidth - 2, y + 34, 0xFF201E26);
        // Subtle divider above player inventory
        graphics.fill(x + 6, y + 137, x + imageWidth - 6, y + 138, 0xFF474352);

        // Draw crisp slot frames matching CorpseMenu layout
        // Armor (4) + Offhand (1)
        for (int i = 0; i < 4; i++) {
            drawSlotFrame(graphics, x + 8 + i * 18, y + 40);
        }
        drawSlotFrame(graphics, x + 86, y + 40);

        // Corpse main inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotFrame(graphics, x + 8 + col * 18, y + 62 + row * 18);
            }
        }
        // Corpse hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            drawSlotFrame(graphics, x + 8 + col * 18, y + 118);
        }
        // Player inventory (3x9 + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotFrame(graphics, x + 8 + col * 18, y + 140 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotFrame(graphics, x + 8 + col * 18, y + 198);
        }

        // Dead player's skin face portrait
        PlayerSkin skin = PlayerCorpseRenderer.resolveSkin(menu.getOwnerUuid(), menu.getOwnerName(), menu.getOwnerProfile());
        graphics.fill(x + 7, y + 6, x + 31, y + 30, 0xFF141318);
        PlayerFaceRenderer.draw(graphics, skin, x + 8, y + 7, 22);
    }

    private static void drawSlotFrame(GuiGraphics graphics, int sx, int sy) {
        graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF17161B);
        graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF3E3B47);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Owner name (clipped safely to fit next to Take All button)
        String name = menu.getOwnerName();
        if (font.width(name) > 74) {
            name = font.plainSubstrByWidth(name, 68) + "...";
        }
        graphics.drawString(font, name, 34, 8, 0xFFF2ECE1, false);

        String statusKey = menu.isGrave() ? "gui.lastremains.status_grave"
                : switch (menu.getDecayStage()) {
                    case CorpseData.STAGE_SKELETON -> "gui.lastremains.status_skeleton";
                    case CorpseData.STAGE_DECAYED -> "gui.lastremains.status_decayed";
                    default -> "gui.lastremains.status_fresh";
                };
        String subtitle = Component.translatable(statusKey).getString();
        if (menu.getDeathPos() != null) {
            String coords = String.format(" (%d,%d,%d)", menu.getDeathPos().getX(), menu.getDeathPos().getY(), menu.getDeathPos().getZ());
            if (font.width(subtitle + coords) <= 74) {
                subtitle += coords;
            }
        }
        graphics.drawString(font, subtitle, 34, 20, 0xFFAFA7BA, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
