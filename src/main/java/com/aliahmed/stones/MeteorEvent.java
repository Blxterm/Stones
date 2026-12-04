package com.aliahmed.stones;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MeteorEvent {
    static final int WAVES = 6;                 // 6 waves
    static final int METEORS_PER_WAVE = 15;     // 15 meteors in every wave
    static final int COUNTDOWN = 5 * 20;        // 5-second countdown before each wave
    static final int WAVE_GAP = 30 * 20;        // 30 seconds between one wave and the next
    static final int TRAVEL = 60;               // ticks a meteor takes to fall
    static final int DURATION = COUNTDOWN + (WAVES - 1) * WAVE_GAP + TRAVEL + 40;

    private static MeteorEvent current;

    private final MinecraftServer server;
    private final ServerLevel level;
    private final StoneItem stone;
    private final Random rnd = new Random();
    private final int stoneWave;
    private final List<Meteor> meteors = new ArrayList<>();
    private int tick = 0;
    private boolean stoneDone = false;
    private int announceLeft = 0;
    private int nextAnnounce = 0;
    private Component announceText;

    private MeteorEvent(MinecraftServer server, StoneItem stone) {
        this.server = server;
        this.level = server.overworld();
        this.stone = stone;
        this.stoneWave = rnd.nextBoolean() ? 4 : 6;
    }

    // ---------- static API ----------
    public static boolean start(MinecraftServer server, StoneItem stone) {
        if (current != null) return false;
        current = new MeteorEvent(server, stone);
        current.begin();
        return true;
    }

    public static void tickCurrent() {
        if (current != null && current.tick()) {
            current.finish();
            current = null;
        }
    }

    public static void syncJoin(ServerPlayer p) {
        if (current != null) sendSky(p, true);
    }

    static void sendSky(ServerPlayer p, boolean on) {
        if (ServerPlayNetworking.canSend(p, SkyPayload.TYPE)) {
            ServerPlayNetworking.send(p, new SkyPayload(on));
        }
    }

    // ---------- lifecycle ----------
    private void begin() {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendSky(p, true);
        server.getPlayerList().broadcastSystemMessage(Component.literal("☄ بدأت زخة النيازك!"), false);
    }

    private boolean tick() {
        for (int k = 0; k < WAVES; k++) {
            int spawnTick = COUNTDOWN + k * WAVE_GAP;
            int left = spawnTick - tick;
            if (left > 0 && left <= COUNTDOWN && left % 20 == 0) {
                server.getPlayerList().broadcastSystemMessage(
                        Component.literal("☄ الوجبة " + (k + 1) + " بعد " + (left / 20) + "...")
                                .withStyle(ChatFormatting.AQUA), true);
            }
            if (tick == spawnTick) spawnWave(k + 1);
        }
        meteors.removeIf(Meteor::tick);

        if (announceLeft > 0 && tick >= nextAnnounce) {
            server.getPlayerList().broadcastSystemMessage(announceText, true); // action bar
            announceLeft--;
            nextAnnounce = tick + 20; // 1 second apart
        }
        tick++;
        return tick >= DURATION;
    }

    private void finish() {
        meteors.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendSky(p, false);
        server.getPlayerList().broadcastSystemMessage(Component.literal("☄ انتهت زخة النيازك."), false);
    }

    // ---------- waves ----------
    private void spawnWave(int n) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;

        int count = METEORS_PER_WAVE;
        boolean stoneNow = !stoneDone && n >= stoneWave;
        int stoneIdx = stoneNow ? rnd.nextInt(count) : -1;

        for (int i = 0; i < count; i++) {
            ServerPlayer p = players.get(rnd.nextInt(players.size()));
            BlockPos target = pickTarget(p);
            if (target == null) continue;
            boolean hasStone = (i == stoneIdx);
            meteors.add(new Meteor(target, hasStone));
            if (hasStone) {
                stoneDone = true;
                announceText = Component.literal("☄ نيزك فيه " + stone.displayName + "!  X: " + target.getX()
                        + "  Y: " + target.getY() + "  Z: " + target.getZ()).withStyle(stone.color);
                announceLeft = 3;
                nextAnnounce = tick;
            }
        }
    }

    private BlockPos pickTarget(ServerPlayer p) {
        for (int attempt = 0; attempt < 6; attempt++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double d = 25 + rnd.nextDouble() * 35;
            int x = (int) (p.getX() + Math.cos(a) * d);
            int z = (int) (p.getZ() + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            return new BlockPos(x, y, z);
        }
        return null;
    }

    // ---------- meteor (drawn with particles) ----------
    private class Meteor {
        private Vec3 pos;
        private final Vec3 step;
        private final BlockPos target;
        private final boolean hasStone;
        private final List<BlockState> body = new ArrayList<>();
        private int age = 0;

        Meteor(BlockPos target, boolean hasStone) {
            this.target = target;
            this.hasStone = hasStone;
            Vec3 end = Vec3.atBottomCenterOf(target);
            Vec3 start = end.add(-28, 90, -16);
            this.pos = start;
            this.step = end.subtract(start).scale(1.0 / TRAVEL);

            body.add(Blocks.MAGMA_BLOCK.defaultBlockState());
            body.add(Blocks.OBSIDIAN.defaultBlockState());
            body.add(Blocks.CRYING_OBSIDIAN.defaultBlockState());
            body.add(Blocks.COAL_BLOCK.defaultBlockState());
            if (hasStone) body.add(Blocks.DIAMOND_BLOCK.defaultBlockState());
        }

        /** returns true when the meteor is finished */
        boolean tick() {
            pos = pos.add(step);
            age++;

            level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 20, 1.0, 1.0, 1.0, 0.03);
            level.sendParticles(ParticleTypes.LAVA, pos.x, pos.y, pos.z, 6, 0.8, 0.8, 0.8, 0.0);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 8, 0.7, 0.7, 0.7, 0.02);
            for (BlockState st : body) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), pos.x, pos.y, pos.z, 12, 0.7, 0.7, 0.7, 0.05);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK_MARKER, st),
                        pos.x + (rnd.nextDouble() - 0.5) * 1.5, pos.y + (rnd.nextDouble() - 0.5) * 1.5,
                        pos.z + (rnd.nextDouble() - 0.5) * 1.5, 1, 0, 0, 0, 0.0);
            }
            // The special meteor carries the same colored stone dust as a stone item on the ground.
            if (hasStone) {
                level.sendParticles(stone.dust(1.8f), pos.x, pos.y, pos.z, 24, 1.1, 1.1, 1.1, 0.02);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 5, 0.45, 0.45, 0.45, 0.01);
            }

            if (age >= TRAVEL) {
                land();
                return true;
            }
            return false;
        }

        private void land() {
            int gx = target.getX(), gz = target.getZ();
            int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz);
            BlockPos c = new BlockPos(gx, gy, gz);

            level.explode(null, gx + 0.5, gy + 0.5, gz + 0.5, 4.0f, Level.ExplosionInteraction.NONE);

            level.setBlockAndUpdate(c, Blocks.MAGMA_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(c.east(), Blocks.OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(c.west(), Blocks.CRYING_OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(c.north(), Blocks.OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(c.south(), Blocks.CRYING_OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(c.east().north(), Blocks.COAL_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(c.west().south(), Blocks.COAL_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(c.east().above(), Blocks.FIRE.defaultBlockState());
            level.setBlockAndUpdate(c.north().above(), Blocks.FIRE.defaultBlockState());

            if (hasStone) {
                level.setBlockAndUpdate(c.above(), Blocks.DIAMOND_BLOCK.defaultBlockState());
                // Colored impact ring and burst matching the stone's ground particle effect.
                level.sendParticles(stone.dust(2.4f), gx + 0.5, gy + 1.3, gz + 0.5, 80, 2.2, 0.7, 2.2, 0.08);
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, gx + 0.5, gy + 1.0, gz + 0.5, 1, 0, 0, 0, 0);
                ItemEntity item = new ItemEntity(level, gx + 0.5, gy + 2.6, gz + 0.5, new ItemStack(stone));
                item.setDeltaMovement(Vec3.ZERO);
                item.setGlowingTag(true);
                item.setUnlimitedLifetime();
                level.addFreshEntity(item);
            } else {
                level.setBlockAndUpdate(c.above(), Blocks.FIRE.defaultBlockState());
            }
        }
    }
}
