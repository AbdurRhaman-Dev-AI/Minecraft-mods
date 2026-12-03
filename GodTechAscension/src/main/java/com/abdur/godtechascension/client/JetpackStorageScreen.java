package com.abdur.godtechascension.client;

import com.abdur.godtechascension.menu.JetpackStorageMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Clean sci-fi 64-slot (8x8) Backpack Storage screen for the Ascension Jetpack.
 */
public class JetpackStorageScreen extends AbstractContainerScreen<JetpackStorageMenu> {

    public JetpackStorageScreen(JetpackStorageMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 252;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 162;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1A202C);
        g.renderOutline(x, y, imageWidth, imageHeight, 0xFF39C5E8);

        // 64 backpack slots (8x8 grid)
        for (int row = 0; row < JetpackStorageMenu.STORAGE_ROWS; row++) {
            for (int col = 0; col < JetpackStorageMenu.STORAGE_COLS; col++) {
                drawSlotBox(g, x + 15 + col * 18, y + 17 + row * 18);
            }
        }

        // Player inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(g, x + 7 + col * 18, y + 171 + row * 18);
            }
        }

        // Player hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            drawSlotBox(g, x + 7 + col * 18, y + 229);
        }
    }

    private static void drawSlotBox(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF0E131A);
        g.renderOutline(x, y, 18, 18, 0xFF2D3A4B);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (GodTechClientSetup.KEY_OPEN_JETPACK_STORAGE.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
