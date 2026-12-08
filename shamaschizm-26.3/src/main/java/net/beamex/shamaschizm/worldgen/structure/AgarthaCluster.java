package net.beamex.shamaschizm.worldgen.structure;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Satellites are ordinary saved structure pieces of the successful Agartha start. */
public final class AgarthaCluster {
    private AgarthaCluster(){}
    private static final String[] TYPES={"pillar1","pillar2","pillar3","ruin1","ruin2","henge01","mudhut",
        "rock1","tree1","tree2","pond01","pond02","pond03","pond04","pond05","pond06","pond07"};
    private static final long SALT=0x414741525448414CL;
    public static Optional<Structure.GenerationStub> decorate(Structure.GenerationContext context,Optional<Structure.GenerationStub> original){
        return original.map(start->new Structure.GenerationStub(start.position(),builder->{
            List<StructurePiece> central=start.getPiecesBuilder().build().pieces();
            central.forEach(builder::addPiece);
            if(central.isEmpty())return;
            var occupied=new ArrayList<BoundingBox>();central.forEach(p->occupied.add(p.getBoundingBox()));
            RandomSource random=RandomSource.create(context.seed()^context.chunkPos().pack()^SALT);
            var offsets=new ArrayList<int[]>();
            for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
                int distance=x*x+z*z;if(distance>=9&&distance<=36)offsets.add(new int[]{x,z});
            }
            for(int i=offsets.size()-1;i>0;i--){int j=random.nextInt(i+1);var a=offsets.get(i);offsets.set(i,offsets.get(j));offsets.set(j,a);}
            int target=8+random.nextInt(5),added=0,attempts=0;
            Map<String,Integer> counts=new HashMap<>();
            var structures=context.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            for(var offset:offsets){
                if(added>=target||attempts++>=48)break;
                String name=TYPES[random.nextInt(TYPES.length)];
                if(counts.getOrDefault(name,0)>=2)continue;
                var key=ResourceKey.create(Registries.STRUCTURE,Identifier.fromNamespaceAndPath("shamaschizm",name));
                var holder=structures.get(key).orElse(null);if(holder==null)continue;
                Structure structure=holder.value();
                // Only the original terrain-filtered satellite type is allowed. Never
                // recurse into Agartha, another custom structure, or a datapack replacement.
                if(!(structure instanceof PondStructure pond)||pond.isAgartha())continue;
                ChunkPos chunk=new ChunkPos(context.chunkPos().x()+offset[0],context.chunkPos().z()+offset[1]);
                var child=new Structure.GenerationContext(context.registryAccess(),context.chunkGenerator(),context.biomeSource(),
                    context.climateSampler(),context.randomState(),context.structureTemplateManager(),context.seed(),chunk,
                    context.heightAccessor(),biome->structure.biomes().contains(biome));
                // This retains biome validation as well as PondStructure's water/slope checks.
                var candidate=structure.findValidGenerationPoint(child);if(candidate.isEmpty())continue;
                List<StructurePiece> pieces=candidate.get().getPiecesBuilder().build().pieces();if(pieces.isEmpty())continue;
                boolean fits=true;
                int cx=context.chunkPos().getMiddleBlockX(),cz=context.chunkPos().getMiddleBlockZ();
                for(var piece:pieces){
                    BoundingBox box=piece.getBoundingBox();
                    // Stay inside vanilla's +/-8-chunk structure-reference window.
                    if(!AgarthaClusterBounds.within(cx,cz,box.minX(),box.minZ(),box.maxX(),box.maxZ())){fits=false;break;}
                    for(var old:occupied)if(AgarthaClusterBounds.overlaps(box.minX(),box.minZ(),box.maxX(),box.maxZ(),old.minX(),old.minZ(),old.maxX(),old.maxZ())){fits=false;break;}
                    if(!fits)break;
                }
                if(!fits)continue;
                for(var piece:pieces){builder.addPiece(piece);occupied.add(piece.getBoundingBox());}
                counts.merge(name,1,Integer::sum);added++;
            }
        }));
    }
}
