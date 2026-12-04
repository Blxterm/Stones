package com.aliahmed.stones;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;

public class StonesMod implements ModInitializer {
    public static final String MOD_ID = "stones";

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(SkyPayload.TYPE, SkyPayload.CODEC);
        ModItems.init();

        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                StoneDropCommand.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            StoneManager.tick(server);
            MeteorEvent.tickCurrent();
        });

        // Mod is mandatory: a client without it cannot receive our channel -> refused
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (!ServerPlayNetworking.canSend(handler.player, SkyPayload.TYPE)) {
                handler.disconnect(Component.literal(
                        "لازم تنزل مود Stones عشان تدخل السيرفر. اطلب الملف من صاحب السيرفر وحطه في مجلد mods (Fabric 26.3 + Fabric API)."));
                return;
            }
            MeteorEvent.syncJoin(handler.player);
        });
    }
}
