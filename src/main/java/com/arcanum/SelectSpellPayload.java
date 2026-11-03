package com.arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: "select spell #index on the wand in my main hand". */
public record SelectSpellPayload(int index) implements CustomPacketPayload {
	public static final Type<SelectSpellPayload> TYPE = new Type<>(Arcanum.id("select_spell"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SelectSpellPayload> CODEC =
		StreamCodec.composite(ByteBufCodecs.VAR_INT, SelectSpellPayload::index, SelectSpellPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
