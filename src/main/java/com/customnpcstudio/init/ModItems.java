package com.customnpcstudio.init;

import com.customnpcstudio.CustomNpcStudio;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CustomNpcStudio.MODID);

    public static final RegistryObject<Item> NPC_SPAWN_EGG =
            ITEMS.register("npc_spawn_egg", () -> new ForgeSpawnEggItem(
                    ModEntities.CUSTOM_NPC, 0x1E2229, 0xC84B31, new Item.Properties()));
}
