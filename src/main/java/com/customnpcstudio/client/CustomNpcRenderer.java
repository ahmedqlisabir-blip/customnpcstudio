package com.customnpcstudio.client;

import com.customnpcstudio.CustomNpcStudio;
import com.customnpcstudio.entity.CustomNpcEntity;
import com.customnpcstudio.npc.NpcData.AnimMode;
import com.customnpcstudio.npc.NpcData.ModelType;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class CustomNpcRenderer extends HumanoidMobRenderer<CustomNpcEntity, PlayerModel<CustomNpcEntity>> {
    private static final ResourceLocation STEVE = new ResourceLocation("minecraft", "textures/entity/player/wide/steve.png");
    private static final ResourceLocation ALEX  = new ResourceLocation("minecraft", "textures/entity/player/slim/alex.png");
    private static final Map<String, ResourceLocation> URL_CACHE = new ConcurrentHashMap<>();
    private static final Set<String> LOADING = ConcurrentHashMap.newKeySet();
    private static final Set<String> PRESETS = Set.of("steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri");

    private final CustomNpcModel wideModel;
    private final CustomNpcModel slimModel;

    public CustomNpcRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CustomNpcModel(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wideModel = (CustomNpcModel) this.model;
        this.slimModel = new CustomNpcModel(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
    }

    @Override
    public void render(CustomNpcEntity npc, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        this.model = (npc.getModelType() == ModelType.SLIM) ? slimModel : wideModel;
        super.render(npc, yaw, pt, ps, buf, light);
    }

    @Override
    protected void scale(CustomNpcEntity npc, PoseStack ps, float pt) {
        float s = npc.getNpcScale();
        ps.scale(s, s, s);
        if (npc.getAnimMode() == AnimMode.SIT) ps.translate(0.0F, 0.55F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(CustomNpcEntity npc) {
        String src = npc.getSkinSource().trim();
        String lower = src.toLowerCase();
        if (PRESETS.contains(lower)) {
            String dir = (npc.getModelType() == ModelType.SLIM || lower.equals("alex")) ? "slim" : "wide";
            return new ResourceLocation("minecraft", "textures/entity/player/" + dir + "/" + lower + ".png");
        }
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            ResourceLocation cached = URL_CACHE.get(src);
            if (cached != null) return cached;
            if (LOADING.add(src)) fetchSkinAsync(src);
        }
        return npc.getModelType() == ModelType.SLIM ? ALEX : STEVE;
    }

    private static void fetchSkinAsync(String urlStr) {
        Thread t = new Thread(() -> {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(urlStr).openConnection();
                con.setConnectTimeout(5000);
                con.setReadTimeout(7000);
                con.setRequestProperty("User-Agent", "CustomNpcStudio/1.0");
                try (InputStream in = con.getInputStream()) {
                    byte[] bytes = in.readNBytes(2 * 1024 * 1024);
                    if (bytes.length > 64) {
                        NativeImage img = NativeImage.read(new ByteArrayInputStream(bytes));
                        Minecraft.getInstance().execute(() -> {
                            DynamicTexture tex = new DynamicTexture(img);
                            ResourceLocation rl = Minecraft.getInstance().getTextureManager()
                                    .register(CustomNpcStudio.MODID + "_skin_" + Math.abs(urlStr.hashCode()), tex);
                            URL_CACHE.put(urlStr, rl);
                        });
                    }
                }
            } catch (Exception ignored) {
            } finally {
                LOADING.remove(urlStr);
            }
        }, "NPC-Skin-Loader");
        t.setDaemon(true);
        t.start();
    }

    public static class CustomNpcModel extends PlayerModel<CustomNpcEntity> {
        public CustomNpcModel(ModelPart root, boolean slim) { super(root, slim); }

        @Override
        public void setupAnim(CustomNpcEntity npc, float swing, float swingAmt, float age, float headYaw, float headPitch) {
            super.setupAnim(npc, swing, swingAmt, age, headYaw, headPitch);
            AnimMode mode = npc.getAnimMode();
            float breathe = Mth.sin(age * 0.06F) * 0.03F;
            if (swingAmt < 0.08F) {
                switch (mode) {
                    case IDLE -> { rightArm.zRot += breathe + 0.04F; leftArm.zRot -= breathe + 0.04F; }
                    case WALK -> {
                        float w = Mth.sin(age * 0.22F) * 0.55F;
                        rightArm.xRot = w; leftArm.xRot = -w; rightLeg.xRot = -w * 0.9F; leftLeg.xRot = w * 0.9F;
                    }
                    case RUN -> {
                        float r = Mth.sin(age * 0.38F) * 0.95F;
                        rightArm.xRot = r; leftArm.xRot = -r; rightLeg.xRot = -r; leftLeg.xRot = r;
                    }
                    case WAVE -> {
                        rightArm.xRot = -2.65F;
                        rightArm.zRot = -0.35F + Mth.sin(age * 0.28F) * 0.32F;
                        leftArm.zRot -= breathe;
                    }
                    case SIT -> {
                        rightLeg.xRot = -1.42F; rightLeg.yRot = 0.14F;
                        leftLeg.xRot = -1.42F; leftLeg.yRot = -0.14F;
                        rightArm.xRot = -0.55F; leftArm.xRot = -0.55F;
                    }
                    case THINK -> {
                        rightArm.xRot = -1.15F; rightArm.yRot = -0.45F; rightArm.zRot = 0.15F;
                        head.xRot += 0.18F;
                    }
                    case GUARD -> {
                        rightArm.xRot = -0.78F; rightArm.yRot = -0.55F;
                        leftArm.xRot = -0.78F; leftArm.yRot = 0.55F;
                    }
                }
            }
            this.hat.copyFrom(this.head);
            this.rightSleeve.copyFrom(this.rightArm);
            this.leftSleeve.copyFrom(this.leftArm);
            this.rightPants.copyFrom(this.rightLeg);
            this.leftPants.copyFrom(this.leftLeg);
            this.jacket.copyFrom(this.body);
        }
    }
}
