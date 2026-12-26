package com.eagle.client;

import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

import java.io.File;

@Mod(modid = EagleClientMod.MOD_ID, name = "Eagle", version = "1.0.0",
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class EagleClientMod {
    public static final String MOD_ID = "eagle";

    private EagleConfig config;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = new EagleConfig(new File(event.getModConfigurationDirectory(), "eagle.json"));
        config.load();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        KeyBinding toggleKey = new KeyBinding("key.eagle.toggle", config.toggleKeyCode, "Eagle");
        ClientRegistry.registerKeyBinding(toggleKey);

        EagleHudRenderer hud = new EagleHudRenderer(config);
        EagleController controller = new EagleController(config, toggleKey, hud);

        MinecraftForge.EVENT_BUS.register(controller);
        MinecraftForge.EVENT_BUS.register(hud);
        ClientCommandHandler.instance.registerCommand(new EagleCommand(config, controller));
    }
}
