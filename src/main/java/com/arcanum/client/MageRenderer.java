package com.arcanum.client;

import com.arcanum.EnemyMage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EvokerRenderer;
import net.minecraft.resources.ResourceLocation;

/** Illager model in the (otherwise unused) illusioner's blue robes; the Fallen Archmage is drawn larger. */
public class MageRenderer extends EvokerRenderer<EnemyMage> {
	private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/illager/illusioner.png");

	public MageRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
	}

	@Override
	public ResourceLocation getTextureLocation(EnemyMage mage) {
		return TEXTURE;
	}

	@Override
	protected void scale(EnemyMage mage, PoseStack pose, float partialTick) {
		super.scale(mage, pose, partialTick);
		if (mage.boss()) pose.scale(1.3f, 1.3f, 1.3f);
	}
}
