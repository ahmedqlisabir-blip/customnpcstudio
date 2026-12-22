package com.customnpcstudio.entity;

import com.customnpcstudio.menu.NpcTradeMenu;
import com.customnpcstudio.network.ModNetwork;
import com.customnpcstudio.npc.NpcData.*;
import com.customnpcstudio.world.NpcWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class CustomNpcEntity extends PathfinderMob {
    public static final byte FLAG_DIALOGUE = 1;
    public static final byte FLAG_TRADING  = 1 << 1;
    public static final byte FLAG_QUESTS   = 1 << 2;
    public static final int MAX_TRADES = 8;

    private static final EntityDataAccessor<String> NPC_ID = SynchedEntityData.defineId(CustomNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SKIN = SynchedEntityData.defineId(CustomNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(CustomNpcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> LOOK = SynchedEntityData.defineId(CustomNpcEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> BEHAVIOR = SynchedEntityData.defineId(CustomNpcEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ANIM = SynchedEntityData.defineId(CustomNpcEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> MODEL = SynchedEntityData.defineId(CustomNpcEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> MODULES = SynchedEntityData.defineId(CustomNpcEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> LOCKED_YAW = SynchedEntityData.defineId(CustomNpcEntity.class, EntityDataSerializers.FLOAT);

    public BlockPos homePos = BlockPos.ZERO;
    public int wanderRadius = 8;
    public int waypointPauseTicks = 40;
    public int talkingTicks = 0;
    public boolean stopOnTalk = true;
    public final List<BlockPos> waypoints = new ArrayList<>();
    public final List<DialogueNode> dialogueNodes = new ArrayList<>();
    public final List<TradeOffer> tradeOffers = new ArrayList<>();
    public final List<QuestData> quests = new ArrayList<>();
    private boolean registered = false;

    public CustomNpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        if (!level.isClientSide) this.entityData.set(NPC_ID, UUID.randomUUID().toString());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0D).add(Attributes.MOVEMENT_SPEED, 0.25D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(NPC_ID, "");
        this.entityData.define(SKIN, "steve");
        this.entityData.define(SCALE, 1.0F);
        this.entityData.define(LOOK, (byte) LookMode.IGNORE.ordinal());
        this.entityData.define(BEHAVIOR, (byte) BehaviorMode.STAND.ordinal());
        this.entityData.define(ANIM, (byte) AnimMode.IDLE.ordinal());
        this.entityData.define(MODEL, (byte) ModelType.WIDE.ordinal());
        this.entityData.define(MODULES, (byte) 0); // при спавне пустой NPC
        this.entityData.define(LOCKED_YAW, 0.0F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new NpcLookGoal(this));
        this.goalSelector.addGoal(2, new NpcMoveGoal(this));
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor lvl, DifficultyInstance diff, MobSpawnType reason,
                                        @Nullable SpawnGroupData sd, @Nullable CompoundTag tag) {
        SpawnGroupData res = super.finalizeSpawn(lvl, diff, reason, sd, tag);
        this.homePos = this.blockPosition();
        this.entityData.set(LOCKED_YAW, this.getYRot());
        this.setInvulnerable(true);
        return res;
    }

    @Override
    public void tick() {
        super.tick();
        if (talkingTicks > 0) talkingTicks--;
        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            if (!registered || tickCount % 600 == 0) {
                registerInWorld(sl);
                registered = true;
            }
            if (getBehaviorMode() != BehaviorMode.STAND || walkAnimation.speed() >= 0.05F) {
                if (getLookMode() == LookMode.FULL_BODY_TRACK) entityData.set(LOCKED_YAW, yBodyRot);
            }
        }
        if (getBehaviorMode() == BehaviorMode.STAND && walkAnimation.speed() < 0.05F) {
            LookMode lm = getLookMode();
            if (lm == LookMode.IGNORE) {
                float y = entityData.get(LOCKED_YAW);
                this.yBodyRot = y; this.setYRot(y); this.yHeadRot = y; this.setXRot(0);
            } else if (lm == LookMode.HEAD_ONLY) {
                float y = entityData.get(LOCKED_YAW);
                this.yBodyRot = y; this.setYRot(y);
            }
        }
    }

    public void registerInWorld(ServerLevel sl) {
        if (getNpcId().isEmpty()) entityData.set(NPC_ID, UUID.randomUUID().toString());
        NpcWorldData.get(sl).registerNpc(getNpcId(), getDisplayNameString(),
                sl.dimension().location().toString(), blockPosition());
    }

    public String getNpcId() { return entityData.get(NPC_ID); }
    public String getSkinSource() { return entityData.get(SKIN); }
    public float getNpcScale() { return entityData.get(SCALE); }
    public LookMode getLookMode() { return LookMode.values()[Mth.clamp(entityData.get(LOOK), 0, LookMode.values().length - 1)]; }
    public BehaviorMode getBehaviorMode() { return BehaviorMode.values()[Mth.clamp(entityData.get(BEHAVIOR), 0, BehaviorMode.values().length - 1)]; }
    public AnimMode getAnimMode() { return AnimMode.values()[Mth.clamp(entityData.get(ANIM), 0, AnimMode.values().length - 1)]; }
    public ModelType getModelType() { return ModelType.values()[Mth.clamp(entityData.get(MODEL), 0, ModelType.values().length - 1)]; }
    public byte getModuleFlags() { return entityData.get(MODULES); }
    public boolean hasModule(byte flag) { return (entityData.get(MODULES) & flag) != 0; }
    public String getDisplayNameString() { return hasCustomName() ? getCustomName().getString() : "NPC"; }

    public void setNpcScale(float s) {
        entityData.set(SCALE, Mth.clamp(s, 0.25F, 4.0F));
        refreshDimensions();
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> k) { super.onSyncedDataUpdated(k); if (SCALE.equals(k)) refreshDimensions(); }
    @Override public EntityDimensions getDimensions(Pose p) { return super.getDimensions(p).scale(getNpcScale()); }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean isPushable() { return getBehaviorMode() != BehaviorMode.STAND; }

    public DialogueNode getNode(String id) {
        for (DialogueNode n : dialogueNodes) if (n.id.equals(id)) return n;
        return dialogueNodes.isEmpty() ? null : dialogueNodes.get(0);
    }

    public QuestData getQuest(String id) {
        for (QuestData q : quests) if (q.id.equals(id)) return q;
        return null;
    }

    public String resolveStartNode(ServerPlayer sp) {
        if (level() instanceof ServerLevel sl) {
            NpcWorldData wd = NpcWorldData.get(sl);
            UUID pid = sp.getUUID();
            for (QuestData q : quests) {
                if (wd.isCompleted(pid, q.id) && !q.dialogueCompleted.isEmpty()) return q.dialogueCompleted;
                if (wd.isActive(pid, q.id) && !q.dialogueActive.isEmpty()) return q.dialogueActive;
                if (!wd.isCompleted(pid, q.id) && !wd.isActive(pid, q.id) && !q.dialogueBefore.isEmpty()) return q.dialogueBefore;
            }
        }
        return dialogueNodes.isEmpty() ? "start" : dialogueNodes.get(0).id;
    }

    public boolean isOptionVisible(ServerPlayer sp, DialogueOption o) {
        if (!(level() instanceof ServerLevel sl)) return true;
        NpcWorldData wd = NpcWorldData.get(sl);
        UUID pid = sp.getUUID();
        if (!wd.hasFlag(pid, o.reqFlag)) return false;
        if (!wd.isCompleted(pid, o.reqQuestDone)) return false;
        if (!o.reqQuestActive.isEmpty() && !wd.isActive(pid, o.reqQuestActive)) return false;
        if (!o.reqItemId.isEmpty() && NpcWorldData.countItem(sp, o.reqItemId) < o.reqItemCount) return false;
        return true;
    }

    public void openTrade(ServerPlayer sp, boolean editorMode) {
        if (editorMode && !sp.hasPermissions(2)) return;
        CompoundTag tradeTag = buildTradesTag(sp, editorMode);
        NetworkHooks.openScreen(sp, new SimpleMenuProvider(
                (winId, inv, p) -> new NpcTradeMenu(winId, inv, this, editorMode),
                Component.literal(getDisplayNameString())
        ), buf -> {
            buf.writeInt(this.getId());
            buf.writeBoolean(editorMode);
            buf.writeNbt(tradeTag);
        });
    }

    public CompoundTag buildTradesTag(ServerPlayer sp, boolean editorMode) {
        CompoundTag root = new CompoundTag();
        ListTag list = new ListTag();
        NpcWorldData wd = (level() instanceof ServerLevel sl) ? NpcWorldData.get(sl) : null;
        for (int i = 0; i < tradeOffers.size() && i < MAX_TRADES; i++) {
            TradeOffer o = tradeOffers.get(i);
            if (!editorMode) {
                if (o.result.isEmpty() || (o.costA.isEmpty() && o.costB.isEmpty())) continue;
                if (wd != null && (!wd.hasFlag(sp.getUUID(), o.requiredFlag) || !wd.isCompleted(sp.getUUID(), o.requiredQuestId))) continue;
            }
            CompoundTag t = o.save();
            t.putInt("RealIdx", i);
            int used = (wd != null && !editorMode) ? wd.playerData(sp.getUUID()).tradeUses.getOrDefault(getNpcId() + ":" + i, 0) : 0;
            t.putInt("Used", used);
            list.add(t);
        }
        root.put("Offers", list);
        return root;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        boolean isAdmin = sp.hasPermissions(2);
        if (sp.isShiftKeyDown() && isAdmin) { ModNetwork.sendOpenEditor(sp, this); return InteractionResult.CONSUME; }
        talkingTicks = 100;
        if (level() instanceof ServerLevel sl) NpcWorldData.get(sl).onTalkToNpc(sp, getNpcId());
        boolean d = hasModule(FLAG_DIALOGUE), t = hasModule(FLAG_TRADING), q = hasModule(FLAG_QUESTS);
        int count = (d ? 1 : 0) + (t ? 1 : 0) + (q ? 1 : 0);
        if (count == 0 && !isAdmin) return InteractionResult.PASS;
        if (count == 1 && !isAdmin) {
            if (d) ModNetwork.sendOpenDialogue(sp, this, resolveStartNode(sp));
            else if (t) openTrade(sp, false);
            else ModNetwork.sendOpenQuests(sp, this);
        } else {
            ModNetwork.sendOpenHub(sp, this);
        }
        return InteractionResult.CONSUME;
    }

    public CompoundTag saveConfig(boolean includeId) {
        CompoundTag t = new CompoundTag();
        if (includeId) t.putString("NpcId", getNpcId());
        t.putString("Name", hasCustomName() ? getCustomName().getString() : "");
        t.putBoolean("ShowName", isCustomNameVisible());
        t.putBoolean("Invuln", isInvulnerable());
        t.putString("Skin", getSkinSource());
        t.putFloat("Scale", getNpcScale());
        t.putByte("Look", entityData.get(LOOK));
        t.putByte("Behavior", entityData.get(BEHAVIOR));
        t.putByte("Anim", entityData.get(ANIM));
        t.putByte("Model", entityData.get(MODEL));
        t.putByte("Modules", entityData.get(MODULES));
        t.putFloat("Yaw", entityData.get(LOCKED_YAW));
        t.putLong("Home", homePos.asLong());
        t.putInt("Radius", wanderRadius);
        t.putInt("Pause", waypointPauseTicks);
        t.putBoolean("StopTalk", stopOnTalk);
        t.putLongArray("Waypoints", waypoints.stream().mapToLong(BlockPos::asLong).toArray());
        ListTag dl = new ListTag(); dialogueNodes.forEach(n -> dl.add(n.save())); t.put("Dialogues", dl);
        ListTag tl = new ListTag(); tradeOffers.forEach(o -> tl.add(o.save())); t.put("Trades", tl);
        ListTag ql = new ListTag(); quests.forEach(q -> ql.add(q.save())); t.put("Quests", ql);
        return t;
    }

    public void loadConfig(CompoundTag t, boolean loadId) {
        if (loadId && t.contains("NpcId")) entityData.set(NPC_ID, t.getString("NpcId"));
        if (t.contains("Name")) {
            String n = t.getString("Name").trim();
            if (n.length() > 64) n = n.substring(0, 64);
            setCustomName(n.isEmpty() ? null : Component.literal(n));
        }
        if (t.contains("ShowName")) setCustomNameVisible(t.getBoolean("ShowName"));
        if (t.contains("Invuln")) setInvulnerable(t.getBoolean("Invuln"));
        if (t.contains("Skin")) entityData.set(SKIN, t.getString("Skin").trim());
        if (t.contains("Scale")) setNpcScale(t.getFloat("Scale"));
        if (t.contains("Look")) entityData.set(LOOK, t.getByte("Look"));
        if (t.contains("Behavior")) entityData.set(BEHAVIOR, t.getByte("Behavior"));
        if (t.contains("Anim")) entityData.set(ANIM, t.getByte("Anim"));
        if (t.contains("Model")) entityData.set(MODEL, t.getByte("Model"));
        if (t.contains("Modules")) entityData.set(MODULES, t.getByte("Modules"));
        if (t.contains("Yaw")) entityData.set(LOCKED_YAW, t.getFloat("Yaw"));
        if (t.contains("Home")) homePos = BlockPos.of(t.getLong("Home"));
        if (t.contains("Radius")) wanderRadius = Mth.clamp(t.getInt("Radius"), 1, 64);
        if (t.contains("Pause")) waypointPauseTicks = Mth.clamp(t.getInt("Pause"), 0, 1200);
        if (t.contains("StopTalk")) stopOnTalk = t.getBoolean("StopTalk");
        if (t.contains("Waypoints")) {
            waypoints.clear();
            for (long l : t.getLongArray("Waypoints")) waypoints.add(BlockPos.of(l));
        }
        if (t.contains("Dialogues")) {
            dialogueNodes.clear();
            ListTag dl = t.getList("Dialogues", Tag.TAG_COMPOUND);
            for (int i = 0; i < dl.size(); i++) dialogueNodes.add(DialogueNode.load(dl.getCompound(i)));
        }
        if (t.contains("Trades")) {
            tradeOffers.clear();
            ListTag tl = t.getList("Trades", Tag.TAG_COMPOUND);
            for (int i = 0; i < tl.size() && i < MAX_TRADES; i++) tradeOffers.add(TradeOffer.load(tl.getCompound(i)));
        }
        if (t.contains("Quests")) {
            quests.clear();
            ListTag ql = t.getList("Quests", Tag.TAG_COMPOUND);
            for (int i = 0; i < ql.size(); i++) quests.add(QuestData.load(ql.getCompound(i)));
        }
        if (!level().isClientSide && level() instanceof ServerLevel sl) registerInWorld(sl);
    }

    @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); t.put("NpcCfg", saveConfig(true)); }
    @Override public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.contains("NpcCfg")) { loadConfig(t.getCompound("NpcCfg"), true); registered = false; }
    }

    private static class NpcLookGoal extends Goal {
        private final CustomNpcEntity npc;
        private Player target;
        NpcLookGoal(CustomNpcEntity npc) { this.npc = npc; setFlags(EnumSet.of(Flag.LOOK)); }
        @Override public boolean canUse() {
            if (npc.getLookMode() == LookMode.IGNORE) return false;
            target = npc.level().getNearestPlayer(npc, 8.0D);
            return target != null && EntitySelector.NO_SPECTATORS.test(target);
        }
        @Override public boolean canContinueToUse() { return target != null && target.isAlive() && npc.distanceToSqr(target) < 81 && npc.getLookMode() != LookMode.IGNORE; }
        @Override public void tick() {
            npc.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (npc.getLookMode() == LookMode.FULL_BODY_TRACK && npc.walkAnimation.speed() < 0.05F) {
                double dx = target.getX() - npc.getX(), dz = target.getZ() - npc.getZ();
                float yaw = (float) (Mth.atan2(dz, dx) * (180F / Math.PI)) - 90F;
                npc.setYRot(Mth.rotLerp(0.15F, npc.getYRot(), yaw));
                npc.yBodyRot = npc.getYRot();
            }
        }
    }

    private static class NpcMoveGoal extends Goal {
        private final CustomNpcEntity npc;
        private int wpIdx = 0, wait = 0;
        NpcMoveGoal(CustomNpcEntity npc) { this.npc = npc; setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (npc.stopOnTalk && npc.talkingTicks > 0) return false;
            return npc.getBehaviorMode() != BehaviorMode.STAND && npc.getNavigation().isDone();
        }
        @Override public boolean canContinueToUse() {
            return !(npc.stopOnTalk && npc.talkingTicks > 0) && npc.getBehaviorMode() != BehaviorMode.STAND;
        }
        @Override public void tick() {
            if (wait > 0) { wait--; return; }
            if (npc.getBehaviorMode() == BehaviorMode.WANDER_RADIUS) {
                if (npc.getNavigation().isDone()) {
                    BlockPos h = npc.homePos.equals(BlockPos.ZERO) ? npc.blockPosition() : npc.homePos;
                    Vec3 v = LandRandomPos.getPosTowards(npc, npc.wanderRadius, 4, Vec3.atBottomCenterOf(h));
                    if (v != null) npc.getNavigation().moveTo(v.x, v.y, v.z, 0.75D);
                    wait = 60 + npc.random.nextInt(80);
                }
            } else if (npc.getBehaviorMode() == BehaviorMode.WAYPOINTS && !npc.waypoints.isEmpty()) {
                if (wpIdx >= npc.waypoints.size()) wpIdx = 0;
                BlockPos target = npc.waypoints.get(wpIdx);
                if (npc.blockPosition().distSqr(target) <= 2.25D) {
                    wpIdx = (wpIdx + 1) % npc.waypoints.size();
                    wait = npc.waypointPauseTicks;
                } else if (npc.getNavigation().isDone()) {
                    npc.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 0.85D);
                }
            }
        }
    }
}
