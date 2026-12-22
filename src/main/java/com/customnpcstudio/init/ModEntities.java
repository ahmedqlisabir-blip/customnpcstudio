package com.customnpcstudio.init;

import com.customnpcstudio.CustomNpcStudio;
import com.customnpcstudio.entity.CustomNpcEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, CustomNpcStudio.MODID);

    public static final RegistryObject<EntityType<CustomNpcEntity>> CUSTOM_NPC =
            ENTITY_TYPES.register("custom_npc", () -> EntityType.Builder
                    .of(CustomNpcEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).build("custom_npc"));
}
