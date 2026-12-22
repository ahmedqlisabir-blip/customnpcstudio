package com.customnpcstudio.world;

import com.customnpcstudio.npc.NpcData.ObjectiveType;
import com.customnpcstudio.npc.NpcData.QuestData;
import com.customnpcstudio.npc.NpcData.QuestObjective;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

public class NpcWorldData extends SavedData {
    private static final String DATA_NAME = "customnpcstudio_world_data";

    public static class NpcEntry {
        public String id, name, dimension;
        public BlockPos pos;
        public NpcEntry(String id, String name, String dimension, BlockPos pos) {
            this.id = id; this.name = name; this.dimension = dimension; this.pos = pos;
        }
        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Id", id); t.putString("Name", name);
            t.putString("Dim", dimension); t.putLong("Pos", pos.asLong());
            return t;
        }
        public static NpcEntry load(CompoundTag t) {
            return new NpcEntry(t.getString("Id"), t.getString("Name"),
                    t.getString("Dim"), BlockPos.of(t.getLong("Pos")));
        }
    }

    public static class QuestProgress {
        public QuestData quest;
        public List<Integer> counts = new ArrayList<>();
        public QuestProgress(QuestData quest) {
            this.quest = quest;
            for (int i = 0; i < quest.objectives.size(); i++) counts.add(0);
        }
        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.put("Quest", quest.save());
            int[] arr = counts.stream().mapToInt(Integer::intValue).toArray();
            t.putIntArray("Counts", arr);
            return t;
        }
        public static QuestProgress load(CompoundTag t) {
            QuestProgress p = new QuestProgress(QuestData.load(t.getCompound("Quest")));
            int[] arr = t.getIntArray("Counts");
            for (int i = 0; i < p.counts.size() && i < arr.length; i++) p.counts.set(i, arr[i]);
            return p;
        }
    }

    public static class PlayerData {
        public Set<String> flags = new HashSet<>();
        public Set<String> completedQuests = new HashSet<>();
        public Map<String, QuestProgress> activeQuests = new HashMap<>();
        public Map<String, Integer> tradeUses = new HashMap<>();

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            ListTag fl = new ListTag(); flags.forEach(s -> fl.add(StringTag.valueOf(s))); t.put("Flags", fl);
            ListTag cq = new ListTag(); completedQuests.forEach(s -> cq.add(StringTag.valueOf(s))); t.put("Done", cq);
            CompoundTag aq = new CompoundTag(); activeQuests.forEach((k, v) -> aq.put(k, v.save())); t.put("Active", aq);
            CompoundTag tu = new CompoundTag(); tradeUses.forEach(tu::putInt); t.put("Trades", tu);
            return t;
        }

        public static PlayerData load(CompoundTag t) {
            PlayerData d = new PlayerData();
            ListTag fl = t.getList("Flags", Tag.TAG_STRING);
            for (int i = 0; i < fl.size(); i++) d.flags.add(fl.getString(i));
            ListTag cq = t.getList("Done", Tag.TAG_STRING);
            for (int i = 0; i < cq.size(); i++) d.completedQuests.add(cq.getString(i));
            CompoundTag aq = t.getCompound("Active");
            for (String k : aq.getAllKeys()) d.activeQuests.put(k, QuestProgress.load(aq.getCompound(k)));
            CompoundTag tu = t.getCompound("Trades");
            for (String k : tu.getAllKeys()) d.tradeUses.put(k, tu.getInt(k));
            return d;
        }
    }

    private final Map<String, NpcEntry> npcRegistry = new LinkedHashMap<>();
    private final Map<String, CompoundTag> templates = new LinkedHashMap<>();
    private final Map<UUID, PlayerData> players = new HashMap<>();

    public static NpcWorldData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(NpcWorldData::load, NpcWorldData::new, DATA_NAME);
    }

    public PlayerData playerData(UUID id) {
        return players.computeIfAbsent(id, k -> new PlayerData());
    }

    public void registerNpc(String id, String name, String dim, BlockPos pos) {
        npcRegistry.put(id, new NpcEntry(id, name, dim, pos));
        setDirty();
    }

    public Collection<NpcEntry> getAllNpcs() { return npcRegistry.values(); }
    public List<String> getTemplateNames() { return new ArrayList<>(templates.keySet()); }
    public CompoundTag getTemplate(String name) { return templates.get(name); }
    public void saveTemplate(String name, CompoundTag cfg) { templates.put(name, cfg.copy()); setDirty(); }
    public void deleteTemplate(String name) { templates.remove(name); setDirty(); }

    public boolean hasFlag(UUID pid, String flag) { return flag.isEmpty() || playerData(pid).flags.contains(flag); }
    public void setFlag(UUID pid, String flag, boolean add) {
        if (flag.isEmpty()) return;
        if (add) playerData(pid).flags.add(flag); else playerData(pid).flags.remove(flag);
        setDirty();
    }
    public boolean isCompleted(UUID pid, String qid) { return qid.isEmpty() || playerData(pid).completedQuests.contains(qid); }
    public boolean isActive(UUID pid, String qid) { return playerData(pid).activeQuests.containsKey(qid); }

    public boolean startQuest(ServerPlayer player, QuestData quest) {
        PlayerData pd = playerData(player.getUUID());
        if (pd.activeQuests.containsKey(quest.id) || pd.completedQuests.contains(quest.id)) return false;
        pd.activeQuests.put(quest.id, new QuestProgress(quest));
        setDirty();
        player.sendSystemMessage(Component.literal("§6[Задание принято] §e" + quest.title));
        return true;
    }

    public boolean areObjectivesMet(ServerPlayer player, QuestProgress qp) {
        for (int i = 0; i < qp.quest.objectives.size(); i++) {
            QuestObjective o = qp.quest.objectives.get(i);
            if (o.type == ObjectiveType.FETCH_ITEMS) {
                if (countItem(player, o.targetId) < o.count) return false;
            } else if (qp.counts.get(i) < o.count) {
                return false;
            }
        }
        return true;
    }

    public boolean tryCompleteQuest(ServerPlayer player, String questId) {
        PlayerData pd = playerData(player.getUUID());
        QuestProgress qp = pd.activeQuests.get(questId);
        if (qp == null || !areObjectivesMet(player, qp)) return false;
        for (QuestObjective o : qp.quest.objectives) {
            if (o.type == ObjectiveType.FETCH_ITEMS) consumeItem(player, o.targetId, o.count);
        }
        for (ItemStack r : qp.quest.rewardItems) {
            ItemStack copy = r.copy();
            if (!player.getInventory().add(copy)) player.drop(copy, false);
        }
        if (qp.quest.rewardXp > 0) player.giveExperiencePoints(qp.quest.rewardXp);
        if (!qp.quest.onCompleteFlag.isEmpty()) pd.flags.add(qp.quest.onCompleteFlag);
        pd.activeQuests.remove(questId);
        pd.completedQuests.add(questId);
        setDirty();
        player.sendSystemMessage(Component.literal("§a[Задание выполнено] §f" + qp.quest.title));
        return true;
    }

    public void onEntityKilled(ServerPlayer player, String entityId) {
        PlayerData pd = playerData(player.getUUID());
        boolean changed = false;
        for (QuestProgress qp : pd.activeQuests.values()) {
            for (int i = 0; i < qp.quest.objectives.size(); i++) {
                QuestObjective o = qp.quest.objectives.get(i);
                if (o.type == ObjectiveType.KILL_ENTITY && o.targetId.equals(entityId) && qp.counts.get(i) < o.count) {
                    int next = qp.counts.get(i) + 1;
                    qp.counts.set(i, next);
                    changed = true;
                    player.sendSystemMessage(Component.literal("§7" + qp.quest.title + ": §f" + next + "/" + o.count));
                }
            }
        }
        if (changed) setDirty();
    }

    public void onTalkToNpc(ServerPlayer player, String npcId) {
        PlayerData pd = playerData(player.getUUID());
        boolean changed = false;
        for (QuestProgress qp : pd.activeQuests.values()) {
            for (int i = 0; i < qp.quest.objectives.size(); i++) {
                QuestObjective o = qp.quest.objectives.get(i);
                if (o.type == ObjectiveType.TALK_TO_NPC && o.targetId.equals(npcId) && qp.counts.get(i) < o.count) {
                    qp.counts.set(i, o.count);
                    changed = true;
                    player.sendSystemMessage(Component.literal("§b[Цель обновлена] §f" + qp.quest.title));
                }
            }
        }
        if (changed) setDirty();
    }

    public void onCheckLocations(ServerPlayer player) {
        PlayerData pd = playerData(player.getUUID());
        String dim = player.level().dimension().location().toString();
        boolean changed = false;
        for (QuestProgress qp : pd.activeQuests.values()) {
            for (int i = 0; i < qp.quest.objectives.size(); i++) {
                QuestObjective o = qp.quest.objectives.get(i);
                if (o.type == ObjectiveType.REACH_LOCATION && qp.counts.get(i) < o.count) {
                    if (o.targetId.isEmpty() || o.targetId.equals(dim)) {
                        double dx = player.getX() - o.x, dy = player.getY() - o.y, dz = player.getZ() - o.z;
                        if (dx * dx + dy * dy + dz * dz <= (double) o.radius * o.radius) {
                            qp.counts.set(i, o.count);
                            changed = true;
                            player.sendSystemMessage(Component.literal("§b[Место найдено] §f" + qp.quest.title));
                        }
                    }
                }
            }
        }
        if (changed) setDirty();
    }

    public static int countItem(Player player, String itemId) {
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null) return 0;
        Item item = ForgeRegistries.ITEMS.getValue(rl);
        if (item == null || item == Items.AIR) return 0;
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.isEmpty() && s.is(item)) total += s.getCount();
        }
        return total;
    }

    public static boolean consumeItem(Player player, String itemId, int amount) {
        if (countItem(player, itemId) < amount) return false;
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        Item item = ForgeRegistries.ITEMS.getValue(rl);
        int left = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.isEmpty() && s.is(item)) {
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
        player.getInventory().setChanged();
        return true;
    }

    public static void giveItem(ServerPlayer player, String itemId, int amount) {
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null) return;
        Item item = ForgeRegistries.ITEMS.getValue(rl);
        if (item == null || item == Items.AIR) return;
        ItemStack stack = new ItemStack(item, Math.max(1, amount));
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag npcs = new ListTag();
        npcRegistry.values().forEach(e -> npcs.add(e.save()));
        tag.put("Npcs", npcs);
        CompoundTag tpl = new CompoundTag();
        templates.forEach(tpl::put);
        tag.put("Templates", tpl);
        CompoundTag pls = new CompoundTag();
        players.forEach((k, v) -> pls.put(k.toString(), v.save()));
        tag.put("Players", pls);
        return tag;
    }

    public static NpcWorldData load(CompoundTag tag) {
        NpcWorldData d = new NpcWorldData();
        ListTag npcs = tag.getList("Npcs", Tag.TAG_COMPOUND);
        for (int i = 0; i < npcs.size(); i++) {
            NpcEntry e = NpcEntry.load(npcs.getCompound(i));
            d.npcRegistry.put(e.id, e);
        }
        CompoundTag tpl = tag.getCompound("Templates");
        for (String k : tpl.getAllKeys()) d.templates.put(k, tpl.getCompound(k));
        CompoundTag pls = tag.getCompound("Players");
        for (String k : pls.getAllKeys()) {
            try { d.players.put(UUID.fromString(k), PlayerData.load(pls.getCompound(k))); } catch (Exception ignored) {}
        }
        return d;
    }
}
