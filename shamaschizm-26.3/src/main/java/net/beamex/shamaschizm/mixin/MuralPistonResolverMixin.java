package net.beamex.shamaschizm.mixin;

import java.util.HashSet;
import java.util.List;
import net.beamex.shamaschizm.block.CuneiformBlock;
import net.beamex.shamaschizm.stonewalls.StoneMuralBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Expand complete murals through vanilla's bounded piston planner, before any world writes. */
@Mixin(PistonStructureResolver.class)
public abstract class MuralPistonResolverMixin {
    @Shadow @Final private Level level;
    @Shadow @Final private Direction pushDirection;
    @Shadow @Final private BlockPos pistonPos;
    @Shadow @Final private List<BlockPos> toPush;
    @Shadow private boolean addBlockLine(BlockPos pos,Direction direction){throw new AssertionError();}
    @Shadow private boolean addBranchingBlocks(BlockPos pos){throw new AssertionError();}
    @Shadow private static boolean isSticky(BlockState state){throw new AssertionError();}

    @Inject(method="resolve",at=@At("RETURN"),cancellable=true)
    private void shamaschizm$wholeMural(CallbackInfoReturnable<Boolean> ci){
        if(!ci.getReturnValue())return;
        var checked=new HashSet<BlockPos>();
        // addBlockLine may reorder the list: scan snapshots rather than relying on indices.
        while(true){
            boolean progress=false;
            for(BlockPos pos:List.copyOf(toPush)){
                if(!checked.add(pos))continue;
                progress=true;
                BlockState state=level.getBlockState(pos);
                boolean cuneiform=state.getBlock() instanceof CuneiformBlock;
                boolean mural=state.getBlock() instanceof StoneMuralBlock;
                if(cuneiform||mural){
                    var column=cuneiform?CuneiformBlock.COLUMN:StoneMuralBlock.COLUMN;
                    var row=cuneiform?CuneiformBlock.ROW:StoneMuralBlock.ROW;
                    Direction facing=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                    Direction across=cuneiform?facing.getClockWise():facing.getCounterClockWise();
                    BlockPos base=pos.relative(across,1-state.getValue(column)).below(state.getValue(row));
                    for(int r=0;r<3;r++)for(int c=0;c<3;c++){
                        BlockPos part=base.relative(across,c-1).above(r);
                        BlockState expected=state.setValue(column,c).setValue(row,r);
                        // addBlockLine treats an immovable side branch as optional; mural parts are mandatory.
                        if(!level.hasChunkAt(part) || !level.getBlockState(part).equals(expected)
                                || part.equals(pistonPos)
                                || !PistonBaseBlock.isPushable(expected,level,part,pushDirection,false,pushDirection)
                                || !addBlockLine(part,pushDirection) || !toPush.contains(part)){
                            ci.setReturnValue(false);return;
                        }
                    }
                }
                // Also resolve slime/honey discovered in front of the added mural parts.
                if(isSticky(state)&&!addBranchingBlocks(pos)){ci.setReturnValue(false);return;}
            }
            if(!progress)return;
        }
    }
}
