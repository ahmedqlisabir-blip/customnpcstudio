package com.customnpcstudio;

import com.customnpcstudio.entity.CustomNpcEntity;
import com.customnpcstudio.init.ModEntities;
import com.customnpcstudio.init.ModItems;
import com.customnpcstudio.init.ModMenus;
import com.customnpcstudio.network.ModNetwork;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(CustomNpcStudio.MODID)
public class CustomNpcStudio {
    public static final String MODID = "customnpcstudio";

    public CustomNpcStudio() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITY_TYPES.register(bus);
        ModItems.ITEMS.register(bus);
        ModMenus.MENUS.register(bus);
        bus.addListener(this::commonSetup);
        bus.addListener(this::registerAttributes);
        bus.addListener(this::addCreative);
    }

    private void commonSetup(final FMLCommonSetupEvent e) { e.enqueueWork(ModNetwork::register); }
    private void registerAttributes(final EntityAttributeCreationEvent e) {
        e.put(ModEntities.CUSTOM_NPC.get(), CustomNpcEntity.createAttributes().build());
    }
    private void addCreative(final BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(ModItems.NPC_SPAWN_EGG);
    }
}
