package com.arcanum;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A ruined stone tower (radius 4, three floors linked by a ladder): a mage spawner on the middle floor,
 * loot chests on the ground and top floors, and the Fallen Archmage waiting at the top.
 */
public class MageTowerFeature extends Feature<NoneFeatureConfiguration> {
	private static final int R = 4, HEIGHT = 16;
	private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Arcanum.id("chests/mage_tower"));

	public MageTowerFeature() {
		super(NoneFeatureConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
		WorldGenLevel level = ctx.level();
		RandomSource rnd = ctx.random();
		BlockPos o = ctx.origin();
		BlockState ground = level.getBlockState(o.below());
		if (!ground.isSolid() || !level.getFluidState(o).isEmpty() || !level.getFluidState(o.below()).isEmpty()) return false;

		for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
			int d2 = dx * dx + dz * dz;
			if (d2 > R * R + 1) continue;
			boolean wall = d2 > (R - 1) * (R - 1);
			// Foundation down to solid ground so the tower never floats on a slope.
			for (int y = -1; y >= -6 && !level.getBlockState(o.offset(dx, y, dz)).isSolid(); y--) set(level, o.offset(dx, y, dz), Blocks.STONE_BRICKS.defaultBlockState());
			for (int y = 0; y <= HEIGHT; y++) {
				BlockPos p = o.offset(dx, y, dz);
				BlockState state;
				if (y == 0 || y == HEIGHT) state = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
				else if (wall) {
					boolean window = y % 5 == 2 && (dx == 0 || dz == 0);
					boolean door = dx == 0 && dz == -R && (y == 1 || y == 2);
					state = door ? Blocks.AIR.defaultBlockState() : window ? Blocks.PURPLE_STAINED_GLASS.defaultBlockState() : brick(rnd);
				} else if (y == 5 || y == 10) state = Blocks.DARK_OAK_PLANKS.defaultBlockState();
				else state = Blocks.AIR.defaultBlockState();
				set(level, p, state);
			}
			// Crenellations on top.
			if (wall && (dx + dz) % 2 == 0) set(level, o.offset(dx, HEIGHT + 1, dz), Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState());
		}
		// Ladder against the north side of the south wall, through both upper floors.
		for (int y = 1; y < HEIGHT; y++) set(level, o.offset(0, y, R - 1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		set(level, o.offset(0, 11, -2), Blocks.AMETHYST_CLUSTER.defaultBlockState());

		chest(level, rnd, o.offset(-2, 1, 0));
		chest(level, rnd, o.offset(2, 11, 0));
		set(level, o.offset(2, 6, 0), Blocks.SPAWNER.defaultBlockState());
		if (level.getBlockEntity(o.offset(2, 6, 0)) instanceof SpawnerBlockEntity spawner) spawner.setEntityId(Arcanum.ENEMY_MAGE, rnd);
		set(level, o.offset(-2, 11, 2), Arcanum.MANA_CRYSTAL.defaultBlockState());

		EnemyMage boss = new EnemyMage(Arcanum.FALLEN_ARCHMAGE, level.getLevel());
		boss.moveTo(o.getX() + 0.5, o.getY() + 11, o.getZ() + 0.5, rnd.nextFloat() * 360, 0);
		boss.setPersistenceRequired();
		level.addFreshEntityWithPassengers(boss);
		return true;
	}

	private static BlockState brick(RandomSource rnd) {
		int r = rnd.nextInt(10);
		return (r < 2 ? Blocks.MOSSY_STONE_BRICKS : r < 4 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
	}

	private static void chest(WorldGenLevel level, RandomSource rnd, BlockPos p) {
		set(level, p, Blocks.CHEST.defaultBlockState());
		RandomizableContainer.setBlockEntityLootTable(level, rnd, p, LOOT);
	}

	private static void set(WorldGenLevel level, BlockPos p, BlockState state) {
		level.setBlock(p, state, 2);
	}
}
