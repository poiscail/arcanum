package com.arcanum;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class Arcanum implements ModInitializer {
	public static final String MOD_ID = "arcanum";

	// Data stored on items. Declared before the items, which use SPELLS as a default.
	public static final DataComponentType<List<String>> SPELLS = component("spells", Codec.STRING.listOf(), ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()));
	public static final DataComponentType<Integer> SELECTED = component("selected_spell", Codec.INT, ByteBufCodecs.VAR_INT);
	public static final DataComponentType<String> SCROLL_SPELL = component("scroll_spell", Codec.STRING, ByteBufCodecs.STRING_UTF8);

	// Per-player mana and magic circle, saved with the player and kept on death.
	public static final AttachmentType<Magic> MAGIC = AttachmentRegistry.<Magic>builder()
		.persistent(Magic.CODEC).initializer(Magic::initial).copyOnDeath().buildAndRegister(id("magic"));

	public static final EntityType<EnemyMage> ENEMY_MAGE = entity("enemy_mage", 0.6f, 1.95f);
	public static final EntityType<EnemyMage> FALLEN_ARCHMAGE = entity("fallen_archmage", 0.8f, 2.5f);

	public static final Item ARCANE_DUST = register("arcane_dust", new Item(new Item.Properties()));
	public static final Item MANA_POTION = register("mana_potion", new ManaPotionItem());
	public static final Item GRIMOIRE = register("grimoire", new GrimoireItem());
	public static final Item ARCHMAGE_HEART = register("archmage_heart", new ArchmageHeartItem());
	public static final Item ENEMY_MAGE_EGG = register("enemy_mage_spawn_egg", new SpawnEggItem(ENEMY_MAGE, 0x2B3A8C, 0xB070FF, new Item.Properties()));
	public static final Item FALLEN_ARCHMAGE_EGG = register("fallen_archmage_spawn_egg", new SpawnEggItem(FALLEN_ARCHMAGE, 0x1A0F2E, 0xFFD700, new Item.Properties()));
	public static final Item SPELL_SCROLL = register("spell_scroll", new SpellScrollItem());
	public static final Item APPRENTICE_WAND = register("apprentice_wand", new WandItem(1, Rarity.COMMON, Spell.BOLT));
	public static final Item FLAME_WAND = register("flame_wand", new WandItem(2, Rarity.UNCOMMON, Spell.FLAME));
	public static final Item STORM_STAFF = register("storm_staff", new WandItem(3, Rarity.RARE, Spell.STORM));
	public static final Item ARCHMAGE_STAFF = register("archmage_staff", new WandItem(4, Rarity.EPIC, Spell.METEOR));

	public static final Block ARCANE_TABLE = Registry.register(BuiltInRegistries.BLOCK, id("arcane_table"), new ArcaneTableBlock(
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.5f).sound(SoundType.AMETHYST).lightLevel(s -> 7)));
	public static final Item ARCANE_TABLE_ITEM = register("arcane_table", new BlockItem(ARCANE_TABLE, new Item.Properties()));
	public static final Block MANA_CRYSTAL = Registry.register(BuiltInRegistries.BLOCK, id("mana_crystal"), new Block(
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(s -> 9)));
	public static final Item MANA_CRYSTAL_ITEM = register("mana_crystal", new BlockItem(MANA_CRYSTAL, new Item.Properties()));
	public static final Feature<NoneFeatureConfiguration> MAGE_TOWER = Registry.register(BuiltInRegistries.FEATURE, id("mage_tower"), new MageTowerFeature());
	public static final MenuType<ArcaneTableMenu> ARCANE_TABLE_MENU = Registry.register(BuiltInRegistries.MENU, id("arcane_table"),
		new MenuType<>(ArcaneTableMenu::new, FeatureFlags.VANILLA_SET));

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	private static Item register(String id, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, id(id), item);
	}

	private static EntityType<EnemyMage> entity(String id, float width, float height) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, id(id), FabricEntityType.Builder.createMob(EnemyMage::new, MobCategory.MONSTER,
				b -> b.spawnRestriction(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules))
			.sized(width, height).clientTrackingRange(8).build(id));
	}

	private static <T> DataComponentType<T> component(String id, Codec<T> codec, StreamCodec<? super RegistryFriendlyByteBuf, T> stream) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id(id), DataComponentType.<T>builder().persistent(codec).networkSynchronized(stream).build());
	}

	// Tiny tick scheduler for spells that play out over time (black hole, void ray).
	private record Task(long at, Runnable run) {}
	private static final List<Task> TASKS = new ArrayList<>();
	private static long tick;

	public static void schedule(int delayTicks, Runnable run) {
		TASKS.add(new Task(tick + delayTicks, run));
	}

	@Override
	public void onInitialize() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("arcanum"), FabricItemGroup.builder()
			.title(Component.translatable("itemGroup.arcanum")).icon(() -> new ItemStack(ARCHMAGE_STAFF)).displayItems((params, entries) -> {
			entries.accept(ARCANE_TABLE_ITEM);
			entries.accept(ARCANE_DUST);
			entries.accept(MANA_CRYSTAL_ITEM);
			entries.accept(MANA_POTION);
			entries.accept(GRIMOIRE);
			entries.accept(ARCHMAGE_HEART);
			entries.accept(ENEMY_MAGE_EGG);
			entries.accept(FALLEN_ARCHMAGE_EGG);
			entries.accept(APPRENTICE_WAND);
			entries.accept(FLAME_WAND);
			entries.accept(STORM_STAFF);
			entries.accept(ARCHMAGE_STAFF);
			java.util.Arrays.stream(Spell.values()).sorted(java.util.Comparator.comparingInt(s -> s.tier)).forEach(s -> entries.accept(SpellScrollItem.of(s)));
		}).build());

		FabricDefaultAttributeRegistry.register(ENEMY_MAGE, EnemyMage.mageAttributes());
		FabricDefaultAttributeRegistry.register(FALLEN_ARCHMAGE, EnemyMage.archmageAttributes());
		var overworldLand = BiomeSelectors.foundInOverworld().and(BiomeSelectors.tag(BiomeTags.IS_OCEAN).negate()).and(BiomeSelectors.tag(BiomeTags.IS_RIVER).negate());
		BiomeModifications.addSpawn(overworldLand, MobCategory.MONSTER, ENEMY_MAGE, 4, 1, 2);
		BiomeModifications.addFeature(overworldLand, GenerationStep.Decoration.SURFACE_STRUCTURES, ResourceKey.create(Registries.PLACED_FEATURE, id("mage_tower")));
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, ResourceKey.create(Registries.PLACED_FEATURE, id("mana_crystal")));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			tick++;
			// Regen also re-syncs every half second, which covers joins, respawns and dimension changes.
			if (tick % 10 == 0) server.getPlayerList().getPlayers().forEach(Magic::regen);
			List<Task> due = TASKS.stream().filter(t -> t.at <= tick).toList();
			TASKS.removeAll(due);
			due.forEach(t -> t.run.run());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TASKS.clear());

		PayloadTypeRegistry.playS2C().register(Magic.TYPE, Magic.STREAM_CODEC);
		PayloadTypeRegistry.playC2S().register(SelectSpellPayload.TYPE, SelectSpellPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SelectSpellPayload.TYPE, (payload, context) -> {
			ItemStack stack = context.player().getMainHandItem();
			List<String> ids = WandItem.spellIds(stack);
			if (!(stack.getItem() instanceof WandItem) || payload.index() < 0 || payload.index() >= ids.size()) return;
			stack.set(SELECTED, payload.index());
			Spell s = WandItem.selected(stack);
			if (s != null) context.player().displayClientMessage(
				Component.translatable("arcanum.selected", s.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE), true);
		});
	}
}
