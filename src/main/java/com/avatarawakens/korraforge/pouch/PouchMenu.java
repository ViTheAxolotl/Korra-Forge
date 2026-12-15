package com.avatarawakens.korraforge.pouch;

import com.avatarawakens.korraforge.relic.RelicItems;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The pouch's 18 slots over your inventory (2.17.0). The slot holding the open pouch can't be moved. */
public class PouchMenu extends AbstractContainerMenu {
    public static final int OFFHAND = -2;
    private final Container pouch;
    private final ItemStack stack;
    private final int locked;

    /** Client side. */
    public PouchMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, ItemStack.EMPTY, buf.readVarInt());
    }

    public PouchMenu(int id, Inventory inv, ItemStack stack, int locked) {
        super(RelicItems.POUCH_MENU.get(), id);
        this.stack = stack;
        this.locked = locked;
        NonNullList<ItemStack> items = stack.isEmpty() ? NonNullList.withSize(Pouch.SIZE, ItemStack.EMPTY) : Pouch.load(stack);
        SimpleContainer c = new SimpleContainer(Pouch.SIZE) {
            @Override
            public void setChanged() {
                super.setChanged();
                if (!PouchMenu.this.stack.isEmpty()) {
                    NonNullList<ItemStack> now = NonNullList.withSize(Pouch.SIZE, ItemStack.EMPTY);
                    for (int i = 0; i < Pouch.SIZE; i++) now.set(i, getItem(i));
                    Pouch.save(PouchMenu.this.stack, now);
                }
            }

            @Override
            public boolean canPlaceItem(int slot, ItemStack s) {
                return Pouch.allowed(s);
            }
        };
        for (int i = 0; i < Pouch.SIZE; i++) c.setItem(i, items.get(i));
        this.pouch = c;
        for (int r = 0; r < 2; r++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(c, col + r * 9, 8 + col * 18, 18 + r * 18) {
                    @Override
                    public boolean mayPlace(ItemStack s) {
                        return Pouch.allowed(s);
                    }

                    @Override
                    public int getMaxStackSize(ItemStack s) {
                        return Pouch.maxStack(s);
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 64;
                    }
                });
            }
        }
        int top = 67;
        for (int r = 0; r < 3; r++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col + r * 9 + 9, 8 + col * 18, top + r * 18));
        }
        for (int col = 0; col < 9; col++) {
            final int index = col;
            addSlot(new Slot(inv, col, 8 + col * 18, top + 58) {
                @Override
                public boolean mayPickup(Player p) {
                    return index != PouchMenu.this.locked && super.mayPickup(p);
                }
            });
        }
    }

    @Override
    public void clicked(int slot, int button, net.minecraft.world.inventory.ClickType type, Player player) {
        // Number keys can't swap the open pouch out of its slot either.
        if (type == net.minecraft.world.inventory.ClickType.SWAP && (button == locked || (locked == OFFHAND && button == 40))) return;
        super.clicked(slot, button, type, player);
    }

    @Override
    public boolean stillValid(Player player) {
        if (stack.isEmpty()) return true;
        ItemStack held = locked == OFFHAND ? player.getOffhandItem() : player.getInventory().getItem(locked);
        return held == stack;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem();
        if (index < Pouch.SIZE) {
            // Pouch -> inventory: Inventory.add splits bottles into single stacks properly.
            ItemStack moving = s.copy();
            player.getInventory().add(moving);
            if (moving.getCount() == s.getCount()) return ItemStack.EMPTY;
            slot.set(moving.isEmpty() ? ItemStack.EMPTY : moving);
        } else {
            if (!Pouch.allowed(s) || s.getItem() instanceof BendersPouch) return ItemStack.EMPTY;
            NonNullList<ItemStack> items = NonNullList.withSize(Pouch.SIZE, ItemStack.EMPTY);
            for (int i = 0; i < Pouch.SIZE; i++) items.set(i, pouch.getItem(i).copy());
            ItemStack left = Pouch.insert(items, s);
            if (left.getCount() == s.getCount()) return ItemStack.EMPTY;
            for (int i = 0; i < Pouch.SIZE; i++) pouch.setItem(i, items.get(i));
            slot.set(left);
        }
        pouch.setChanged();
        return ItemStack.EMPTY;
    }
}
