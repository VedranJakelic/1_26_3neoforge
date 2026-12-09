package net.beamex.shamaschizm.stylite;

import java.util.ArrayList;
import net.beamex.shamaschizm.stylite.arena.Arena1Zones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A bounded destruction of arena1's 3x3, seven-block pillar, not an explosion. */
public final class StylitePillarCollapse {
    private StylitePillarCollapse() {}
    public static final int HEIGHT = 7;
    public static final double PUSH_RADIUS = 10;

    private static boolean masonry(BlockState s) {
        return s.is(Blocks.STONE_BRICKS) || s.is(Blocks.CHISELED_STONE_BRICKS)
            || s.is(Blocks.CRACKED_STONE_BRICKS) || s.is(Blocks.MOSSY_STONE_BRICKS)
            || s.is(Blocks.STONE_BRICK_WALL) || s.is(Blocks.MOSSY_STONE_BRICK_WALL);
    }

    public static void burst(ServerLevel level, Stylite boss) {
        Vec3 home = boss.arenaOrigin();
        BlockPos top = BlockPos.containing(home.add(0, -.01, 0));
        var zone = Arena1Zones.get(level).at(top);
        var blocks = new ArrayList<BlockPos>();
        // Snapshot first: removing a block must not influence the floor test.
        for (int down = 0; down < HEIGHT; down++) {
            BlockPos center = top.below(down);
            if (!level.hasChunkAt(center.offset(-2, 0, -2)) || !level.hasChunkAt(center.offset(2, 0, 2))) break;
            if (zone != null && !zone.box().isInside(center)) break;
            int surrounding = 0;
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) != 2 && Math.abs(z) != 2) continue;
                BlockPos p = center.offset(x, 0, z);
                if (level.getBlockState(p).isCollisionShapeFullBlock(level, p)) surrounding++;
            }
            // Stop at a broad floor/platform, including shorter replacement pillars.
            if (surrounding >= 8) break;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                BlockPos p = center.offset(x, 0, z);
                if (zone != null && !zone.box().isInside(p)) continue;
                if (masonry(level.getBlockState(p)) && level.getBlockEntity(p) == null) blocks.add(p);
            }
        }
        for (BlockPos p : blocks) {
            BlockState state = level.getBlockState(p);
            if (level.setBlock(p, Blocks.AIR.defaultBlockState(), 3)) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    p.getX() + .5, p.getY() + .5, p.getZ() + .5, 6, .35, .35, .35, .16);
            }
        }
        level.playSound(null, home.x, home.y - 2, home.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3F, .65F);
        level.playSound(null, home.x, home.y - 2, home.z, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 3F, .6F);
        for (var player : level.players()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            if (zone != null && !zone.box().isInside(player.blockPosition())) continue;
            Vec3 delta = player.position().subtract(home);
            double radius = delta.horizontalDistance();
            if (radius > PUSH_RADIUS || delta.y < -HEIGHT - 2 || delta.y > 4) continue;
            // Deterministic outward direction also for a player directly on the pillar.
            Vec3 direction = radius > .01 ? new Vec3(delta.x / radius, 0, delta.z / radius)
                : player.getLookAngle().multiply(1, 0, 1).normalize();
            if (direction.lengthSqr() < .01) direction = new Vec3(1, 0, 0);
            double strength = 1.2 + (1 - radius / PUSH_RADIUS) * 1.2;
            Vec3 old = player.getDeltaMovement();
            player.setDeltaMovement(direction.x * strength, Math.max(old.y, .85), direction.z * strength);
            player.needsSync = true;
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
    }
}
