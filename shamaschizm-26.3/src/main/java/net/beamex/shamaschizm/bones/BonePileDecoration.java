package net.beamex.shamaschizm.bones;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** One bounded decoration pass after room placement; never runs for existing dungeons. */
public final class BonePileDecoration {
    private static final TagKey<Block> GROUND=TagKey.create(Registries.BLOCK,Identifier.fromNamespaceAndPath("shamaschizm","bone_pile_ground"));
    private static final Direction[] DIRECTIONS={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    private BonePileDecoration(){}
    public static int decorate(ServerLevel level,BoundingBox box,Random random,Predicate<BlockPos> owns){
        return decorate(level,box,random,owns,false);
    }
    public static int decorate(ServerLevel level,BoundingBox box,Random random,Predicate<BlockPos> owns,boolean force){
        // Sparse patches at every depth; depth changes their size, not their room frequency.
        if(!force&&random.nextFloat()>=.18F)return 0;
        float depth=Math.clamp((160F-box.minY())/Math.max(1F,160F-level.getMinY()),0F,1F);
        for(int attempt=0;attempt<(force?64:16);attempt++){
            int x=box.minX()+random.nextInt(box.getXSpan()),z=box.minZ()+random.nextInt(box.getZSpan());
            int top=Math.min(box.maxY()-1,box.minY()+511);
            int span=top-box.minY();if(span<=0)return 0;
            // Half of the samples start at the room floor; the rest sample other elevations.
            int offset=attempt<6?0:random.nextInt(span);
            for(int n=0;n<Math.min(span,128);n++){
                BlockPos p=new BlockPos(x,box.minY()+1+(offset+n)%span,z);
                if(!valid(level,p,box,owns))continue;
                int placed=mainPile(level,p,box,random,owns,depth);
                int extra=(random.nextFloat()<depth?1:0)+(random.nextFloat()<depth*.65F?1:0);
                for(int i=0;i<extra;i++)for(int tries=0;tries<8;tries++){
                    BlockPos q=p.offset(random.nextInt(7)-3,0,random.nextInt(7)-3);
                    if(valid(level,q,box,owns)){placed+=mainPile(level,q,box,random,owns,depth);break;}
                }
                return placed;
            }
        }
        return 0;
    }
    private static boolean valid(ServerLevel l,BlockPos p,BoundingBox b,Predicate<BlockPos> owns){
        if(!b.isInside(p)||!l.hasChunkAt(p)||!l.getBlockState(p).isAir())return false;
        var floor=l.getBlockState(p.below());
        // Ownership scans the room layout: only pay that cost for a usable floor.
        return floor.is(GROUND)&&floor.isFaceSturdy(l,p.below(),Direction.UP)&&owns.test(p)
            &&l.getEntitiesOfClass(BonePileEntity.class,new net.minecraft.world.phys.AABB(p),e->!e.isRemoved()).isEmpty();
    }
    static int randomMask(Random r,int count){
        return BonePilePattern.mask(r::nextInt,count);
    }
    private static int mainPile(ServerLevel l,BlockPos p,BoundingBox b,Random r,Predicate<BlockPos> owns,float depth){
        int count=3+r.nextInt(3),mask=randomMask(r,count),total=0;
        if(count>=4){
            int start=r.nextInt(4),placed=0;
            for(int i=0;i<4&&placed<2;i++){
                BlockPos q=p.relative(DIRECTIONS[(start+i)%4]);
                if(valid(l,q,b,owns)){int added=place(l,q,randomMask(r,2),r);placed+=added;total+=added;}
            }
            int missing=(~mask)&63;int bit;do{bit=1<<r.nextInt(6);}while((missing&bit)==0);mask|=bit;
        }
        return total+place(l,p,mask,r);
    }
    private static int place(ServerLevel l,BlockPos p,int mask,Random r){
        var pile=BonePiles.TYPE.create(l,net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        if(pile==null)return 0;
        pile.configure(p,mask,DIRECTIONS[r.nextInt(4)].toYRot());
        if(!l.addFreshEntity(pile))return 0;
        if(mask==63&&r.nextBoolean())
            l.setBlock(p,net.minecraft.world.level.block.Blocks.SKELETON_SKULL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SkullBlock.ROTATION,r.nextInt(16)),2);
        return 1;
    }
}
