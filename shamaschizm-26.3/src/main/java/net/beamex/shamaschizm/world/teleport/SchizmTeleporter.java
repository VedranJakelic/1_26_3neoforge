package net.beamex.shamaschizm.world.teleport;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.beamex.shamaschizm.Shamaschizm;
import net.beamex.shamaschizm.registry.ModBlocks;
import net.beamex.shamaschizm.world.PortalLinks;
import net.beamex.shamaschizm.world.Schizm;
import net.beamex.shamaschizm.world.dungeon.SchizmDungeonGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

public final class SchizmTeleporter {
    private static final int SCALE = 8;
    // Weak world keys: failures last for this loaded world only, never enter saves.
    // Shared by players so another player cannot retrigger the same failed plan.
    private static final java.util.Map<ServerLevel, Set<BlockPos>> FAILED_GENERATION = new java.util.WeakHashMap<>();

    private static boolean generationBlocked(ServerLevel target, BlockPos source) {
        return FAILED_GENERATION.getOrDefault(target, Set.of()).contains(source);
    }

    private static void generationFailed(ServerPlayer player, ServerLevel target, BlockPos source) {
        if (FAILED_GENERATION.computeIfAbsent(target, ignored -> new HashSet<>()).add(source.immutable())) {
            Shamaschizm.LOGGER.warn("Dungeon generation stopped for source portal {}. Automatic retries are disabled until the world is reloaded.", source);
            player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                    "No dungeon could fit here. Generation stopped; reload the world to retry."));
        }
    }
    private SchizmTeleporter() {}

    private static BlockPos canonical(ServerLevel level, BlockPos touched) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(touched.immutable()); queue.add(touched.immutable());
        BlockPos first = touched;
        while (!queue.isEmpty() && seen.size() < 512) {
            BlockPos p = queue.remove();
            if (p.compareTo(first) < 0) first = p;
            for (Direction direction : Direction.values()) {
                BlockPos next = p.relative(direction);
                if (level.getBlockState(next).is(ModBlocks.SCHIZM_PORTAL) && seen.add(next)) queue.add(next);
            }
        }
        return first.immutable();
    }

    public static void teleportOverworldToSchizm(ServerPlayer player,BlockPos touched){
        if(net.beamex.shamaschizm.loading.DungeonLoading.active(player))return;
        ServerLevel target=player.level().getServer().getLevel(Schizm.KEY);if(target==null)return;
        BlockPos source=canonical((ServerLevel)player.level(),touched);
        var link=PortalLinks.get(target).source(source);
        if(link!=null){BlockPos safe=safeNear(target,link.doorway());if(safe!=null)move(player,target,safe);return;}
        if(generationBlocked(target,source))return;
        net.beamex.shamaschizm.loading.DungeonLoading.beginAsync(player,()->{
            var session=net.beamex.shamaschizm.loading.DungeonLoading.session(player);
            return net.beamex.shamaschizm.world.dungeon.DungeonPreloader.acquire(target,source).handle((arrival,error)->{
                if(error!=null){generationFailed(player,target,source);throw new java.util.concurrent.CompletionException(error);}
                if(player.isAlive()&&!player.isRemoved()&&player.level().dimension().equals(Level.OVERWORLD)
                        &&session.equals(net.beamex.shamaschizm.loading.DungeonLoading.session(player))){
                    BlockPos safe=safeNear(target,arrival);if(safe!=null)move(player,target,safe);
                }
                return (Void)null;
            });});
    }

    /** Search only the entrance template, preserving the original return-portal preference. */
    public static BlockPos findArrival(ServerLevel target,BlockPos origin,SchizmDungeonGenerator.Prepared prepared){
        var template=prepared.startTemplate();var size=template.getSize();
        for(var portal:template.filterBlocks(origin,new StructurePlaceSettings(),ModBlocks.SCHIZM_PORTAL)){
            BlockPos arrival=safeNear(target,portal.pos());if(arrival!=null)return arrival;
        }
        for(BlockPos p:BlockPos.betweenClosed(origin,origin.offset(size.getX()-1,size.getY()-1,size.getZ()-1)))if(safeTile(target,p))return p.immutable();
        return null;
    }

    public static void teleportSchizmToOverworld(ServerPlayer player, BlockPos touched) {
        ServerLevel schizm = (ServerLevel) player.level();
        ServerLevel target = schizm.getServer().getLevel(Level.OVERWORLD);
        if (target == null) return;
        PortalLinks.Link link = PortalLinks.get(schizm).room(touched, 32);
        BlockPos wanted = link != null ? link.source() : new BlockPos(
                Math.floorDiv(touched.getX(), SCALE), 0, Math.floorDiv(touched.getZ(), SCALE));
        target.getChunkAt(wanted);
        BlockPos safe = link != null ? safeNear(target, wanted) : null;
        if (safe == null) safe = safeNear(target, new BlockPos(wanted.getX(),
                target.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wanted.getX(), wanted.getZ()), wanted.getZ()));
        if (safe != null) move(player, target, safe);
    }

    private static BlockPos safeNear(ServerLevel level, BlockPos center) {
        for (int r = 0; r <= 8; r++) for (int dy = -2; dy <= 2; dy++)
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                BlockPos p = center.offset(dx, dy, dz);
                if (safeTile(level, p)) return p;
            }
        return null;
    }
    private static boolean safeTile(ServerLevel level, BlockPos p) {
        return level.getWorldBorder().isWithinBounds(p) && p.getY() > level.getMinY() && p.getY() + 1 <= level.getMaxY()
                && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                        && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                        && level.getFluidState(p).isEmpty() && level.getFluidState(p.above()).isEmpty()
                        && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                        && !level.getBlockState(p).is(ModBlocks.SCHIZM_PORTAL);
    }
    private static void move(ServerPlayer player, ServerLevel target, BlockPos position) {
        player.setPortalCooldown();
        player.teleportTo(target, position.getX() + 0.5, position.getY(), position.getZ() + 0.5,
                Set.of(), player.getYRot(), player.getXRot(), true);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
    }
}


