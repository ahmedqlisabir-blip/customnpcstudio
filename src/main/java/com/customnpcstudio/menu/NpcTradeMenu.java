package com.customnpcstudio.menu;

import com.customnpcstudio.entity.CustomNpcEntity;
import com.customnpcstudio.init.ModMenus;
import com.customnpcstudio.npc.NpcData.TradeOffer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class NpcTradeMenu extends AbstractContainerMenu {
    public final int entityId;
    public final boolean editorMode;
    public final SimpleContainer ghostInv = new SimpleContainer(CustomNpcEntity.MAX_TRADES * 3);
    public final List<TradeOffer> clientOffers = new ArrayList<>();
    public final List<Integer> realIndices = new ArrayList<>();
    public final List<Integer> usedCounts = new ArrayList<>();

    public NpcTradeMenu(int winId, Inventory inv, FriendlyByteBuf buf) {
        super(ModMenus.NPC_TRADE.get(), winId);
        this.entityId = buf.readInt();
        this.editorMode = buf.readBoolean();
        readOffers(buf.readNbt());
        initSlots(inv);
    }

    public NpcTradeMenu(int winId, Inventory inv, CustomNpcEntity npc, boolean editorMode) {
        super(ModMenus.NPC_TRADE.get(), winId);
        this.entityId = npc.getId();
        this.editorMode = editorMode;
        if (editorMode) {
            for (int i = 0; i < npc.tradeOffers.size() && i < CustomNpcEntity.MAX_TRADES; i++) {
                TradeOffer o = npc.tradeOffers.get(i);
                ghostInv.setItem(i * 3, o.costA.copy());
                ghostInv.setItem(i * 3 + 1, o.costB.copy());
                ghostInv.setItem(i * 3 + 2, o.result.copy());
            }
        }
        initSlots(inv);
    }

    private void readOffers(CompoundTag tag) {
        clientOffers.clear(); realIndices.clear(); usedCounts.clear();
        if (tag == null) return;
        ListTag list = tag.getList("Offers", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && i < CustomNpcEntity.MAX_TRADES; i++) {
            CompoundTag t = list.getCompound(i);
            TradeOffer o = TradeOffer.load(t);
            clientOffers.add(o);
            realIndices.add(t.getInt("RealIdx"));
            usedCounts.add(t.getInt("Used"));
            if (editorMode) {
                ghostInv.setItem(i * 3, o.costA.copy());
                ghostInv.setItem(i * 3 + 1, o.costB.copy());
                ghostInv.setItem(i * 3 + 2, o.result.copy());
            }
        }
    }

    private void initSlots(Inventory inv) {
        if (editorMode) {
            for (int i = 0; i < CustomNpcEntity.MAX_TRADES; i++) {
                int col = i / 4, row = i % 4;
                int bx = 18 + col * 164, by = 24 + row * 28;
                addSlot(new GhostSlot(ghostInv, i * 3, bx, by));
                addSlot(new GhostSlot(ghostInv, i * 3 + 1, bx + 20, by));
                addSlot(new GhostSlot(ghostInv, i * 3 + 2, bx + 54, by));
            }
        }
        int invX = 94, invY = 148;
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                addSlot(new Slot(inv, c + r * 9 + 9, invX + c * 18, invY + r * 18));
        for (int c = 0; c < 9; c++)
            addSlot(new Slot(inv, c, invX + c * 18, invY + 58));
    }

    @Override
    public void clicked(int slotId, int dragType, ClickType type, Player player) {
        if (editorMode && slotId >= 0 && slotId < CustomNpcEntity.MAX_TRADES * 3) {
            ItemStack carried = getCarried();
            if (!carried.isEmpty()) {
                ItemStack copy = carried.copy();
                if (dragType == 1) copy.setCount(1);
                ghostInv.setItem(slotId, copy);
            } else {
                ItemStack cur = ghostInv.getItem(slotId);
                if (dragType == 0) ghostInv.setItem(slotId, ItemStack.EMPTY);
                else if (!cur.isEmpty()) cur.setCount(Math.min(cur.getMaxStackSize(), cur.getCount() + 1));
            }
            broadcastChanges();
            return;
        }
        super.clicked(slotId, dragType, type, player);
    }

    @Override public ItemStack quickMoveStack(Player p, int idx) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player p) {
        Entity e = p.level().getEntity(entityId);
        return e instanceof CustomNpcEntity && p.distanceToSqr(e) < 64.0D;
    }

    private static class GhostSlot extends Slot {
        GhostSlot(SimpleContainer c, int i, int x, int y) { super(c, i, x, y); }
        @Override public boolean mayPlace(ItemStack s) { return false; }
        @Override public boolean mayPickup(Player p) { return false; }
    }
}
