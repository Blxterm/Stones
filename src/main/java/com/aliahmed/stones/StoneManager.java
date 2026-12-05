package com.aliahmed.stones;

import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class StoneManager {
    private static final Identifier BLUE_REACH_ID = Identifier.fromNamespaceAndPath(StonesMod.MOD_ID, "blue_reach");
    private static final AttributeModifier BLUE_REACH = new AttributeModifier(BLUE_REACH_ID, 3.0, AttributeModifier.Operation.ADD_VALUE);
    private static final DustParticleOptions RED_MARKER = new DustParticleOptions(0xFF0000, 1.6f);

    // colours cycled by The Master Of stones (the six stones + master pink)
    private static final int[] RAINBOW = {0xFF2020, 0xFFD900, 0x20FF40, 0x3380FF, 0x000000, 0xB020FF, 0xFF36D7};
    private static final int[] NAME_COLORS = {0xFF2020, 0xFFD900, 0x20FF40, 0x3380FF, 0x777777, 0xB020FF, 0xFF36D7};
    private static final Set<UUID> NAME_ON = new HashSet<>();

    public static void tick(MinecraftServer server) {
        masterNames(server);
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
                if (held.contains(ModItems.BLUE) || held.contains(ModItems.MASTER)) {
                    reach.addOrUpdateTransientModifier(BLUE_REACH);
                } else {
                    reach.removeModifier(BLUE_REACH_ID);
                }
            }

            Team curTeam = p.getTeam();
            if (active != null) {
                PlayerTeam team = teamFor(server, active);
                if (curTeam != team) sb.addPlayerToTeam(p.getScoreboardName(), team);
                p.setGlowingTag(true); // vanilla outline is visible through blocks and uses the team colour

                if (p.level() instanceof ServerLevel w) {
                    // carried/held: much fewer particles than on the ground
                    if (active == ModItems.MASTER) {
                        for (int i = 0; i < 3; i++) {
                            int c = RAINBOW[ThreadLocalRandom.current().nextInt(RAINBOW.length)];
                            w.sendParticles(new DustParticleOptions(c, 0.8f), p.getX(), p.getY() + 1.0, p.getZ(), 1, 0.35, 0.7, 0.35, 0.0);
                        }
                    } else {
                        w.sendParticles(active.dust(0.8f), p.getX(), p.getY() + 1.0, p.getZ(), 3, 0.35, 0.7, 0.35, 0.0);
                    }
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
                StoneItem st = (StoneItem) item.getItem().getItem();
                PlayerTeam t = teamFor(server, st);
                if (item.getTeam() != t) sb.addPlayerToTeam(item.getStringUUID(), t); // outline in the stone's colour
                item.setGlowingTag(true);
                groundFx(w, item, st);
            }
        }
    }

    /** Square colour dots rising around the stone + a thin coloured box around its hitbox. */
    private static void groundFx(ServerLevel w, ItemEntity item, StoneItem st) {
        boolean master = st == ModItems.MASTER;
        double x = item.getX(), y = item.getY(), z = item.getZ();

        // dots climb from the floor to ~1.2 blocks, then restart
        double h = 0.1 + ((w.getGameTime() / 5) % 6) * 0.2;
        if (master) {
            for (int c : RAINBOW) w.sendParticles(new DustParticleOptions(c, 0.9f), x, y + h, z, 2, 0.28, 0.12, 0.28, 0.0);
        } else {
            w.sendParticles(st.dust(0.8f), x, y + h, z, 7, 0.28, 0.12, 0.28, 0.0);
            w.sendParticles(st.dust(1.1f), x, y + h + 0.15, z, 4, 0.22, 0.10, 0.22, 0.0);
            w.sendParticles(st.dust(0.6f), x, y + 0.1, z, 4, 0.25, 0.03, 0.25, 0.0);
        }

        // hitbox field: 8 corners + 12 edge midpoints. Master: every point a different colour.
        double r = 0.3, y0 = y - 0.02, y1 = y + 0.58;
        int idx = 0;
        for (int cx = -1; cx <= 1; cx += 2) for (int cy = 0; cy <= 1; cy++) for (int cz = -1; cz <= 1; cz += 2) {
            field(w, st, master, idx++, x + cx * r, cy == 0 ? y0 : y1, z + cz * r);
        }
        for (int a = -1; a <= 1; a += 2) for (int b = 0; b <= 1; b++) {
            double yy = b == 0 ? y0 : y1;
            field(w, st, master, idx++, x + a * r, yy, z);
            field(w, st, master, idx++, x, yy, z + a * r);
            field(w, st, master, idx++, x + a * r, (y0 + y1) / 2, z + (b == 0 ? r : -r));
        }
    }

    private static void field(ServerLevel w, StoneItem st, boolean master, int idx, double px, double py, double pz) {
        int c = master ? RAINBOW[idx % RAINBOW.length] : st.rgb;
        w.sendParticles(new DustParticleOptions(c, 0.9f), px, py, pz, 1, 0, 0, 0, 0.0);
    }

    // team colours are (re)applied once per server start, so teams saved in old worlds get the new colour too
    private static final Set<String> COLOR_SYNCED = new HashSet<>();
    private static MinecraftServer syncedFor;

    private static PlayerTeam teamFor(MinecraftServer server, StoneItem st) {
        if (syncedFor != server) {
            syncedFor = server;
            COLOR_SYNCED.clear();
        }
        ServerScoreboard sb = server.getScoreboard();
        String teamName = "stone_" + st.id;
        PlayerTeam team = sb.getPlayerTeam(teamName);
        if (team == null) team = sb.addPlayerTeam(teamName);
        if (COLOR_SYNCED.add(teamName)) {
            run(server, "team modify " + teamName + " color " + st.color.name().toLowerCase());
        }
        return team;
    }

    private static void run(MinecraftServer server, String cmd) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
    }

    // ---- The Master Of stones: name above the head with every letter in a different colour ----
    private static String tagOf(UUID id) { return "stones_name_" + id; }

    private static String coloredName(String name) {
        StringBuilder sb = new StringBuilder("{text:\"\",extra:[");
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (i > 0) sb.append(',');
            sb.append("{text:\"").append(ch == '"' || ch == '\\' ? "\\" : "").append(ch)
              .append("\",color:\"#").append(String.format("%06X", NAME_COLORS[i % NAME_COLORS.length])).append("\"}");
        }
        return sb.append("]}").toString();
    }

    private static void killName(MinecraftServer server, UUID id) {
        for (ServerLevel w : server.getAllLevels()) {
            server.getCommands().performPrefixedCommand(
                    server.createCommandSourceStack().withSuppressedOutput().withLevel(w),
                    "kill @e[type=minecraft:text_display,tag=" + tagOf(id) + "]");
        }
    }

    private static void masterNames(MinecraftServer server) {
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            online.add(id);
            boolean want = activeStone(p) == ModItems.MASTER;
            boolean on = NAME_ON.contains(id);
            String name = p.getScoreboardName(), tag = tagOf(id);
            if (want) {
                if (!on) {
                    run(server, "team modify stone_" + ModItems.MASTER.id + " nametagVisibility never"); // hide the plain name
                    NAME_ON.add(id);
                }
                run(server, "execute as " + name + " at @s unless entity @e[type=minecraft:text_display,tag=" + tag
                        + "] run summon minecraft:text_display ~ ~2.35 ~ {Tags:[\"" + tag + "\"],text:" + coloredName(name)
                        + ",billboard:\"center\",see_through:1b,background:0,shadow:1b,teleport_duration:2}");
                run(server, "execute as " + name + " at @s as @e[type=minecraft:text_display,tag=" + tag + "] run tp @s ~ ~2.35 ~");
            } else if (on) {
                killName(server, id);
                NAME_ON.remove(id);
            }
        }
        NAME_ON.removeIf(id -> {
            if (online.contains(id)) return false;
            killName(server, id);
            return true;
        });
    }

    /** The stone that decides colour/name/particles: Master first, then the one in hand, then any carried. */
    static StoneItem activeStone(Player p) {
        StoneItem hand = null, first = null;
        if (p.getMainHandItem().getItem() instanceof StoneItem h1) hand = h1;
        else if (p.getOffhandItem().getItem() instanceof StoneItem h2) hand = h2;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof StoneItem c) {
                if (c == ModItems.MASTER) return c;
                if (first == null) first = c;
            }
        }
        return hand != null ? hand : first;
    }

    public static boolean carries(Player p, StoneItem target) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() == target) return true;
        }
        return false;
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
