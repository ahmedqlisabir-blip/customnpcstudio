package com.customnpcstudio.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

public class ClientPacketHandler {
    public static void openHub(int id, String name, byte flags, boolean admin) {
        Minecraft.getInstance().setScreen(new NpcHubScreen(id, name, flags, admin));
    }
    public static void openDialogue(int id, String name, CompoundTag node) {
        Minecraft.getInstance().setScreen(new NpcDialogueScreen(id, name, node));
    }
    public static void openQuests(int id, String name, CompoundTag data) {
        Minecraft.getInstance().setScreen(new NpcQuestScreen(id, name, data));
    }
    public static void openEditor(int id, CompoundTag cfg, CompoundTag meta) {
        Minecraft.getInstance().setScreen(new NpcEditorScreen(id, cfg, meta));
    }
}
