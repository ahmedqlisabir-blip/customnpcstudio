package com.customnpcstudio.npc;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class NpcData {
    private NpcData() {}

    public static <E extends Enum<E>> E safeEnum(Class<E> cls, String name, E fallback) {
        if (name == null || name.isEmpty()) return fallback;
        try { return Enum.valueOf(cls, name); } catch (IllegalArgumentException e) { return fallback; }
    }

    public enum LookMode {
        IGNORE("Игнор"), HEAD_ONLY("Голова"), FULL_BODY_TRACK("Корпус");
        public final String label;
        LookMode(String label) { this.label = label; }
        public LookMode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum BehaviorMode {
        STAND("Стоять"), WANDER_RADIUS("Радиус"), WAYPOINTS("Маршрут");
        public final String label;
        BehaviorMode(String label) { this.label = label; }
        public BehaviorMode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum AnimMode {
        IDLE("Стоит"), WALK("Ходьба"), RUN("Бег"), WAVE("Машет"),
        SIT("Сидит"), THINK("Думает"), GUARD("Стража");
        public final String label;
        AnimMode(String label) { this.label = label; }
        public AnimMode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum ModelType {
        WIDE("Обычная (Steve)"), SLIM("Тонкая (Alex)");
        public final String label;
        ModelType(String label) { this.label = label; }
        public ModelType next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum OptionIcon {
        DIAMOND("◇"), UNLOCK("Замок"), TRADE("Торг"), QUEST("Квест"), GIFT("Дар");
        public final String label;
        OptionIcon(String label) { this.label = label; }
        public OptionIcon next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum ActionType {
        OPEN_NODE("Диалог"), CLOSE("Закрыть"), OPEN_TRADE("Торг"),
        OPEN_QUESTS("Квесты"), START_QUEST("Дать квест"), COMPLETE_QUEST("Сдать квест"),
        SET_FLAG("Дать флаг"), REMOVE_FLAG("Убрать флаг"),
        CONSUME_ITEM("Забрать предм."), GIVE_ITEM("Выдать предм."),
        CHECK_2D6("Кубик 2d6");
        public final String label;
        ActionType(String label) { this.label = label; }
        public ActionType next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum ObjectiveType {
        FETCH_ITEMS("Принести предмет"), KILL_ENTITY("Убить моба"),
        TALK_TO_NPC("Поговорить с NPC"), REACH_LOCATION("Прийти в точку");
        public final String label;
        ObjectiveType(String label) { this.label = label; }
        public ObjectiveType next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public static class DialogueAction {
        public ActionType type = ActionType.CLOSE;
        public String target = "";
        public int count = 1;

        public DialogueAction() {}
        public DialogueAction(ActionType type, String target, int count) {
            this.type = type; this.target = target; this.count = count;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Type", type.name());
            t.putString("Target", target);
            t.putInt("Count", count);
            return t;
        }

        public static DialogueAction load(CompoundTag t) {
            return new DialogueAction(
                    safeEnum(ActionType.class, t.getString("Type"), ActionType.CLOSE),
                    t.getString("Target"),
                    Math.max(1, t.getInt("Count"))
            );
        }
    }

    public static class DialogueOption {
        public String label = "Ответ";
        public String tag = "";
        public OptionIcon icon = OptionIcon.DIAMOND;
        public String reqFlag = "";
        public String reqQuestDone = "";
        public String reqQuestActive = "";
        public String reqItemId = "";
        public int reqItemCount = 1;
        public List<DialogueAction> actions = new ArrayList<>();

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Label", label);
            t.putString("Tag", tag);
            t.putString("Icon", icon.name());
            t.putString("ReqFlag", reqFlag);
            t.putString("ReqQDone", reqQuestDone);
            t.putString("ReqQAct", reqQuestActive);
            t.putString("ReqItem", reqItemId);
            t.putInt("ReqCnt", reqItemCount);
            ListTag list = new ListTag();
            for (DialogueAction a : actions) list.add(a.save());
            t.put("Actions", list);
            return t;
        }

        public static DialogueOption load(CompoundTag t) {
            DialogueOption o = new DialogueOption();
            o.label = t.getString("Label");
            o.tag = t.getString("Tag");
            o.icon = safeEnum(OptionIcon.class, t.getString("Icon"), OptionIcon.DIAMOND);
            o.reqFlag = t.getString("ReqFlag");
            o.reqQuestDone = t.getString("ReqQDone");
            o.reqQuestActive = t.getString("ReqQAct");
            o.reqItemId = t.getString("ReqItem");
            o.reqItemCount = Math.max(1, t.getInt("ReqCnt"));
            ListTag list = t.getList("Actions", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) o.actions.add(DialogueAction.load(list.getCompound(i)));
            return o;
        }
    }

    public static class DialogueNode {
        public String id = "start";
        public String text = "Что вас сюда привело?";
        public String sound = "";
        public List<DialogueOption> options = new ArrayList<>();

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Id", id);
            t.putString("Text", text);
            t.putString("Sound", sound == null ? "" : sound);
            ListTag list = new ListTag();
            for (DialogueOption o : options) list.add(o.save());
            t.put("Options", list);
            return t;
        }

        public static DialogueNode load(CompoundTag t) {
            DialogueNode n = new DialogueNode();
            n.id = t.getString("Id");
            n.text = t.getString("Text");
            n.sound = t.getString("Sound");
            ListTag list = t.getList("Options", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) n.options.add(DialogueOption.load(list.getCompound(i)));
            return n;
        }
    }

    public static class TradeOffer {
        public ItemStack costA = ItemStack.EMPTY;
        public ItemStack costB = ItemStack.EMPTY;
        public ItemStack result = ItemStack.EMPTY;
        public int maxUses = 0;
        public String requiredFlag = "";
        public String requiredQuestId = "";

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.put("CostA", costA.save(new CompoundTag()));
            t.put("CostB", costB.save(new CompoundTag()));
            t.put("Result", result.save(new CompoundTag()));
            t.putInt("MaxUses", maxUses);
            t.putString("ReqFlag", requiredFlag);
            t.putString("ReqQuest", requiredQuestId);
            return t;
        }

        public static TradeOffer load(CompoundTag t) {
            TradeOffer o = new TradeOffer();
            o.costA = ItemStack.of(t.getCompound("CostA"));
            o.costB = ItemStack.of(t.getCompound("CostB"));
            o.result = ItemStack.of(t.getCompound("Result"));
            o.maxUses = t.getInt("MaxUses");
            o.requiredFlag = t.getString("ReqFlag");
            o.requiredQuestId = t.getString("ReqQuest");
            return o;
        }
    }

    public static class QuestObjective {
        public ObjectiveType type = ObjectiveType.FETCH_ITEMS;
        public String targetId = "minecraft:iron_ingot";
        public int count = 1;
        public int x, y, z, radius = 4;

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Type", type.name());
            t.putString("Target", targetId);
            t.putInt("Count", count);
            t.putInt("X", x); t.putInt("Y", y); t.putInt("Z", z); t.putInt("R", radius);
            return t;
        }

        public static QuestObjective load(CompoundTag t) {
            QuestObjective o = new QuestObjective();
            o.type = safeEnum(ObjectiveType.class, t.getString("Type"), ObjectiveType.FETCH_ITEMS);
            o.targetId = t.getString("Target");
            o.count = Math.max(1, t.getInt("Count"));
            o.x = t.getInt("X"); o.y = t.getInt("Y"); o.z = t.getInt("Z");
            o.radius = Math.max(1, t.getInt("R"));
            return o;
        }
    }

    public static class QuestData {
        public String id = "quest_1";
        public String title = "Новое задание";
        public String description = "Описание задания";
        public List<QuestObjective> objectives = new ArrayList<>();
        public List<ItemStack> rewardItems = new ArrayList<>();
        public int rewardXp = 0;
        public String onCompleteFlag = "";
        public String dialogueBefore = "";
        public String dialogueActive = "";
        public String dialogueCompleted = "";

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Id", id);
            t.putString("Title", title);
            t.putString("Desc", description);
            ListTag objs = new ListTag();
            for (QuestObjective o : objectives) objs.add(o.save());
            t.put("Objs", objs);
            ListTag rews = new ListTag();
            for (ItemStack s : rewardItems) rews.add(s.save(new CompoundTag()));
            t.put("Rewards", rews);
            t.putInt("Xp", rewardXp);
            t.putString("Flag", onCompleteFlag);
            t.putString("DBef", dialogueBefore);
            t.putString("DAct", dialogueActive);
            t.putString("DDone", dialogueCompleted);
            return t;
        }

        public static QuestData load(CompoundTag t) {
            QuestData q = new QuestData();
            q.id = t.getString("Id");
            q.title = t.getString("Title");
            q.description = t.getString("Desc");
            ListTag objs = t.getList("Objs", Tag.TAG_COMPOUND);
            for (int i = 0; i < objs.size(); i++) q.objectives.add(QuestObjective.load(objs.getCompound(i)));
            ListTag rews = t.getList("Rewards", Tag.TAG_COMPOUND);
            for (int i = 0; i < rews.size(); i++) {
                ItemStack s = ItemStack.of(rews.getCompound(i));
                if (!s.isEmpty()) q.rewardItems.add(s);
            }
            q.rewardXp = t.getInt("Xp");
            q.onCompleteFlag = t.getString("Flag");
            q.dialogueBefore = t.getString("DBef");
            q.dialogueActive = t.getString("DAct");
            q.dialogueCompleted = t.getString("DDone");
            return q;
        }
    }
}
