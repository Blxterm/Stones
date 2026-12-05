package com.aliahmed.stones;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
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

        // all stones (and the Master Of stones) are available in the Creative inventory
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            for (StoneItem stone : ModItems.ALL) entries.accept(stone);
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                StoneDropCommand.register(dispatcher));

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClientSide() && entity instanceof LivingEntity target
                    && StoneManager.carries(player, ModItems.PURPLE)) {
                int duration = 15 * 20;
                target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.POISON, duration, 0, false, true, true));
                target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.WEAKNESS, duration, 1, false, true, true));
                target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.SLOWNESS, duration, 1, false, true, true));
            }
            return InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            StoneManager.tick(server);
            MeteorEvent.tickCurrent();
        });

        // Mod is mandatory: a client without it cannot receive our channel -> refused
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (!ServerPlayNetworking.canSend(handler.player, SkyPayload.TYPE)) {
                handler.disconnect(Component.literal(
                        "لازم تنزل مود Stones عشان تدخل السيرفر. اطلب الملف من صاحب السيرفر وحطه في مجلد mods (Fabric + Fabric API لنفس إصدار ماينكرافت)."));
                return;
            }
            MeteorEvent.syncJoin(handler.player);
        });
    }
}
