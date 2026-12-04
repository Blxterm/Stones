package com.aliahmed.stones;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;

import java.util.HashSet;
import java.util.Set;

public class StoneManager {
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

            // infinite effects: added while held, removed when lost
            for (StoneItem s : ModItems.ALL) {
                MobEffectInstance cur = p.getEffect(s.effect);
                if (held.contains(s)) {
                    if (cur == null || !cur.isInfiniteDuration() || cur.getAmplifier() < s.amplifier) {
                        p.addEffect(new MobEffectInstance(s.effect, MobEffectInstance.INFINITE_DURATION, s.amplifier, true, false, true));
                    }
                } else if (cur != null && cur.isInfiniteDuration() && cur.isAmbient() && cur.getAmplifier() == s.amplifier) {
                    p.removeEffect(s.effect);
                }
            }

            StoneItem first = null;
            for (StoneItem s : ModItems.ALL) {
                if (held.contains(s)) { first = s; break; }
            }

            Team curTeam = p.getTeam();
            if (first != null) {
                String teamName = "stone_" + first.id;
                PlayerTeam team = sb.getPlayerTeam(teamName);
                if (team == null) {
                    team = sb.addPlayerTeam(teamName);
                    server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(),
                            "team modify " + teamName + " color " + first.color.name().toLowerCase());
                }
                if (curTeam != team) sb.addPlayerToTeam(p.getScoreboardName(), team);

                if (p.level() instanceof ServerLevel w) {
                    w.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.0, p.getZ(), 8, 0.45, 0.8, 0.45, 0.0);
                    w.sendParticles(RED_MARKER, p.getX(), p.getY() + p.getBbHeight() + 0.7, p.getZ(), 3, 0.05, 0.1, 0.05, 0.0);
                }
            } else if (curTeam instanceof PlayerTeam t && t.getName().startsWith("stone_")) {
                sb.removePlayerFromTeam(p.getScoreboardName(), t);
            }
        }

        // dropped stones on the ground emit particles in their colour
        for (ServerLevel w : server.getAllLevels()) {
            for (ItemEntity item : w.getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> e.getItem().getItem() instanceof StoneItem && e.onGround())) {
                StoneItem s = (StoneItem) item.getItem().getItem();
                w.sendParticles(s.dust(1.4f), item.getX(), item.getY() + 0.4, item.getZ(), 6, 0.25, 0.3, 0.25, 0.0);
            }
        }
    }
}
