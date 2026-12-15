package net.beamex.shamaschizm.providence;

import java.util.*;
import net.beamex.shamaschizm.eclipse.EclipseOrbit;
import net.beamex.shamaschizm.thirdeye.ThirdEyeBlock;
import net.beamex.shamaschizm.eclipse.Eclipses;
import net.beamex.shamaschizm.registry.ModBlocks;
import net.beamex.shamaschizm.world.block.SchizmPortalBlock;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="shamaschizm")
public final class FourthRitual {
    private static final Map<ServerLevel,Map<BlockPos,FourthRitual>> ACTIVE = new IdentityHashMap<>();
    private static final String ORB="shamaschizm:ritual_orb";
    private static final int[][] RIFT={
        {-1,0},{0,0},{1,0}, {-1,1},{0,1},{1,1},
        {-1,2},{0,2},{1,2}, {-1,3},{0,3},{1,3}};
    final BlockPos base;
    final UUID owner;
    final Vec3 center;
    final ServerLevel level;
    Interaction hit;
    int age;
    final Altars.Entry entry;
    private FourthRitual(ServerLevel l,Altars.Entry e) {
        level=l; entry=e; base=e.base(); owner=e.owner(); center=Vec3.atBottomCenterOf(base).add(0,1.85,0);
        age=(int)Math.clamp(l.getGameTime()-e.started(),0L,100L);
    }
    private static Map<BlockPos,FourthRitual> active(ServerLevel level) {
        return ACTIVE.computeIfAbsent(level,l->{
            var map=new HashMap<BlockPos,FourthRitual>();
            for(var e:Altars.get(l).entries) map.put(e.base(),new FourthRitual(l,e));
            return map;
        });
    }
    private boolean ongoing() {
        long time=level.getOverworldClockTime();
        return time>=entry.end()-2*EclipseOrbit.HALF_WINDOW && time<entry.end();
    }
    public static boolean holdsEye(ServerLevel level,BlockPos pos) {
        if(level.dimension()!=Level.OVERWORLD) return false;
        for(var r:active(level).values())
            if(r.ongoing() && pos.getY()==r.base.getY()+3 && Math.abs(pos.getX()-r.base.getX())==2
                    && Math.abs(pos.getZ()-r.base.getZ())==2) return true;
        return false;
    }
    private void eyes(int stage) {
        for(int x:new int[]{-2,2}) for(int z:new int[]{-2,2}) {
            var pos=base.offset(x,3,z);
            if(level.hasChunkAt(pos) && level.getBlockState(pos).getBlock() instanceof ThirdEyeBlock eye)
                eye.ritualStage(level,pos,stage);
        }
    }
    static boolean inSquare(BlockPos b,Entity p) {
        return Math.abs(p.getX()-b.getX()-.5)<=2.5 && Math.abs(p.getZ()-b.getZ()-.5)<=2.5
            && p.getY()>=b.getY()-1 && p.getY()<b.getY()+4;
    }
    static boolean protectedHere(ServerPlayer p) {
        var map=ACTIVE.get(p.level());
        return map!=null && map.values().stream().anyMatch(r->r.ongoing()
            && Math.abs(p.getX()-r.base.getX()-.5)<=3.5 && Math.abs(p.getZ()-r.base.getZ()-.5)<=3.5
            && p.getY()>=r.base.getY()-1 && p.getY()<r.base.getY()+4);
    }
    static void lookForAltar(ServerPlayer p) {
        if (p.tickCount%5!=0 || p.level().dimension()!=Level.OVERWORLD
            || !(Birthright.relic(p.getMainHandItem())||Birthright.relic(p.getOffhandItem()))
            || !Eclipses.active(p.level(),p.blockPosition())) return;
        var level=p.level();
        var map=active(level);
        for (var r:map.values()) if (r.owner.equals(p.getUUID()) || inSquare(r.base,p)) return;
        for(var b:BlockPos.betweenClosed(p.blockPosition().offset(-2,-2,-2),p.blockPosition().offset(2,0,2))) {
            if (!level.getBlockState(b).is(Blocks.LODESTONE) || !inSquare(b,p) || !structure(level,b)) continue;
            if (!Eclipses.active(level,b) || map.containsKey(b)) continue;
            long end=EclipseOrbit.nearest(level.getOverworldClockTime()).peak()+EclipseOrbit.HALF_WINDOW;
            var ritual=new FourthRitual(level,new Altars.Entry(b.immutable(),p.getUUID(),level.getGameTime(),end));
            if (ritual.villagers().size()<7) continue;
            map.put(ritual.base,ritual);
            Altars.get(level).add(ritual.entry);
            ritual.eyes(1);
            return;
        }
    }
    private static boolean structure(ServerLevel l,BlockPos b) {
        if (!l.getBlockState(b).is(Blocks.LODESTONE)) return false;
        Block eye=BuiltInRegistries.BLOCK.getValue(Birthright.id("third_eye_of_providence"));
        if (eye==null || eye==Blocks.AIR) return false;
        int candles=0;
        for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) {
            if (Math.abs(x)==2 && Math.abs(z)==2 && !l.getBlockState(b.offset(x,3,z)).is(eye)) return false;
            var s=l.getBlockState(b.offset(x,0,z));
            if (s.getBlock() instanceof CandleBlock && s.getValue(CandleBlock.LIT)) candles+=s.getValue(CandleBlock.CANDLES);
        }
        return candles>=4 && (space(l,b,true) || space(l,b,false));
    }
    private static BlockPos panel(BlockPos b,int[] cell,boolean alongX) {
        return b.offset(alongX?cell[0]:0,cell[1],alongX?0:cell[0]);
    }
    private static boolean space(ServerLevel l,BlockPos b,boolean x) {
        for(var cell:RIFT) {
            var pos=panel(b,cell,x);
            if (!l.getWorldBorder().isWithinBounds(pos) || l.isOutsideBuildHeight(pos)) return false;
            if (pos.equals(b)) continue;
            var state=l.getBlockState(pos);
            if (!state.isAir() && !(cell[1]==0 && state.getBlock() instanceof CandleBlock)) return false;
        }
        return true;
    }
    private List<Villager> villagers() {
        return level.getEntitiesOfClass(Villager.class,new AABB(base).inflate(250),
            v->v.isAlive() && v.distanceToSqr(Vec3.atCenterOf(base))<=62500);
    }
    private void broadcast(int stage) {
        for (var p:level.players()) if (p.distanceToSqr(center)<=(stage==0 || stage>=100?62500:96*96))
            PacketDistributor.sendToPlayer(p,new Omen(base.asLong(),stage));
    }
    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel l)) return;
        if(l.dimension()!=Level.OVERWORLD) return;
        BloodStorm.get(l).update(l,false);
        var map=active(l);
        for(var it=map.values().iterator();it.hasNext();) {
            var r=it.next();
            if (!r.step()) {r.close();it.remove();}
        }
    }
    private boolean step() {
        if (!ongoing()) return false;
        age++;
        if (age==1 || age%5==0) broadcast(age);
        if (age>=100) BloodStorm.get(level).begin(level,entry.end());
        if (age==20 || age%40==0) eyes(2);
        // Keep the site and timer alive without loading remote chunks or spawning unattended hordes.
        if (age<100 || !level.hasChunkAt(base) || level.players().stream().noneMatch(
                player->player.isAlive() && !player.isSpectator() && player.distanceToSqr(center)<=96*96)) return true;
        if (hit==null || hit.isRemoved()) {
            hit=EntityTypes.INTERACTION.create(level,EntitySpawnReason.TRIGGERED);
            if (hit==null) return true;
            hit.setPos(center.add(0,-.5,0));
            hit.getPersistentData().putBoolean(ORB,true);
            if (!level.addFreshEntity(hit)) {hit=null;return true;}
        }
        if (age%20==0) Horde.spawn(level,base,null,5,true);
        var p=level.getServer().getPlayerList().getPlayer(owner);
        if (p==null || p.level()!=level || !inSquare(base,p)) return true;
        for (var item:level.getEntitiesOfClass(ItemEntity.class,new AABB(center,center).inflate(.75))) {
            if (item.getOwner()!=p || !Birthright.relic(item.getItem()) || item.getBoundingBox().distanceToSqr(center)>.53*.53) continue;
            if (complete(p,item.getItem())) {
                if (item.getItem().isEmpty()) item.discard();
                else item.setItem(item.getItem().copy());
                return false;
            }
        }
        return true;
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof Interaction hit
                && offer(p,hit,p.getItemInHand(e.getHand()))) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void strike(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof Interaction hit
                && offer(p,hit,p.getMainHandItem())) e.setCanceled(true);
    }
    private static boolean offer(ServerPlayer p,Interaction hit,ItemStack stack) {
        var map=ACTIVE.get(p.level());
        if (map==null) return false;
        for (var it=map.values().iterator();it.hasNext();) {
            var r=it.next();
            if (r.hit!=hit || !r.owner.equals(p.getUUID())) continue;
            if (!Birthright.relic(stack)) stack=Birthright.relic(p.getMainHandItem())?p.getMainHandItem():p.getOffhandItem();
            if (!r.complete(p,stack)) return false;
            r.close();it.remove();
            return true;
        }
        return false;
    }
    private boolean complete(ServerPlayer p,ItemStack offering) {
        if (!Birthright.relic(offering) || age<100 || !p.isAlive() || p.isSpectator() || !inSquare(base,p)
                || !ongoing() || !structure(level,base)) return false;
        var villagers=villagers();
        if (villagers.size()<7) return false;
        boolean x=p.getDirection().getAxis()==Direction.Axis.Z;
        if (!space(level,base,x)) x=!x;
        var pane=ModBlocks.SCHIZM_PORTAL.defaultBlockState().setValue(SchizmPortalBlock.AXIS,x?Direction.Axis.X:Direction.Axis.Z);
        for (var cell:RIFT) {
            var pos=panel(base,cell,x);
            if (level.getBlockState(pos).getBlock() instanceof CandleBlock) level.destroyBlock(pos,true);
            level.setBlock(pos,pane,Block.UPDATE_ALL);
        }
        offering.shrink(1);
        Birthright.bless(p);
        Birthright.sync(p);
        for(var v:villagers) glow(v);
        for(var other:level.players()) if (other.isAlive() && other.distanceToSqr(Vec3.atCenterOf(base))<=62500) {
            glow(other);
            if (other!=p) Birthright.curse(other);
        }
        Horde.unleash(level,base,p,villagers);
        level.playSound(null,base,SoundEvents.LIGHTNING_BOLT_THUNDER,SoundSource.WEATHER,10,0.85F);
        level.playSound(null,base,SoundEvents.WITHER_SPAWN,SoundSource.HOSTILE,10,1F);
        return true;
    }
    private static void glow(LivingEntity e) {
        e.addEffect(new MobEffectInstance(MobEffects.GLOWING,6000,0,false,false));
    }
    private void close() {
        Altars.get(level).remove(base);
        eyes(0);
        if (hit!=null) hit.discard();
        broadcast(0);
    }
    @SubscribeEvent public static void stale(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() && e.getEntity() instanceof Interaction i && i.getPersistentData().getBooleanOr(ORB,false))
            e.setCanceled(true);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e) {
        if (e.getLevel() instanceof ServerLevel l) ACTIVE.remove(l);
    }
}
