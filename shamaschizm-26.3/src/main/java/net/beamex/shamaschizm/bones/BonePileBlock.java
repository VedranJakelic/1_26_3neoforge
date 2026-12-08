package net.beamex.shamaschizm.bones;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

public final class BonePileBlock extends Block {
    public static final IntegerProperty LAYERS=IntegerProperty.create("layers",1,63);
    public static final BooleanProperty SKULL=BooleanProperty.create("skull");
    public static final EnumProperty<Direction> FACING=BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape OUTLINE=Block.box(0,0,0,16,1,16);
    public BonePileBlock(Properties p){
        super(p.noCollision().noOcclusion().replaceable().instabreak());
        registerDefaultState(stateDefinition.any().setValue(LAYERS,7).setValue(SKULL,false).setValue(FACING,Direction.NORTH));
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity placer,net.minecraft.world.item.ItemStack stack){
        super.setPlacedBy(level,pos,state,placer,stack);
        if(level instanceof net.minecraft.server.level.ServerLevel server){
            var pile=BonePiles.TYPE.create(server,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            if(pile!=null){pile.configure(pos,state.getValue(LAYERS),state.getValue(FACING).toYRot());
                if(server.addFreshEntity(pile))server.setBlock(pos,Blocks.AIR.defaultBlockState(),3);}
        }
    }
    @Override protected void affectNeighborsAfterRemoval(BlockState old,net.minecraft.server.level.ServerLevel level,BlockPos pos,boolean piston){
        super.affectNeighborsAfterRemoval(old,level,pos,piston);
        // Migrate legacy block piles when a skull or another block replaces them.
        var replacement=level.getBlockState(pos);
        if(!replacement.isAir()&&!replacement.is(this)&&level.getEntitiesOfClass(BonePileEntity.class,new net.minecraft.world.phys.AABB(pos)).isEmpty()){
            var pile=BonePiles.TYPE.create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            if(pile!=null){pile.configure(pos,old.getValue(LAYERS),old.getValue(FACING).toYRot());level.addFreshEntity(pile);}
        }
    }
    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context){
        var random=context.getLevel().getRandom();
        int mask=BonePilePattern.mask(random::nextInt,3+random.nextInt(3));
        Direction[] directions={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
        return defaultBlockState().setValue(LAYERS,mask).setValue(FACING,directions[random.nextInt(4)]).setValue(SKULL,false);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(LAYERS,SKULL,FACING);}
    @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return OUTLINE;}
    @Override protected BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override protected BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACING)));}
}
