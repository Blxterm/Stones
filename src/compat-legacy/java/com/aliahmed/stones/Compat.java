package com.aliahmed.stones;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;

import java.util.function.Predicate;

/** Minecraft 1.21.3 - 1.21.10: ResourceLocation + int permission levels. */
public final class Compat {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(StonesMod.MOD_ID, path);
    }

    private static final ResourceLocation REACH_ID = id("blue_reach");

    private Compat() { }

    public static ResourceKey<Item> itemKey(String path) {
        return ResourceKey.create(Registries.ITEM, id(path));
    }

    public static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String path) {
        return new CustomPacketPayload.Type<>(id(path));
    }

    public static AttributeModifier reachModifier(double amount) {
        return new AttributeModifier(REACH_ID, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    public static void removeReach(AttributeInstance inst) {
        inst.removeModifier(REACH_ID);
    }

    /** Who may see/use the op-only commands. */
    public static Predicate<CommandSourceStack> gamemaster() {
        return src -> src.hasPermission(2);
    }
}
