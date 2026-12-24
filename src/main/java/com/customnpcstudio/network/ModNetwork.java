package com.customnpcstudio.network;

import com.customnpcstudio.CustomNpcStudio;
import com.customnpcstudio.client.ClientPacketHandler;
import com.customnpcstudio.entity.CustomNpcEntity;
import com.customnpcstudio.menu.NpcTradeMenu;
import com.customnpcstudio.npc.NpcData.*;
import com.customnpcstudio.world.NpcWorldData;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.Supplier;

public class ModNetwork {
    private static final String PROTO = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CustomNpcStudio.MODID, "main"), () -> PROTO, PROTO::equals, PROTO::equals);

    public static void register() {
        int id = 0;
        CH.registerMessage(id++, S2CHub.class, S2CHub::enc, S2CHub::dec, S2CHub::handle);
        CH.registerMessage(id++, S2CDialogue.class, S2CDialogue::enc, S2CDialogue::dec, S2CDialogue::handle);
        CH.registerMessage(id++, S2CQuests.class, S2CQuests::enc, S2CQuests::dec, S2CQuests::handle);
        CH.registerMessage(id++, S2CEditor.class, S2CEditor::enc, S2CEditor::dec, S2CEditor::handle);
        CH.registerMessage(id++, C2SHubAction.class, C2SHubAction::enc, C2SHubAction::dec, C2SHubAction::handle);
        CH.registerMessage(id++, C2SDialogueChoice.class, C2SDialogueChoice::enc, C2SDialogueChoice::dec, C2SDialogueChoice::handle);
        CH.registerMessage(id++, C2SQuestAction.class, C2SQuestAction::enc, C2SQuestAction::dec, C2SQuestAction::handle);
        CH.registerMessage(id++, C2SSaveConfig.class, C2SSaveConfig::enc, C2SSaveConfig::dec, C2SSaveConfig::handle);
        CH.registerMessage(id++, C2SOpenTrade.class, C2SOpenTrade::enc, C2SOpenTrade::dec, C2SOpenTrade::handle);
        CH.registerMessage(id++, C2SExecuteTrade.class, C2SExecuteTrade::enc, C2SExecuteTrade::dec, C2SExecuteTrade::handle);
        CH.registerMessage(id++, C2SSaveTradeMeta.class, C2SSaveTradeMeta::enc, C2SSaveTradeMeta::dec, C2SSaveTradeMeta::handle);
        CH.registerMessage(id++, C2STemplate.class, C2STemplate::enc, C2STemplate::dec, C2STemplate::handle);
        CH.registerMessage(id++, C2SWaypoint.class, C2SWaypoint::enc, C2SWaypoint::dec, C2SWaypoint::handle);
    }

    public static void toPlayer(ServerPlayer sp, Object msg) { CH.send(PacketDistributor.PLAYER.with(() -> sp), msg); }

    // Вызывается из noirkit после завершения броска кубиков 2d6
    public static void openDialogueById(ServerPlayer sp, int entityId, String nodeId) {
        if (sp != null && sp.level().getEntity(entityId) instanceof CustomNpcEntity npc) {
            sendOpenDialogue(sp, npc, nodeId);
        }
    }

    public static void sendOpenHub(ServerPlayer sp, CustomNpcEntity npc) {
        toPlayer(sp, new S2CHub(npc.getId(), npc.getDisplayNameString(), npc.getModuleFlags(), sp.hasPermissions(2)));
    }

    public static void sendOpenDialogue(ServerPlayer sp, CustomNpcEntity npc, String nodeId) {
        DialogueNode node = npc.getNode(nodeId);
        if (node == null) { sp.sendSystemMessage(Component.literal("§7У этого NPC ещё нет диалогов.")); return; }
        CompoundTag nt = new CompoundTag();
        nt.putString("Id", node.id);
        nt.putString("Text", node.text.replace("{player}", sp.getName().getString()));
        nt.putString("Sound", node.sound == null ? "" : node.sound);
        ListTag opts = new ListTag();
        for (int i = 0; i < node.options.size(); i++) {
            DialogueOption o = node.options.get(i);
            if (!npc.isOptionVisible(sp, o)) continue;
            CompoundTag ot = new CompoundTag();
            ot.putInt("RealIdx", i); ot.putString("Label", o.label); ot.putString("Tag", o.tag); ot.putString("Icon", o.icon.name());
            opts.add(ot);
        }
        nt.put("Options", opts);
        toPlayer(sp, new S2CDialogue(npc.getId(), npc.getDisplayNameString(), nt));
    }

    public static void sendOpenQuests(ServerPlayer sp, CustomNpcEntity npc) {
        CompoundTag root = new CompoundTag(); ListTag list = new ListTag();
        if (npc.level() instanceof ServerLevel sl) {
            NpcWorldData wd = NpcWorldData.get(sl); UUID pid = sp.getUUID();
            for (QuestData q : npc.quests) {
                CompoundTag qt = q.save();
                boolean done = wd.isCompleted(pid, q.id), act = wd.isActive(pid, q.id);
                qt.putString("State", done ? "DONE" : act ? "ACTIVE" : "NEW");
                if (act) {
                    NpcWorldData.QuestProgress qp = wd.playerData(pid).activeQuests.get(q.id);
                    ListTag progs = new ListTag();
                    for (int i = 0; i < q.objectives.size(); i++) {
                        QuestObjective o = q.objectives.get(i);
                        progs.add(IntTag.valueOf(o.type == ObjectiveType.FETCH_ITEMS ? NpcWorldData.countItem(sp, o.targetId) : qp.counts.get(i)));
                    }
                    qt.put("Prog", progs); qt.putBoolean("CanTurnIn", wd.areObjectivesMet(sp, qp));
                }
                list.add(qt);
            }
        }
        root.put("Quests", list); toPlayer(sp, new S2CQuests(npc.getId(), npc.getDisplayNameString(), root));
    }

    public static void sendOpenEditor(ServerPlayer sp, CustomNpcEntity npc) {
        if (!sp.hasPermissions(2)) return;
        CompoundTag meta = new CompoundTag();
        if (npc.level() instanceof ServerLevel sl) {
            NpcWorldData wd = NpcWorldData.get(sl);
            ListTag tpls = new ListTag(); wd.getTemplateNames().forEach(s -> tpls.add(StringTag.valueOf(s))); meta.put("Templates", tpls);
            ListTag npcs = new ListTag(); wd.getAllNpcs().forEach(e -> npcs.add(e.save())); meta.put("NpcList", npcs);
        }
        toPlayer(sp, new S2CEditor(npc.getId(), npc.saveConfig(true), meta));
    }

    private static boolean hasItems(Inventory inv, ItemStack cost) {
        if (cost.isEmpty()) return true; int need = cost.getCount();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameTags(s, cost)) need -= s.getCount();
        }
        return need <= 0;
    }
    private static void takeItems(Inventory inv, ItemStack cost) {
        if (cost.isEmpty()) return; int left = cost.getCount();
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameTags(s, cost)) { int take = Math.min(left, s.getCount()); s.shrink(take); left -= take; }
        }
        inv.setChanged();
    }

    public record S2CHub(int id, String name, byte flags, boolean admin) {
        static void enc(S2CHub m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeUtf(m.name); b.writeByte(m.flags); b.writeBoolean(m.admin); }
        static S2CHub dec(FriendlyByteBuf b) { return new S2CHub(b.readInt(), b.readUtf(), b.readByte(), b.readBoolean()); }
        static void handle(S2CHub m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.openHub(m.id, m.name, m.flags, m.admin)));
            c.get().setPacketHandled(true);
        }
    }
    public record S2CDialogue(int id, String name, CompoundTag node) {
        static void enc(S2CDialogue m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeUtf(m.name); b.writeNbt(m.node); }
        static S2CDialogue dec(FriendlyByteBuf b) { return new S2CDialogue(b.readInt(), b.readUtf(), b.readNbt()); }
        static void handle(S2CDialogue m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.openDialogue(m.id, m.name, m.node)));
            c.get().setPacketHandled(true);
        }
    }
    public record S2CQuests(int id, String name, CompoundTag data) {
        static void enc(S2CQuests m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeUtf(m.name); b.writeNbt(m.data); }
        static S2CQuests dec(FriendlyByteBuf b) { return new S2CQuests(b.readInt(), b.readUtf(), b.readNbt()); }
        static void handle(S2CQuests m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.openQuests(m.id, m.name, m.data)));
            c.get().setPacketHandled(true);
        }
    }
    public record S2CEditor(int id, CompoundTag cfg, CompoundTag meta) {
        static void enc(S2CEditor m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeNbt(m.cfg); b.writeNbt(m.meta); }
        static S2CEditor dec(FriendlyByteBuf b) { return new S2CEditor(b.readInt(), b.readNbt(), b.readNbt()); }
        static void handle(S2CEditor m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.openEditor(m.id, m.cfg, m.meta)));
            c.get().setPacketHandled(true);
        }
    }

    public record C2SHubAction(int id, byte act) {
        static void enc(C2SHubAction m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeByte(m.act); }
        static C2SHubAction dec(FriendlyByteBuf b) { return new C2SHubAction(b.readInt(), b.readByte()); }
        static void handle(C2SHubAction m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer sp = c.get().getSender();
                if (sp != null && sp.level().getEntity(m.id) instanceof CustomNpcEntity npc) {
                    if (m.act == 0 && npc.hasModule(CustomNpcEntity.FLAG_DIALOGUE)) sendOpenDialogue(sp, npc, npc.resolveStartNode(sp));
                    else if (m.act == 1 && npc.hasModule(CustomNpcEntity.FLAG_TRADING)) npc.openTrade(sp, false);
                    else if (m.act == 2 && npc.hasModule(CustomNpcEntity.FLAG_QUESTS)) sendOpenQuests(sp, npc);
                    else if (m.act == 3 && sp.hasPermissions(2)) sendOpenEditor(sp, npc);
                }
            });
            c.get().setPacketHandled(true);
        }
    }
    public record C2SDialogueChoice(int id, String nodeId, int realIdx) {
        static void enc(C2SDialogueChoice m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeUtf(m.nodeId); b.writeInt(m.realIdx); }
        static C2SDialogueChoice dec(FriendlyByteBuf b) { return new C2SDialogueChoice(b.readInt(), b.readUtf(), b.readInt()); }
        static void handle(C2SDialogueChoice m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer sp = c.get().getSender();
                if (sp == null || !(sp.level() instanceof ServerLevel sl)) return;
                if (!(sl.getEntity(m.id) instanceof CustomNpcEntity npc)) return;
                DialogueNode node = npc.getNode(m.nodeId);
                if (node == null || m.realIdx < 0 || m.realIdx >= node.options.size()) return;
                DialogueOption opt = node.options.get(m.realIdx);
                if (!npc.isOptionVisible(sp, opt)) return;
                NpcWorldData wd = NpcWorldData.get(sl);
                String nextNode = null; boolean openTrade = false, openQuests = false;
                for (DialogueAction a : opt.actions) {
                    switch (a.type) {
                        case CONSUME_ITEM -> NpcWorldData.consumeItem(sp, a.target, a.count);
                        case GIVE_ITEM -> NpcWorldData.giveItem(sp, a.target, a.count);
                        case SET_FLAG -> wd.setFlag(sp.getUUID(), a.target, true);
                        case REMOVE_FLAG -> wd.setFlag(sp.getUUID(), a.target, false);
                        case START_QUEST -> { QuestData q = npc.getQuest(a.target); if (q != null) wd.startQuest(sp, q); }
                        case COMPLETE_QUEST -> wd.tryCompleteQuest(sp, a.target);
                        case OPEN_NODE -> nextNode = a.target;
                        case OPEN_TRADE -> openTrade = true;
                        case OPEN_QUESTS -> openQuests = true;
                        case CLOSE -> {}
                        case CHECK_2D6 -> {
                            String[] ps = a.target.split(":");
                            String skill = ps.length > 0 && !ps[0].isEmpty() ? ps[0].trim() : "УБЕЖДЕНИЕ";
                            int dc = 8, bonus = 0; String win = "", fail = "";
                            try { if (ps.length > 1) dc = Math.max(2, Math.min(14, Integer.parseInt(ps[1].trim()))); } catch (Exception ignored) {}
                            if (ps.length >= 5) {
                                try { bonus = Integer.parseInt(ps[2].trim()); } catch (Exception ignored) {}
                                win = ps[3].trim(); fail = ps[4].trim();
                            } else {
                                if (ps.length > 2) win = ps[2].trim();
                                if (ps.length > 3) fail = ps[3].trim();
                            }
                            try {
                                Class<?> cls = Class.forName("com.noirkit.NoirNetwork");
                                Method met = cls.getMethod("openNpcDiceCheck",
                                        ServerPlayer.class, int.class, String.class, int.class, int.class, String.class, String.class);
                                met.invoke(null, sp, npc.getId(), skill, dc, bonus, win, fail);
                                return;
                            } catch (Exception ex) {
                                sp.sendSystemMessage(Component.literal("§cДля проверки 2d6 установи мод noirkit!"));
                            }
                        }
                    }
                }
                if (openTrade) npc.openTrade(sp, false);
                else if (openQuests) sendOpenQuests(sp, npc);
                else if (nextNode != null && !nextNode.isEmpty()) sendOpenDialogue(sp, npc, nextNode);
            });
            c.get().setPacketHandled(true);
        }
    }
    public record C2SQuestAction(int id, String qid, boolean turnIn) {
        static void enc(C2SQuestAction m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeUtf(m.qid); b.writeBoolean(m.turnIn); }
        static C2SQuestAction dec(FriendlyByteBuf b) { return new C2SQuestAction(b.readInt(), b.readUtf(), b.readBoolean()); }
        static void handle(C2SQuestAction m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer sp = c.get().getSender();
                if (sp == null || !(sp.level() instanceof ServerLevel sl)) return;
                if (!(sl.getEntity(m.id) instanceof CustomNpcEntity npc)) return;
                NpcWorldData wd = NpcWorldData.get(sl);
                if (m.turnIn) wd.tryCompleteQuest(sp, m.qid);
                else { QuestData q = npc.getQuest(m.qid); if (q != null) wd.startQuest(sp, q); }
                sendOpenQuests(sp, npc);
            });
            c.get().setPacketHandled(true);
        }
    }
    public record C2SSaveConfig(int id, CompoundTag cfg) {
        static void enc(C2SSaveConfig m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeNbt(m.cfg); }
        static C2SSaveConfig dec(FriendlyByteBuf b) { return new C2SSaveConfig(b.readInt(), b.readNbt()); }
        static void handle(C2SSaveConfig m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer sp = c.get().getSender();
                if (sp == null || !sp.hasPermissions(2)) return;
                if (sp.level().getEntity(m.id) instanceof CustomNpcEntity npc) {
                    npc.loadConfig(m.cfg, false); sp.sendSystemMessage(Component.literal("§a[NPC] Настройки сохранены."));
                }
            });
            c.get().setPacketHandled(true);
        }
    }
    public record C2SOpenTrade(int id, boolean edit) {
        static void enc(C2SOpenTrade m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeBoolean(m.edit); }
        static C2SOpenTrade dec(FriendlyByteBuf b) { return new C2SOpenTrade(b.readInt(), b.readBoolean()); }
        static void handle(C2SOpenTrade m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer sp = c.get().getSender();
                if (sp != null && sp.level().getEntity(m.id) instanceof CustomNpcEntity npc) npc.openTrade(sp, m.edit);
            });
            c.get().setPacketHandled(true);
        }
    }
    public record C2SExecuteTrade(int id, int realIdx) {
        static void enc(C2SExecuteTrade m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeInt(m.realIdx); }
        static C2SExecuteTrade dec(FriendlyByteBuf b) { return new C2SExecuteTrade(b.readInt(), b.readInt()); }
        static void handle(C2SExecuteTrade m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer sp = c.get().getSender();
                if (sp == null || !(sp.level() instanceof ServerLevel sl)) return;
                if (!(sl.getEntity(m.id) instanceof CustomNpcEntity npc)) return;
                if (m.realIdx < 0 || m.realIdx >= npc.tradeOffers.size()) return;
                TradeOffer o = npc.tradeOffers.get(m.realIdx); NpcWorldData wd = NpcWorldData.get(sl);
                String useKey = npc.getNpcId() + ":" + m.realIdx;
                int used = wd.playerData(sp.getUUID()).tradeUses.getOrDefault(useKey, 0);
                if (!wd.hasFlag(sp.getUUID(), o.requiredFlag) || !wd.isCompleted(sp.getUUID(), o.requiredQuestId)) return;
                if (o.maxUses > 0 && used >= o.maxUses) return;
                if (o.result.isEmpty() || !hasItems(sp.getInventory(), o.costA) || !hasItems(sp.getInventory(), o.costB)) return;
                takeItems(sp.getInventory(), o.costA); takeItems(sp.getInventory(), o.costB);
                ItemStack res = o.result.copy(); if (!sp.getInventory().add(res)) sp.drop(res, false);
                if (o.maxUses > 0) { wd.playerData(sp.getUUID()).tradeUses.put(useKey, used + 1); wd.setDirty(); }
                npc.openTrade(sp, false);
            });
            c.get().setPacketHandled(true);
        }
    }
    public record C2SSaveTradeMeta(int id, CompoundTag meta) {
        static void enc(C2SSaveTradeMeta m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeNbt(m.meta); }
        static C2SSaveTradeMeta dec(FriendlyByteBuf b) { return new C2SSaveTradeMeta(b.readInt(), b.readNbt()); }
        static void handle(C2SSaveTradeMeta m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer sp = c.get().getSender();
                if (sp == null || !sp.hasPermissions(2)) return;
                if (!(sp.containerMenu instanceof NpcTradeMenu menu) || !menu.editorMode || menu.entityId != m.id) return;
                if (!(sp.level().getEntity(m.id) instanceof CustomNpcEntity npc)) return;
                npc.tradeOffers.clear(); ListTag ml = m.meta.getList("Meta", Tag.TAG_COMPOUND);
                for (int i = 0; i < CustomNpcEntity.MAX_TRADES; i++) {
                    TradeOffer o = new TradeOffer();
                    o.costA = menu.ghostInv.getItem(i * 3).copy(); o.costB = menu.ghostInv.getItem(i * 3 + 1).copy(); o.result = menu.ghostInv.getItem(i * 3 + 2).copy();
                    if (i < ml.size()) { CompoundTag mt = ml.getCompound(i); o.maxUses = Math.max(0, mt.getInt("MaxUses")); o.requiredFlag = mt.getString("ReqFlag").trim(); o.requiredQuestId = mt.getString("ReqQuest").trim(); }
                    npc.tradeOffers.add(o);
                }
                sp.sendSystemMessage(Component.literal("§a[NPC] Торговля сохранена."));
            });
            c.get().setPacketHandled(true);
        }
    }
    public record C2STemplate(int id, byte op, String name) {
        static void enc(C2STemplate m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeByte(m.op); b.writeUtf(m.name); }
        static C2STemplate dec(FriendlyByteBuf b) { return new C2STemplate(b.readInt(), b.readByte(), b.readUtf()); }
        static void handle(C2STemplate m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer sp = c.get().getSender();
                if (sp == null || !sp.hasPermissions(2) || !(sp.level() instanceof ServerLevel sl)) return;
                if (!(sl.getEntity(m.id) instanceof CustomNpcEntity npc)) return;
                NpcWorldData wd = NpcWorldData.get(sl); String n = m.name.trim(); if (n.isEmpty()) return;
                if (m.op == 0) { wd.saveTemplate(n, npc.saveConfig(false)); sp.sendSystemMessage(Component.literal("§a[NPC] Шаблон сохранён: " + n)); }
                else if (m.op == 1) { CompoundTag t = wd.getTemplate(n); if (t != null) npc.loadConfig(t, false); }
                else if (m.op == 2) wd.deleteTemplate(n);
                sendOpenEditor(sp, npc);
            });
            c.get().setPacketHandled(true);
        }
    }
    public record C2SWaypoint(int id, boolean clear) {
        static void enc(C2SWaypoint m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeBoolean(m.clear); }
        static C2SWaypoint dec(FriendlyByteBuf b) { return new C2SWaypoint(b.readInt(), b.readBoolean()); }
        static void handle(C2SWaypoint m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer sp = c.get().getSender();
                if (sp == null || !sp.hasPermissions(2)) return;
                if (sp.level().getEntity(m.id) instanceof CustomNpcEntity npc) {
                    if (m.clear) npc.waypoints.clear(); else npc.waypoints.add(sp.blockPosition());
                    sendOpenEditor(sp, npc);
                }
            });
            c.get().setPacketHandled(true);
        }
    }
}
