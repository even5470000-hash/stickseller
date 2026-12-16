package com.stickseller;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.lwjgl.glfw.GLFW;

public class StickSellerClient implements ClientModInitializer {
    private static final int WAIT_TICKS = 3;
    private static final int MAX_STEPS = 4000;

    private boolean wasPressed = false;
    private boolean running = false;
    private boolean selectStep = true;
    private int wait = 0;
    private int steps = 0;
    private int sold = 0;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft mc) {
        long window = mc.getWindow().handle();
        boolean shift = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        boolean k = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_K) == GLFW.GLFW_PRESS;
        boolean pressed = shift && k;

        if (pressed && !wasPressed && !running && mc.screen instanceof MerchantScreen) {
            running = true;
            selectStep = true;
            wait = 0;
            steps = 0;
            sold = 0;
        }
        wasPressed = pressed;

        if (!running) return;

        if (!(mc.screen instanceof MerchantScreen screen) || mc.player == null
                || mc.gameMode == null || mc.getConnection() == null) {
            stop(mc);
            return;
        }
        if (wait > 0) { wait--; return; }
        if (++steps > MAX_STEPS) { stop(mc); return; }

        MerchantMenu menu = screen.getMenu();

        if (selectStep) {
            int index = findStickOffer(menu.getOffers());
            if (index < 0) { stop(mc); return; }
            menu.setSelectionHint(index);
            menu.tryMoveItems(index);
            mc.getConnection().send(new ServerboundSelectTradePacket(index));
            selectStep = false;
            wait = WAIT_TICKS;
        } else {
            if (menu.getSlot(2).getItem().isEmpty()) { stop(mc); return; }
            mc.gameMode.handleInventoryMouseClick(
                    menu.containerId, 2, 0, ClickType.QUICK_MOVE, mc.player);
            sold++;
            selectStep = true;
            wait = WAIT_TICKS;
        }
    }

    private static int findStickOffer(MerchantOffers offers) {
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer o = offers.get(i);
            if (!o.isOutOfStock() && o.getCostA().is(Items.STICK)) return i;
        }
        return -1;
    }

    private void stop(Minecraft mc) {
        running = false;
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("Stick Seller: sold " + sold + " trade(s)"), true);
        }
    }
}
