package com.arcanum;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Slot 0: wand, slot 1: spell scroll. Button 0 inscribes the scroll; button 10+i removes spell i. */
public class ArcaneTableMenu extends AbstractContainerMenu {
	public static final int INSCRIBE = 0, REMOVE = 10;

	private final Container table = new SimpleContainer(2);
	private final ContainerLevelAccess access;

	public ArcaneTableMenu(int id, Inventory inv) {
		this(id, inv, ContainerLevelAccess.NULL);
	}

	public ArcaneTableMenu(int id, Inventory inv, ContainerLevelAccess access) {
		super(Arcanum.ARCANE_TABLE_MENU, id);
		this.access = access;
		addSlot(new Slot(table, 0, 20, 22) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.getItem() instanceof WandItem;
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		addSlot(new Slot(table, 1, 20, 46) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.getItem() instanceof SpellScrollItem;
			}
		});
		for (int row = 0; row < 3; row++)
			for (int col = 0; col < 9; col++)
				addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 108 + row * 18));
		for (int col = 0; col < 9; col++)
			addSlot(new Slot(inv, col, 8 + col * 18, 166));
	}

	public ItemStack wand() {
		return table.getItem(0);
	}

	public ItemStack scroll() {
		return table.getItem(1);
	}

	/** Why the scroll can't be inscribed right now, or null if it can. Shared by server check and client UI. */
	public static Component problem(ItemStack wand, ItemStack scroll, Player player) {
		if (!(wand.getItem() instanceof WandItem w)) return Component.translatable("arcanum.err.no_wand");
		Spell s = SpellScrollItem.spell(scroll);
		if (s == null) return Component.translatable("arcanum.err.no_scroll");
		List<String> ids = WandItem.spellIds(wand);
		if (ids.contains(s.id())) return Component.translatable("arcanum.err.known");
		if (s.requiredCircle() > w.maxCircle()) return Component.translatable("arcanum.err.tier", Magic.ROMAN[w.maxCircle()]);
		if (ids.size() >= w.slots()) return Component.translatable("arcanum.err.full");
		if (!player.getAbilities().instabuild && player.experienceLevel < s.inscribeCost())
			return Component.translatable("arcanum.err.levels", s.inscribeCost());
		return null;
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		ItemStack wand = wand();
		if (!(wand.getItem() instanceof WandItem)) return false;
		List<String> ids = new ArrayList<>(WandItem.spellIds(wand));
		if (button == INSCRIBE) {
			if (problem(wand, scroll(), player) != null) return false;
			Spell s = SpellScrollItem.spell(scroll());
			if (!player.getAbilities().instabuild) player.giveExperienceLevels(-s.inscribeCost());
			ids.add(s.id());
			scroll().shrink(1);
		} else if (button >= REMOVE && button - REMOVE < ids.size()) {
			// Removing gives the scroll back, so spells can be moved to a better wand.
			Spell removed = Spell.byId(ids.remove(button - REMOVE));
			if (removed != null) {
				ItemStack back = SpellScrollItem.of(removed);
				if (scroll().isEmpty()) table.setItem(1, back);
				else player.getInventory().placeItemBackInInventory(back);
			}
		} else {
			return false;
		}
		wand.set(Arcanum.SPELLS, List.copyOf(ids));
		wand.set(Arcanum.SELECTED, 0);
		table.setChanged();
		return true;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) return ItemStack.EMPTY;
		ItemStack stack = slot.getItem(), copy = stack.copy();
		if (index < 2) {
			if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
		} else if (stack.getItem() instanceof WandItem) {
			if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
		} else if (stack.getItem() instanceof SpellScrollItem) {
			if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
		} else {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
		else slot.setChanged();
		return copy;
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		access.execute((level, pos) -> clearContainer(player, table));
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, Arcanum.ARCANE_TABLE);
	}
}
