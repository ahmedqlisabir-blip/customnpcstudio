package com.customnpcstudio.client;

import com.customnpcstudio.entity.CustomNpcEntity;
import com.customnpcstudio.network.ModNetwork;
import com.customnpcstudio.npc.NpcData.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class NpcEditorScreen extends Screen {
    private static final String[] TABS = {"Основное", "Поведение", "Диалоги", "Задания", "Шаблоны"};
    private final int entityId;
    private final CompoundTag cfg;
    private final List<String> templates = new ArrayList<>();
    private final List<String[]> worldNpcs = new ArrayList<>();
    private final List<DialogueNode> nodes = new ArrayList<>();
    private final List<QuestData> quests = new ArrayList<>();
    private final List<BlockPos> waypoints = new ArrayList<>();

    private int tab = 0, nIdx = 0, oIdx = 0, aIdx = 0, qIdx = 0, objIdx = 0, tplIdx = 0;
    private int px, py, pw, ph;

    private EditBox bName, bSkin, bScale, bRadius, bPause;
    private EditBox bNodeId, bNodeSound, bNodeText, bOptLbl, bOptTag, bOptFlag, bOptQD, bOptItem, bOptCnt, bActTgt, bActCnt;
    private EditBox bQId, bQTitle, bQDesc, bQXp, bQFlag, bQD1, bQD2, bQD3, bObjTgt, bObjCnt, bOx, bOy, bOz, bOr;
    private EditBox bTplName;

    public NpcEditorScreen(int entityId, CompoundTag cfg, CompoundTag meta) {
        super(Component.literal("Редактор NPC"));
        this.entityId = entityId;
        this.cfg = cfg.copy();

        for (long l : cfg.getLongArray("Waypoints")) waypoints.add(BlockPos.of(l));
        ListTag dl = cfg.getList("Dialogues", Tag.TAG_COMPOUND);
        for (int i = 0; i < dl.size(); i++) nodes.add(DialogueNode.load(dl.getCompound(i)));
        ListTag ql = cfg.getList("Quests", Tag.TAG_COMPOUND);
        for (int i = 0; i < ql.size(); i++) quests.add(QuestData.load(ql.getCompound(i)));

        ListTag tl = meta.getList("Templates", Tag.TAG_STRING);
        for (int i = 0; i < tl.size(); i++) templates.add(tl.getString(i));
        ListTag nl = meta.getList("NpcList", Tag.TAG_COMPOUND);
        for (int i = 0; i < nl.size(); i++) {
            CompoundTag nt = nl.getCompound(i);
            worldNpcs.add(new String[]{nt.getString("Id"), nt.getString("Name")});
        }
    }

    @Override public boolean isPauseScreen() { return false; }
    private boolean hasMod(byte f) { return (cfg.getByte("Modules") & f) != 0; }
    private void toggleMod(byte f) { byte m = cfg.getByte("Modules"); cfg.putByte("Modules", (byte) (m ^ f)); }
    private int parseInt(String s, int def) { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; } }
    private float parseFloat(String s, float def) { try { return Float.parseFloat(s.trim().replace(',', '.')); } catch (Exception e) { return def; } }

    private void flush() {
        if (tab == 0 && bName != null) {
            cfg.putString("Name", bName.getValue());
            cfg.putString("Skin", bSkin.getValue());
            cfg.putFloat("Scale", Math.max(0.25F, Math.min(4.0F, parseFloat(bScale.getValue(), 1.0F))));
        } else if (tab == 1 && bRadius != null) {
            cfg.putInt("Radius", Math.max(1, Math.min(64, parseInt(bRadius.getValue(), 8))));
            cfg.putInt("Pause", Math.max(0, Math.min(1200, parseInt(bPause.getValue(), 40))));
        } else if (tab == 2 && !nodes.isEmpty() && bNodeId != null) {
            DialogueNode n = nodes.get(nIdx);
            n.id = bNodeId.getValue().trim();
            n.sound = bNodeSound.getValue().trim();
            n.text = bNodeText.getValue();
            if (!n.options.isEmpty() && bOptLbl != null) {
                DialogueOption o = n.options.get(oIdx);
                o.label = bOptLbl.getValue(); o.tag = bOptTag.getValue();
                o.reqFlag = bOptFlag.getValue().trim(); o.reqQuestDone = bOptQD.getValue().trim();
                o.reqItemId = bOptItem.getValue().trim(); o.reqItemCount = Math.max(1, parseInt(bOptCnt.getValue(), 1));
                if (!o.actions.isEmpty() && bActTgt != null) {
                    DialogueAction a = o.actions.get(aIdx);
                    a.target = bActTgt.getValue().trim(); a.count = Math.max(1, parseInt(bActCnt.getValue(), 1));
                }
            }
        } else if (tab == 3 && !quests.isEmpty() && bQId != null) {
            QuestData q = quests.get(qIdx);
            q.id = bQId.getValue().trim(); q.title = bQTitle.getValue(); q.description = bQDesc.getValue();
            q.rewardXp = Math.max(0, parseInt(bQXp.getValue(), 0)); q.onCompleteFlag = bQFlag.getValue().trim();
            q.dialogueBefore = bQD1.getValue().trim(); q.dialogueActive = bQD2.getValue().trim(); q.dialogueCompleted = bQD3.getValue().trim();
            if (!q.objectives.isEmpty() && bObjTgt != null) {
                QuestObjective o = q.objectives.get(objIdx);
                o.targetId = bObjTgt.getValue().trim(); o.count = Math.max(1, parseInt(bObjCnt.getValue(), 1));
                o.x = parseInt(bOx.getValue(), 0); o.y = parseInt(bOy.getValue(), 64);
                o.z = parseInt(bOz.getValue(), 0); o.radius = Math.max(1, parseInt(bOr.getValue(), 4));
            }
        }
    }

    private CompoundTag buildPayload() {
        flush();
        CompoundTag out = cfg.copy();
        ListTag dl = new ListTag(); nodes.forEach(n -> dl.add(n.save())); out.put("Dialogues", dl);
        ListTag ql = new ListTag(); quests.forEach(q -> ql.add(q.save())); out.put("Quests", ql);
        out.putLongArray("Waypoints", waypoints.stream().mapToLong(BlockPos::asLong).toArray());
        return out;
    }

    private EditBox box(int x, int y, int w, int h, String val, int maxLen) {
        EditBox e = new EditBox(font, x, y, w, h, Component.empty());
        e.setMaxLength(maxLen); e.setValue(val == null ? "" : val);
        addRenderableWidget(e); return e;
    }

    private void btn(int x, int y, int w, int h, String lbl, Button.OnPress act) {
        addRenderableWidget(Button.builder(Component.literal(lbl), act).bounds(x, y, w, h).build());
    }

    @Override
    protected void init() {
        clearWidgets();
        bName = null; bRadius = null; bNodeId = null; bNodeSound = null; bOptLbl = null; bActTgt = null; bQId = null; bObjTgt = null;
        pw = Math.min(392, width - 16); ph = Math.min(238, height - 16);
        px = (width - pw) / 2; py = (height - ph) / 2;

        int tw = (pw - 20) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            final int ti = i;
            btn(px + 10 + i * tw, py + 10, tw - 2, 16, (tab == i ? "§6" : "") + TABS[i], b -> { flush(); tab = ti; init(); });
        }

        int x = px + 12, y = py + 34;
        if (tab == 0) initGeneral(x, y);
        else if (tab == 1) initBehavior(x, y);
        else if (tab == 2) initDialogues(x, y);
        else if (tab == 3) initQuests(x, y);
        else initTemplates(x, y);

        btn(px + 10, py + ph - 24, 90, 17, "Сохранить", b -> ModNetwork.CH.sendToServer(new ModNetwork.C2SSaveConfig(entityId, buildPayload())));
        btn(px + 106, py + ph - 24, 95, 17, "Тест игрока", b -> {
            ModNetwork.CH.sendToServer(new ModNetwork.C2SSaveConfig(entityId, buildPayload()));
            onClose();
        });
        btn(px + pw - 74, py + ph - 24, 64, 17, "Закрыть", b -> onClose());
    }

    private void initGeneral(int x, int y) {
        bName = box(x + 56, y, 130, 15, cfg.getString("Name"), 64);
        bScale = box(x + 250, y, 52, 15, String.valueOf(cfg.getFloat("Scale")), 8);
        bSkin = box(x + 56, y + 22, 246, 15, cfg.getString("Skin"), 256);

        boolean sn = cfg.getBoolean("ShowName"), inv = cfg.getBoolean("Invuln");
        btn(x, y + 44, 118, 17, "Имя: " + (sn ? "§aВКЛ" : "§cВЫКЛ"), b -> { flush(); cfg.putBoolean("ShowName", !sn); init(); });
        btn(x + 124, y + 44, 118, 17, "Бессм.: " + (inv ? "§aВКЛ" : "§cВЫКЛ"), b -> { flush(); cfg.putBoolean("Invuln", !inv); init(); });
        ModelType mt = ModelType.values()[cfg.getByte("Model") % ModelType.values().length];
        btn(x + 248, y + 44, 118, 17, mt.label, b -> { flush(); cfg.putByte("Model", (byte) mt.next().ordinal()); init(); });

        AnimMode am = AnimMode.values()[cfg.getByte("Anim") % AnimMode.values().length];
        LookMode lm = LookMode.values()[cfg.getByte("Look") % LookMode.values().length];
        btn(x, y + 66, 180, 17, "Анимация: " + am.label, b -> { flush(); cfg.putByte("Anim", (byte) am.next().ordinal()); init(); });
        btn(x + 186, y + 66, 180, 17, "Взгляд: " + lm.label, b -> { flush(); cfg.putByte("Look", (byte) lm.next().ordinal()); init(); });

        btn(x, y + 98, 118, 19, "Диалоги: " + (hasMod(CustomNpcEntity.FLAG_DIALOGUE) ? "§aВКЛ" : "§7ВЫКЛ"), b -> { flush(); toggleMod(CustomNpcEntity.FLAG_DIALOGUE); init(); });
        btn(x + 124, y + 98, 118, 19, "Торговля: " + (hasMod(CustomNpcEntity.FLAG_TRADING) ? "§aВКЛ" : "§7ВЫКЛ"), b -> { flush(); toggleMod(CustomNpcEntity.FLAG_TRADING); init(); });
        btn(x + 248, y + 98, 118, 19, "Задания: " + (hasMod(CustomNpcEntity.FLAG_QUESTS) ? "§aВКЛ" : "§7ВЫКЛ"), b -> { flush(); toggleMod(CustomNpcEntity.FLAG_QUESTS); init(); });

        btn(x, y + 126, 180, 19, "Открыть редактор торговли", b -> {
            ModNetwork.CH.sendToServer(new ModNetwork.C2SSaveConfig(entityId, buildPayload()));
            ModNetwork.CH.sendToServer(new ModNetwork.C2SOpenTrade(entityId, true));
        });
    }

    private void initBehavior(int x, int y) {
        BehaviorMode bm = BehaviorMode.values()[cfg.getByte("Behavior") % BehaviorMode.values().length];
        btn(x, y, 160, 18, "Режим: " + bm.label, b -> { flush(); cfg.putByte("Behavior", (byte) bm.next().ordinal()); init(); });
        boolean st = cfg.getBoolean("StopTalk");
        btn(x + 168, y, 190, 18, "Стоп при диалоге: " + (st ? "§aДА" : "§cНЕТ"), b -> { flush(); cfg.putBoolean("StopTalk", !st); init(); });

        bRadius = box(x + 56, y + 26, 48, 15, String.valueOf(cfg.getInt("Radius")), 4);
        bPause = box(x + 188, y + 26, 56, 15, String.valueOf(cfg.getInt("Pause")), 5);

        btn(x, y + 52, 160, 18, "+ Точка (моя позиция)", b -> {
            ModNetwork.CH.sendToServer(new ModNetwork.C2SSaveConfig(entityId, buildPayload()));
            ModNetwork.CH.sendToServer(new ModNetwork.C2SWaypoint(entityId, false));
        });
        btn(x + 168, y + 52, 120, 18, "Очистить точки", b -> {
            ModNetwork.CH.sendToServer(new ModNetwork.C2SSaveConfig(entityId, buildPayload()));
            ModNetwork.CH.sendToServer(new ModNetwork.C2SWaypoint(entityId, true));
        });
    }

    private void initDialogues(int x, int y) {
        if (!nodes.isEmpty()) nIdx = Math.min(nIdx, nodes.size() - 1);
        btn(x, y, 18, 16, "<", b -> { flush(); if (!nodes.isEmpty()) nIdx = (nIdx - 1 + nodes.size()) % nodes.size(); oIdx = 0; aIdx = 0; init(); });
        btn(x + 20, y, 18, 16, ">", b -> { flush(); if (!nodes.isEmpty()) nIdx = (nIdx + 1) % nodes.size(); oIdx = 0; aIdx = 0; init(); });
        btn(x + 42, y, 52, 16, "+ Нода", b -> {
            flush(); DialogueNode n = new DialogueNode(); n.id = nodes.isEmpty() ? "start" : "node_" + (nodes.size() + 1);
            nodes.add(n); nIdx = nodes.size() - 1; oIdx = 0; aIdx = 0; init();
        });
        btn(x + 96, y, 50, 16, "- Нода", b -> { if (!nodes.isEmpty()) { nodes.remove(nIdx); nIdx = 0; oIdx = 0; aIdx = 0; init(); } });
        if (nodes.isEmpty()) return;

        DialogueNode n = nodes.get(nIdx);
        bNodeId = box(x + 170, y, 76, 15, n.id, 48);
        bNodeSound = box(x + 284, y, 80, 15, n.sound, 64);
        bNodeText = box(x + 48, y + 20, 316, 15, n.text, 280);

        btn(x, y + 42, 18, 16, "<", b -> { flush(); if (!n.options.isEmpty()) oIdx = (oIdx - 1 + n.options.size()) % n.options.size(); aIdx = 0; init(); });
        btn(x + 20, y + 42, 18, 16, ">", b -> { flush(); if (!n.options.isEmpty()) oIdx = (oIdx + 1) % n.options.size(); aIdx = 0; init(); });
        btn(x + 42, y + 42, 56, 16, "+ Ответ", b -> { flush(); n.options.add(new DialogueOption()); oIdx = n.options.size() - 1; aIdx = 0; init(); });
        btn(x + 100, y + 42, 52, 16, "- Ответ", b -> { if (!n.options.isEmpty()) { n.options.remove(oIdx); oIdx = 0; aIdx = 0; init(); } });
        if (n.options.isEmpty()) return;

        oIdx = Math.min(oIdx, n.options.size() - 1);
        DialogueOption o = n.options.get(oIdx);
        btn(x + 162, y + 42, 92, 16, "Ик: " + o.icon.label, b -> { flush(); o.icon = o.icon.next(); init(); });
        bOptLbl = box(x + 42, y + 62, 174, 15, o.label, 120);
        bOptTag = box(x + 252, y + 62, 112, 15, o.tag, 64);
        bOptFlag = box(x + 32, y + 81, 68, 15, o.reqFlag, 48);
        bOptQD = box(x + 124, y + 81, 64, 15, o.reqQuestDone, 48);
        bOptItem = box(x + 208, y + 81, 120, 15, o.reqItemId, 80);
        bOptCnt = box(x + 332, y + 81, 32, 15, String.valueOf(o.reqItemCount), 4);

        btn(x, y + 105, 18, 16, "<", b -> { flush(); if (!o.actions.isEmpty()) aIdx = (aIdx - 1 + o.actions.size()) % o.actions.size(); init(); });
        btn(x + 20, y + 105, 18, 16, ">", b -> { flush(); if (!o.actions.isEmpty()) aIdx = (aIdx + 1) % o.actions.size(); init(); });
        btn(x + 42, y + 105, 58, 16, "+ Дейст.", b -> { flush(); o.actions.add(new DialogueAction()); aIdx = o.actions.size() - 1; init(); });
        btn(x + 102, y + 105, 54, 16, "- Дейст.", b -> { if (!o.actions.isEmpty()) { o.actions.remove(aIdx); aIdx = 0; init(); } });
        if (!o.actions.isEmpty()) {
            aIdx = Math.min(aIdx, o.actions.size() - 1);
            DialogueAction a = o.actions.get(aIdx);
            btn(x + 162, y + 105, 108, 16, a.type.label, b -> { flush(); a.type = a.type.next(); init(); });
            bActTgt = box(x + 42, y + 125, 270, 15, a.target, 80);
            bActCnt = box(x + 318, y + 125, 46, 15, String.valueOf(a.count), 5);
        }
    }

    private void initQuests(int x, int y) {
        if (!quests.isEmpty()) qIdx = Math.min(qIdx, quests.size() - 1);
        btn(x, y, 18, 16, "<", b -> { flush(); if (!quests.isEmpty()) qIdx = (qIdx - 1 + quests.size()) % quests.size(); objIdx = 0; init(); });
        btn(x + 20, y, 18, 16, ">", b -> { flush(); if (!quests.isEmpty()) qIdx = (qIdx + 1) % quests.size(); objIdx = 0; init(); });
        btn(x + 42, y, 54, 16, "+ Квест", b -> {
            flush(); QuestData q = new QuestData(); q.id = "quest_" + (quests.size() + 1);
            quests.add(q); qIdx = quests.size() - 1; objIdx = 0; init();
        });
        btn(x + 98, y, 52, 16, "- Квест", b -> { if (!quests.isEmpty()) { quests.remove(qIdx); qIdx = 0; objIdx = 0; init(); } });
        if (quests.isEmpty()) return;

        QuestData q = quests.get(qIdx);
        bQId = box(x + 178, y, 86, 15, q.id, 48);
        bQXp = box(x + 300, y, 64, 15, String.valueOf(q.rewardXp), 6);
        bQTitle = box(x + 46, y + 20, 150, 15, q.title, 64);
        bQFlag = box(x + 252, y + 20, 112, 15, q.onCompleteFlag, 48);
        bQDesc = box(x + 46, y + 39, 318, 15, q.description, 200);
        bQD1 = box(x + 46, y + 58, 92, 14, q.dialogueBefore, 48);
        bQD2 = box(x + 166, y + 58, 86, 14, q.dialogueActive, 48);
        bQD3 = box(x + 282, y + 58, 82, 14, q.dialogueCompleted, 48);

        btn(x, y + 78, 18, 16, "<", b -> { flush(); if (!q.objectives.isEmpty()) objIdx = (objIdx - 1 + q.objectives.size()) % q.objectives.size(); init(); });
        btn(x + 20, y + 78, 18, 16, ">", b -> { flush(); if (!q.objectives.isEmpty()) objIdx = (objIdx + 1) % q.objectives.size(); init(); });
        btn(x + 42, y + 78, 48, 16, "+ Цель", b -> { flush(); q.objectives.add(new QuestObjective()); objIdx = q.objectives.size() - 1; init(); });
        btn(x + 92, y + 78, 46, 16, "- Цель", b -> { if (!q.objectives.isEmpty()) { q.objectives.remove(objIdx); objIdx = 0; init(); } });
        if (!q.objectives.isEmpty()) {
            objIdx = Math.min(objIdx, q.objectives.size() - 1);
            QuestObjective o = q.objectives.get(objIdx);
            btn(x + 144, y + 78, 128, 16, o.type.label, b -> { flush(); o.type = o.type.next(); init(); });
            if (o.type == ObjectiveType.TALK_TO_NPC && !worldNpcs.isEmpty()) {
                btn(x + 276, y + 78, 88, 16, "Выбрать NPC", b -> {
                    flush();
                    int cur = 0;
                    for (int i = 0; i < worldNpcs.size(); i++) if (worldNpcs.get(i)[0].equals(o.targetId)) cur = i + 1;
                    o.targetId = worldNpcs.get(cur % worldNpcs.size())[0];
                    init();
                });
            }
            bObjTgt = box(x + 42, y + 98, 250, 15, o.targetId, 80);
            bObjCnt = box(x + 318, y + 98, 46, 15, String.valueOf(o.count), 5);
            bOx = box(x + 16, y + 117, 50, 14, String.valueOf(o.x), 8);
            bOy = box(x + 84, y + 117, 50, 14, String.valueOf(o.y), 8);
            bOz = box(x + 152, y + 117, 50, 14, String.valueOf(o.z), 8);
            bOr = box(x + 220, y + 117, 36, 14, String.valueOf(o.radius), 4);
        }
        btn(x, y + 138, 122, 16, "+ Награда из руки", b -> {
            flush();
            if (minecraft != null && minecraft.player != null) {
                ItemStack h = minecraft.player.getMainHandItem();
                if (!h.isEmpty()) q.rewardItems.add(h.copy());
            }
            init();
        });
        btn(x + 128, y + 138, 108, 16, "Очист. награды", b -> { flush(); q.rewardItems.clear(); init(); });
    }

    private void initTemplates(int x, int y) {
        btn(x + 260, y, 104, 16, "Копировать ID", b -> { if (minecraft != null) minecraft.keyboardHandler.setClipboard(cfg.getString("NpcId")); });
        bTplName = box(x + 74, y + 26, 178, 15, "", 48);
        btn(x + 258, y + 25, 106, 17, "Сохранить шаблон", b -> {
            String n = bTplName.getValue().trim();
            if (!n.isEmpty()) {
                ModNetwork.CH.sendToServer(new ModNetwork.C2SSaveConfig(entityId, buildPayload()));
                ModNetwork.CH.sendToServer(new ModNetwork.C2STemplate(entityId, (byte) 0, n));
            }
        });
        btn(x, y + 52, 20, 17, "<", b -> { if (!templates.isEmpty()) tplIdx = (tplIdx - 1 + templates.size()) % templates.size(); init(); });
        btn(x + 24, y + 52, 20, 17, ">", b -> { if (!templates.isEmpty()) tplIdx = (tplIdx + 1) % templates.size(); init(); });
        btn(x + 216, y + 52, 74, 17, "Загрузить", b -> {
            if (!templates.isEmpty()) ModNetwork.CH.sendToServer(new ModNetwork.C2STemplate(entityId, (byte) 1, templates.get(tplIdx)));
        });
        btn(x + 294, y + 52, 70, 17, "Удалить", b -> {
            if (!templates.isEmpty()) ModNetwork.CH.sendToServer(new ModNetwork.C2STemplate(entityId, (byte) 2, templates.get(tplIdx)));
        });
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        DiscoStyle.drawPanel(g, px, py, pw, ph, DiscoStyle.ACCENT_RUST);
        int x = px + 12, y = py + 34;
        if (tab == 0) {
            g.drawString(font, "Имя:", x, y + 3, DiscoStyle.TEXT_MUTED, false);
            g.drawString(font, "Размер:", x + 200, y + 3, DiscoStyle.TEXT_MUTED, false);
            g.drawString(font, "Скин:", x, y + 25, DiscoStyle.TEXT_MUTED, false);
            g.drawString(font, "Пресеты: steve, alex, ari, efe, kai, makena, noor, sunny, zuri или URL", x, y + 154, 0xFF757064, false);
        } else if (tab == 1) {
            g.drawString(font, "Радиус:", x, y + 29, DiscoStyle.TEXT_MUTED, false);
            g.drawString(font, "Пауза (тики):", x + 114, y + 29, DiscoStyle.TEXT_MUTED, false);
            g.drawString(font, "Точки маршрута (" + waypoints.size() + "):", x, y + 80, DiscoStyle.ACCENT_OCHRE, false);
            for (int i = 0; i < Math.min(8, waypoints.size()); i++) {
                BlockPos bp = waypoints.get(i);
                g.drawString(font, (i + 1) + ") " + bp.getX() + ", " + bp.getY() + ", " + bp.getZ(), x + 6, y + 94 + i * 10, DiscoStyle.TEXT_PARCHMENT, false);
            }
        } else if (tab == 2) {
            if (nodes.isEmpty()) {
                g.drawString(font, "Нажмите «+ Нода», чтобы создать первый диалог.", x, y + 28, DiscoStyle.TEXT_MUTED, false);
            } else {
                g.drawString(font, "ID:", x + 152, y + 4, DiscoStyle.TEXT_MUTED, false);
                g.drawString(font, "Звук:", x + 252, y + 4, DiscoStyle.TEXT_MUTED, false);
                g.drawString(font, "Текст:", x, y + 23, DiscoStyle.TEXT_MUTED, false);
                DialogueNode n = nodes.get(nIdx);
                if (!n.options.isEmpty()) {
                    int safeO = Math.min(oIdx, n.options.size() - 1);
                    g.drawString(font, "Ответ:", x, y + 65, DiscoStyle.TEXT_MUTED, false);
                    g.drawString(font, "Тег:", x + 224, y + 65, DiscoStyle.TEXT_MUTED, false);
                    g.drawString(font, "Флаг:", x, y + 84, DiscoStyle.TEXT_MUTED, false);
                    g.drawString(font, "Кв:", x + 104, y + 84, DiscoStyle.TEXT_MUTED, false);
                    g.drawString(font, "П:", x + 194, y + 84, DiscoStyle.TEXT_MUTED, false);
                    if (!n.options.get(safeO).actions.isEmpty())
                        g.drawString(font, "Цель:", x, y + 128, DiscoStyle.TEXT_MUTED, false);
                }
            }
        } else if (tab == 3) {
            if (quests.isEmpty()) {
                g.drawString(font, "Нажмите «+ Квест», чтобы создать задание.", x, y + 28, DiscoStyle.TEXT_MUTED, false);
            } else {
                g.drawString(font, "ID:", x + 156, y + 3, DiscoStyle.TEXT_MUTED, false);
                g.drawString(font, "XP:", x + 276, y + 3, DiscoStyle.TEXT_MUTED, false);
                g.drawString(font, "Имя:", x, y + 23, DiscoStyle.TEXT_MUTED, false);
                g.drawString(font, "Флаг:", x + 216, y + 23, DiscoStyle.TEXT_MUTED, false);
                g.drawString(font, "Опис:", x, y + 42, DiscoStyle.TEXT_MUTED, false);
                g.drawString(font, "До:", x, y + 61, DiscoStyle.TEXT_MUTED, false);
                g.drawString(font, "Акт:", x + 142, y + 61, DiscoStyle.TEXT_MUTED, false);
                g.drawString(font, "Посл:", x + 254, y + 61, DiscoStyle.TEXT_MUTED, false);
                QuestData q = quests.get(qIdx);
                if (!q.objectives.isEmpty()) {
                    g.drawString(font, "Цель:", x, y + 101, DiscoStyle.TEXT_MUTED, false);
                    g.drawString(font, "Шт:", x + 296, y + 101, DiscoStyle.TEXT_MUTED, false);
                    g.drawString(font, "X:", x, y + 120, DiscoStyle.TEXT_MUTED, false);
                    g.drawString(font, "Y:", x + 68, y + 120, DiscoStyle.TEXT_MUTED, false);
                    g.drawString(font, "Z:", x + 136, y + 120, DiscoStyle.TEXT_MUTED, false);
                    g.drawString(font, "R:", x + 206, y + 120, DiscoStyle.TEXT_MUTED, false);
                }
                g.drawString(font, "Наград: " + q.rewardItems.size(), x + 244, y + 142, DiscoStyle.ACCENT_OCHRE, false);
            }
        } else {
            g.drawString(font, "ID: " + font.plainSubstrByWidth(cfg.getString("NpcId"), 238), x, y + 4, DiscoStyle.ACCENT_TEAL, false);
            g.drawString(font, "Шаблон:", x, y + 29, DiscoStyle.TEXT_MUTED, false);
            String curTpl = templates.isEmpty() ? "(пусто)" : templates.get(Math.min(tplIdx, templates.size() - 1));
            g.drawString(font, font.plainSubstrByWidth(curTpl, 160), x + 52, y + 56, DiscoStyle.TEXT_PARCHMENT, false);
            g.drawString(font, "NPC в мире (" + worldNpcs.size() + "):", x, y + 80, DiscoStyle.ACCENT_OCHRE, false);
            for (int i = 0; i < Math.min(8, worldNpcs.size()); i++) {
                String[] e = worldNpcs.get(i);
                g.drawString(font, font.plainSubstrByWidth(e[1] + " → " + e[0], 356), x + 4, y + 94 + i * 10, DiscoStyle.TEXT_MUTED, false);
            }
        }
        super.render(g, mx, my, pt);
    }
}
