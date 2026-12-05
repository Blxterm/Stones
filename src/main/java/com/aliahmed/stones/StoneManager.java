package com.aliahmed.stones;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class StoneManager {
    private static final Identifier BLUE_REACH_ID = Identifier.fromNamespaceAndPath(StonesMod.MOD_ID, "blue_reach");
    private static final AttributeModifier BLUE_REACH = new AttributeModifier(BLUE_REACH_ID, 3.0, AttributeModifier.Operation.ADD_VALUE);
    private static final DustParticleOptions RED_MARKER = new DustParticleOptions(0xFF0000, 1.6f);

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 5 != 0) return;
        ServerScoreboard sb = server.getScoreboard();

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Set<StoneItem> held = new HashSet<>();
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i);
                if (st.getItem() instanceof StoneItem s) held.add(s);
            }

            Map<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>, Integer> desired = new HashMap<>();
            for (StoneItem s : ModItems.ALL) {
                if (!held.contains(s)) continue;
                if (s != ModItems.PURPLE) {
                    desired.merge(s.effect, s.amplifier, Math::max);
                }
                if (s == ModItems.MASTER) {
                    desired.merge(net.minecraft.world.effect.MobEffects.REGENERATION, 0, Math::max);
                    desired.merge(net.minecraft.world.effect.MobEffects.STRENGTH, 2, Math::max);
                }
                if (s == ModItems.MASTER) {
                    for (StoneItem other : ModItems.ALL) {
                        if (other != ModItems.MASTER && other != ModItems.PURPLE) {
                            desired.merge(other.effect, other.amplifier, Math::max);
                        }
                    }
                }
            }

            for (Map.Entry<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>, Integer> e : desired.entrySet()) {
                give(p, e.getKey(), e.getValue());
            }
            Set<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> managed = new HashSet<>();
            for (StoneItem s : ModItems.ALL) managed.add(s.effect);
            managed.add(net.minecraft.world.effect.MobEffects.REGENERATION);
            managed.add(net.minecraft.world.effect.MobEffects.STRENGTH);
            for (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect : managed) {
                if (!desired.containsKey(effect)) removeAnyOurInfinite(p, effect);
            }

            StoneItem active = activeStone(p);
            AttributeInstance reach = p.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
            if (reach != null) {
                if (active == ModItems.BLUE || active == ModItems.MASTER) {
                    reach.addOrUpdateTransientModifier(BLUE_REACH);
                } else {
                    reach.removeModifier(BLUE_REACH_ID);
                }
            }

            Team curTeam = p.getTeam();
            if (active != null) {
                String teamName = "stone_" + active.id;
                PlayerTeam team = sb.getPlayerTeam(teamName);
                if (team == null) {
                    team = sb.addPlayerTeam(teamName);
                    server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(),
                            "team modify " + teamName + " color " + active.color.name().toLowerCase());
                }
                if (curTeam != team) sb.addPlayerToTeam(p.getScoreboardName(), team);
                p.setGlowingTag(true); // vanilla outline is visible through blocks and uses the team colour

                if (p.level() instanceof ServerLevel w) {
                    w.sendParticles(active.dust(1.25f), p.getX(), p.getY() + 1.0, p.getZ(), 8, 0.35, 0.7, 0.35, 0.01);
                    w.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0, p.getZ(), 2, 0.2, 0.45, 0.2, 0.01);
                    w.sendParticles(RED_MARKER, p.getX(), p.getY() + p.getBbHeight() + 0.7, p.getZ(), 2, 0.05, 0.1, 0.05, 0.0);
                }
            } else {
                p.setGlowingTag(false);
                if (curTeam instanceof PlayerTeam t && t.getName().startsWith("stone_")) {
                    sb.removePlayerFromTeam(p.getScoreboardName(), t);
                }
            }
        }

        for (ServerLevel w : server.getAllLevels()) {
            for (ItemEntity item : w.getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> e.getItem().getItem() instanceof StoneItem && e.onGround())) {
                StoneItem s = (StoneItem) item.getItem().getItem();
                ColorParticleOption glow = ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000 | s.rgb);
                double x = item.getX(), y = item.getY(), z = item.getZ();
                // rising cloud of pixel particles in the stone's colour (like the totem burst), column from the floor up
                w.sendParticles(glow, x, y + 0.15, z, 10, 0.30, 0.10, 0.30, 0.0);
                w.sendParticles(glow, x, y + 0.55, z, 10, 0.25, 0.25, 0.25, 0.0);
                w.sendParticles(glow, x, y + 1.00, z, 6, 0.18, 0.30, 0.18, 0.0);
                w.sendParticles(s.dust(1.2f), x, y + 0.60, z, 4, 0.20, 0.40, 0.20, 0.0);
            }
        }
    }

    private static StoneItem activeStone(ServerPlayer p) {
        if (p.getMainHandItem().getItem() instanceof StoneItem s) return s;
        if (p.getOffhandItem().getItem() instanceof StoneItem s) return s;
        return null;
    }

    private static void give(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int amp) {
        MobEffectInstance cur = p.getEffect(effect);
        if (cur == null || !cur.isInfiniteDuration() || cur.getAmplifier() < amp) {
            p.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, amp, true, false, true));
        }
    }

    private static void removeAnyOurInfinite(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        MobEffectInstance cur = p.getEffect(effect);
        if (cur != null && cur.isInfiniteDuration() && cur.isAmbient()) p.removeEffect(effect);
    }
}
