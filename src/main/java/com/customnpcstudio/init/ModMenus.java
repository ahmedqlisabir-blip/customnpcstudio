package com.customnpcstudio.init;

import com.customnpcstudio.CustomNpcStudio;
import com.customnpcstudio.menu.NpcTradeMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, CustomNpcStudio.MODID);

    public static final RegistryObject<MenuType<NpcTradeMenu>> NPC_TRADE =
            MENUS.register("npc_trade", () -> IForgeMenuType.create(NpcTradeMenu::new));
}
