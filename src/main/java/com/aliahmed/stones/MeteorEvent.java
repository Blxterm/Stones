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
    private static final int COUNTDOWN = 5 * 20;
    private static final int WAVE_GAP = 30 * 20;
    private static final int TRAVEL = 60;

    private static MeteorEvent current;

    private final MinecraftServer server;
    private final ServerLevel level;
    private final StoneItem stone;
    private final Random rnd = new Random();
    private final int waves;
    private final int meteorsPerPlayer;
    private final int stoneWave;
    private final boolean fake;
    private final List<Meteor> meteors = new ArrayList<>();
    private final int duration;
    private int tick = 0;
    private boolean stoneDone = false;
    private int announceLeft = 0;
    private int nextAnnounce = 0;
    private Component announceText;

    private MeteorEvent(MinecraftServer server, StoneItem stone, int meteorsPerPlayer,
                        int waves, int stoneWave, boolean fake) {
        this.server = server;
        this.level = server.overworld();
        this.stone = stone;
        this.meteorsPerPlayer = meteorsPerPlayer;
        this.waves = waves;
        this.stoneWave = stoneWave;
        this.fake = fake;
        this.duration = COUNTDOWN + (waves - 1) * WAVE_GAP + TRAVEL + 40;
    }

    public static boolean start(MinecraftServer server, StoneItem stone, int meteorsPerPlayer,
                                int waves, int stoneWave) {
        if (current != null) return false;
        current = new MeteorEvent(server, stone, meteorsPerPlayer, waves, stoneWave, false);
        current.begin();
        return true;
    }

    public static boolean startFake(MinecraftServer server, int meteorsPerPlayer, int waves) {
        if (current != null) return false;
        current = new MeteorEvent(server, null, meteorsPerPlayer, waves, -1, true);
        current.begin();
        return true;
    }

    /** Returns the wave the stone falls in, or -1 if the value is invalid. */
    public static int chooseStoneWave(String value, Random random, int waves) {
        String v = value.toLowerCase();
        if (v.equals("random1-3")) {
            return randomBetween(1, Math.min(3, waves), random);
        }
        if (v.equals("random3-6")) {
            return randomBetween(Math.min(3, waves), Math.min(6, waves), random);
        }
        try {
            int n = Integer.parseInt(v);
            return (n >= 1 && n <= waves) ? n : -1;   // exactly the wave you typed, never silently changed
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static int randomBetween(int min, int max, Random random) {
        if (max <= min) return min;
        return min + random.nextInt(max - min + 1);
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

    private void begin() {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendSky(p, true);
        String message = "☄ بدأت زخة النيازك: " + waves + " موجات، " + meteorsPerPlayer + " نيزك لكل لاعب.";
        server.getPlayerList().broadcastSystemMessage(Component.literal(message), false);
    }

    private boolean tick() {
        for (int k = 0; k < waves; k++) {
            int spawnTick = COUNTDOWN + k * WAVE_GAP;
            int left = spawnTick - tick;
            if (left > 0 && left <= COUNTDOWN && left % 20 == 0) {
                server.getPlayerList().broadcastSystemMessage(
                        Component.literal("☄ الموجة " + (k + 1) + " بعد " + (left / 20) + "...")
                                .withStyle(ChatFormatting.AQUA), true);
            }
            if (tick == spawnTick) spawnWave(k + 1);
        }
        meteors.removeIf(Meteor::tick);

        if (announceLeft > 0 && tick >= nextAnnounce) {
            server.getPlayerList().broadcastSystemMessage(announceText, true);
            announceLeft--;
            nextAnnounce = tick + 20;
        }
        tick++;
        return tick >= duration;
    }

    private void finish() {
        meteors.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendSky(p, false);
        server.getPlayerList().broadcastSystemMessage(
                Component.literal("☄ انتهت زخة النيازك."), false);
    }

    private void spawnWave(int waveNumber) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;

        boolean stoneNow = !fake && !stoneDone && waveNumber == stoneWave;
        boolean stoneAssigned = false;

        // The requested count is per player, not a shared total.
        for (ServerPlayer p : players) {
            for (int i = 0; i < meteorsPerPlayer; i++) {
                BlockPos target = pickTarget(p);
                if (target == null && stoneNow && !stoneAssigned) target = pickNear(p);
                if (target == null) continue;
                boolean hasStone = stoneNow && !stoneAssigned;
                meteors.add(new Meteor(target, hasStone));
                if (hasStone) {
                    stoneAssigned = true;
                    stoneDone = true;
                    announceText = Component.literal("☄ نيزك فيه " + stone.displayName + "!  X: " + target.getX()
                            + "  Y: " + target.getY() + "  Z: " + target.getZ()).withStyle(stone.color);
                    announceLeft = 3;
                    nextAnnounce = tick;
                }
            }
        }
    }

    private BlockPos pickNear(ServerPlayer p) {
        int x = p.getBlockX() + 8, z = p.getBlockZ();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return new BlockPos(x, y, z);
    }

    private BlockPos pickTarget(ServerPlayer p) {
        for (int attempt = 0; attempt < 8; attempt++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double d = 18 + rnd.nextDouble() * 32;
            int x = (int) (p.getX() + Math.cos(a) * d);
            int z = (int) (p.getZ() + Math.sin(a) * d);
            BlockPos probe = new BlockPos(x, 64, z);
            if (!level.hasChunkAt(probe)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            return new BlockPos(x, y, z);
        }
        return null;
    }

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
            Vec3 start = end.add(-26 + rnd.nextDouble() * 10, 92, -18 + rnd.nextDouble() * 10);
            this.pos = start;
            this.step = end.subtract(start).scale(1.0 / TRAVEL);

            body.add(Blocks.MAGMA_BLOCK.defaultBlockState());
            body.add(Blocks.OBSIDIAN.defaultBlockState());
            body.add(Blocks.CRYING_OBSIDIAN.defaultBlockState());
            body.add(Blocks.COAL_BLOCK.defaultBlockState());
            if (hasStone) body.add(Blocks.DIAMOND_BLOCK.defaultBlockState());
        }

        boolean tick() {
            pos = pos.add(step);
            age++;

            // Layered fire, smoke, lava and block debris make a rounded meteor with a long trail.
            level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 24, 1.0, 1.0, 1.0, 0.04);
            level.sendParticles(ParticleTypes.LAVA, pos.x, pos.y, pos.z, 8, 0.85, 0.85, 0.85, 0.0);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x - step.x * 3, pos.y - step.y * 3,
                    pos.z - step.z * 3, 12, 0.75, 0.75, 0.75, 0.025);
            for (BlockState st : body) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), pos.x, pos.y, pos.z,
                        14, 0.75, 0.75, 0.75, 0.05);
            }
            if (hasStone) {
                level.sendParticles(stone.dust(2.0f), pos.x, pos.y, pos.z, 30, 1.15, 1.15, 1.15, 0.025);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 6, 0.5, 0.5, 0.5, 0.01);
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
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, gx + 0.5, gy + 1.0, gz + 0.5,
                    1, 0, 0, 0, 0);

            if (hasStone) {
                level.setBlockAndUpdate(c.above(), Blocks.DIAMOND_BLOCK.defaultBlockState());
                level.sendParticles(stone.dust(2.6f), gx + 0.5, gy + 1.3, gz + 0.5,
                        100, 2.3, 0.8, 2.3, 0.08);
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
