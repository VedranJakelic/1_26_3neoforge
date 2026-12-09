package net.beamex.shamaschizm.world.dungeon;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;

/** Server-thread cache. Keep original coordinates, palette IDs, order, and entity anchors. */
final class TemplateSlices {
    private static final Map<StructureTemplate,Map<Rotation,Index>> CACHE=new LinkedHashMap<>(16,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<StructureTemplate,Map<Rotation,Index>> entry){return size()>32;}
    };
    private record Index(BoundingBox bounds,int nx,int ny,CompoundTag header,ListTag[] blocks,ListTag[] entities,StructureTemplate[] loaded) {}
    private static final Map<StructureTemplate,String> SNAPSHOTS=new WeakHashMap<>();
    static void clear(){CACHE.clear();SNAPSHOTS.clear();}
    static String snapshot(StructureTemplate template){
        return SNAPSHOTS.computeIfAbsent(template,t->{
            try{
                var bytes=new java.io.ByteArrayOutputStream();
                try(var gzip=new java.util.zip.GZIPOutputStream(bytes){{def.setLevel(java.util.zip.Deflater.BEST_SPEED);}};
                    var out=new java.io.DataOutputStream(gzip)){NbtIo.write(t.save(new CompoundTag()),out);}
                return Base64.getEncoder().encodeToString(bytes.toByteArray());
            }catch(java.io.IOException ex){throw new IllegalStateException("Cannot snapshot room",ex);}
        });
    }
    static StructureTemplate slice(ServerLevel level,StructureTemplate original,Rotation rotation,BlockPos origin,BoundingBox clip){
        Index index=CACHE.computeIfAbsent(original,t->new EnumMap<>(Rotation.class)).computeIfAbsent(rotation,r->index(original,r));
        int x=(clip.minX()-origin.getX()-index.bounds.minX())/16;
        int y=(clip.minY()-origin.getY()-index.bounds.minY())/16;
        int z=(clip.minZ()-origin.getZ()-index.bounds.minZ())/16;
        int i=x+index.nx*(y+index.ny*z);
        if(index.loaded[i]!=null)return index.loaded[i];
        if(index.blocks[i].isEmpty()&&index.entities[i].isEmpty())return null;
        if(index.loaded[i]==null){
            CompoundTag tag=new CompoundTag();index.header.forEach(tag::put);
            tag.put("blocks",index.blocks[i]);tag.put("entities",index.entities[i]);
            var template=new StructureTemplate();template.load(level.registryAccess().lookupOrThrow(Registries.BLOCK),tag);
            index.loaded[i]=template;
            index.blocks[i].clear();index.entities[i].clear();
        }
        return index.loaded[i];
    }
    private static Index index(StructureTemplate template,Rotation rotation){
        var bounds=template.getBoundingBox(new StructurePlaceSettings().setRotation(rotation),BlockPos.ZERO);
        int nx=(bounds.getXSpan()+15)/16,ny=(bounds.getYSpan()+15)/16,nz=(bounds.getZSpan()+15)/16,n=nx*ny*nz;
        var blocks=new ListTag[n];var entities=new ListTag[n];for(int i=0;i<n;i++){blocks[i]=new ListTag();entities[i]=new ListTag();}
        var nbt=template.save(new CompoundTag());
        distribute(nbt.getListOrEmpty("blocks"),"pos",rotation,bounds,nx,ny,blocks);
        distribute(nbt.getListOrEmpty("entities"),"blockPos",rotation,bounds,nx,ny,entities);
        nbt.remove("blocks");nbt.remove("entities");
        return new Index(bounds,nx,ny,nbt,blocks,entities,new StructureTemplate[n]);
    }
    private static void distribute(ListTag source,String key,Rotation rotation,BoundingBox bounds,int nx,int ny,ListTag[] target){
        for(int i=0;i<source.size();i++){
            var value=source.getCompoundOrEmpty(i);var pos=value.getListOrEmpty(key);
            var p=StructureTemplate.transform(new BlockPos(pos.getIntOr(0,0),pos.getIntOr(1,0),pos.getIntOr(2,0)),Mirror.NONE,rotation,BlockPos.ZERO);
            // Vanilla clipping excludes anchors outside the template bounds too.
            if(!bounds.isInside(p))continue;
            int x=(p.getX()-bounds.minX())/16,y=(p.getY()-bounds.minY())/16,z=(p.getZ()-bounds.minZ())/16;
            target[x+nx*(y+ny*z)].add(value);
        }
    }
}
