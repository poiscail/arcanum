package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.Magic;
import com.arcanum.WandItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public class ArcanumClient implements ClientModInitializer {
	public static final KeyMapping WHEEL_KEY = KeyBindingHelper.registerKeyBinding(
		new KeyMapping("key.arcanum.wheel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.arcanum"));

	@Override
	public void onInitializeClient() {
		MenuScreens.register(Arcanum.ARCANE_TABLE_MENU, ArcaneTableScreen::new);
		EntityRendererRegistry.register(Arcanum.ENEMY_MAGE, MageRenderer::new);
		EntityRendererRegistry.register(Arcanum.FALLEN_ARCHMAGE, MageRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(Magic.TYPE, (magic, context) -> context.player().setAttached(Arcanum.MAGIC, magic));
		HudRenderCallback.EVENT.register(ManaHud::render);
		WorldRenderEvents.AFTER_TRANSLUCENT.register(CastCircleRenderer::render);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (WHEEL_KEY.consumeClick()) {
				if (mc.player == null || mc.screen != null) continue;
				ItemStack stack = mc.player.getMainHandItem();
				if (stack.getItem() instanceof WandItem && !WandItem.spellIds(stack).isEmpty())
					mc.setScreen(new SpellWheelScreen(stack));
			}
		});
	}
}
