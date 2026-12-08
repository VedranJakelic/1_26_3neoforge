package net.beamex.shamaschizm.glistening;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
/** Save compatibility only: old invisible light sources remove themselves. */
public final class GlisteningLightBlock extends LightBlock {
    public GlisteningLightBlock(Properties p){super(p);registerDefaultState(defaultBlockState().setValue(LEVEL,0));}
    public static void illuminate(ServerLevel level,GlisteningOne one){} // Legacy callers must not place new lights.
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult h){return InteractionResult.PASS;}
    @Override protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean piston){super.onPlace(s,l,p,old,piston);if(!l.isClientSide())l.scheduleTick(p,this,1);}
    @Override protected void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){
        l.setBlock(p,s.getValue(WATERLOGGED)?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
    }
}
