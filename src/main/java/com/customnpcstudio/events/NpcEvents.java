package com.customnpcstudio.events;

import com.customnpcstudio.CustomNpcStudio;
import com.customnpcstudio.world.NpcWorldData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CustomNpcStudio.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class NpcEvents {
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level() instanceof ServerLevel sl &&
                event.getSource().getEntity() instanceof ServerPlayer sp) {
            ResourceLocation key = EntityType.getKey(event.getEntity().getType());
            if (key != null) NpcWorldData.get(sl).onEntityKilled(sp, key.toString());
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer sp &&
                sp.tickCount % 20 == 0 && sp.level() instanceof ServerLevel sl) {
            NpcWorldData.get(sl).onCheckLocations(sp);
        }
    }
}
