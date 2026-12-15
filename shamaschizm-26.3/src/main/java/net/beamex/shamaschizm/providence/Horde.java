package net.beamex.shamaschizm.providence;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;

import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid="shamaschizm")
public final class Horde {
    private static final String EXEMPT="shamaschizm:rite_owner", END="shamaschizm:hunt_until";

    static void spawn(ServerLevel l,BlockPos b,ServerPlayer target,int count,boolean altar) {
        if (l.getDifficulty()==Difficulty.PEACEFUL || !l.getGameRules().get(GameRules.SPAWN_MOBS)) return;
        var random=l.getRandom();
        if (altar) count=Math.min(count,70-l.getEntitiesOfClass(Mob.class,new AABB(b).inflate(48,20,48),
                m->m instanceof Enemy && m.isAlive()).size());
        double start=random.nextDouble()*2*Math.PI;
        for(int i=0;i<count;i++) for(int attempt=0;attempt<5;attempt++) {
            double theta=start+2*Math.PI*(i+random.nextDouble()*.65)/count;
            int radius=altar?9+random.nextInt(24):4+random.nextInt(6);
            BlockPos column=b.offset((int)Math.round(radius*Math.cos(theta)),0,(int)Math.round(radius*Math.sin(theta)));
            if (!l.hasChunkAt(column) || !l.getWorldBorder().isWithinBounds(column)) continue;
            BlockPos pos=null;
            for(int j=0;j<=16;j++) {
                BlockPos at=column.above((j%2==0?1:-1)*((j+1)/2));
                if (l.isOutsideBuildHeight(at) || !l.getBlockState(at.below()).isFaceSturdy(l,at.below(),net.minecraft.core.Direction.UP)
                        || !l.getBlockState(at).isAir() || !l.getBlockState(at.above()).isAir()) continue;
                pos=at;break;
            }
            if (pos==null || l.hasNearbyAlivePlayer(pos.getX()+.5,pos.getY(),pos.getZ()+.5,2)) continue;
            var type=switch(random.nextInt(9)) {
                case 0 -> EntityTypes.WITHER_SKELETON;
                case 1,2,3,4 -> EntityTypes.SKELETON;
                default -> EntityTypes.ZOMBIE;
            };
            Mob m=type.create(l,EntitySpawnReason.EVENT);
            if (m==null) continue;
            m.setPos(Vec3.atBottomCenterOf(pos));
            if (!l.noCollision(m) || !l.isUnobstructed(m)) continue;
            m.finalizeSpawn(l,l.getCurrentDifficultyAt(pos),EntitySpawnReason.EVENT,null);
            // Reuse the dungeon's post-finalization armor and frontliner loadouts.
            if (type==EntityTypes.ZOMBIE && random.nextInt(4)==0)
                m.getPersistentData().putInt("ShamaschizmAncientLoadout",1+random.nextInt(2));
            else m.getPersistentData().putFloat("ShamaschizmEquipmentDepth",1F);
            if (!l.addFreshEntity(m)) continue;
            if (target!=null && !target.isCreative()) m.setTarget(target);
            else if (altar) m.getNavigation().moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,1.1);
            break;
        }
    }

    static void unleash(ServerLevel l,BlockPos b,ServerPlayer owner,List<Villager> villagers) {
        for(var m:l.getEntitiesOfClass(Mob.class,new AABB(b).inflate(250),
                m->m instanceof Enemy && m.isAlive() && m.distanceToSqr(Vec3.atCenterOf(b))<=62500)) {
            m.addEffect(new MobEffectInstance(MobEffects.SPEED,6000,1,false,false));
            m.addEffect(new MobEffectInstance(MobEffects.STRENGTH,6000,1,false,false));
            m.getPersistentData().putString(EXEMPT,owner.getStringUUID());
            m.getPersistentData().putLong(END,l.getGameTime()+6000);
            pursue(l,m,villagers);
        }
    }
    private static boolean exempt(Mob m,ServerPlayer p) {
        var tag=m.getPersistentData();
        return tag.getLongOr(END,0)>m.level().getGameTime() && p.getStringUUID().equals(tag.getStringOr(EXEMPT,""));
    }
    private static boolean valid(Mob m,LivingEntity e) {
        return e!=null && e.isAlive() && e.level()==m.level() && (e instanceof Villager ||
            (e instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator() && !exempt(m,p)));
    }
    private static void pursue(ServerLevel l,Mob m,List<Villager> villagers) {
        LivingEntity best=null;
        double distance=Double.MAX_VALUE;
        for(var p:l.players()) if (valid(m,p) && m.distanceToSqr(p)<distance && p.hasEffect(MobEffects.GLOWING)) {
            best=p;distance=m.distanceToSqr(p);
        }
        for(var v:villagers) if (valid(m,v) && m.distanceToSqr(v)<distance && v.hasEffect(MobEffects.GLOWING)) {
            best=v;distance=m.distanceToSqr(v);
        }
        m.setTarget(best);
        if (best!=null && distance>16 && distance<96*96) m.getNavigation().moveTo(best,1.15);
    }
    @SubscribeEvent public static void hunt(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob m) || !(m instanceof Enemy) || m.tickCount%20!=0
                || !(m.level() instanceof ServerLevel l)) return;
        var data=m.getPersistentData();
        if (!data.contains(END)) return;
        if (data.getLongOr(END,0)<=l.getGameTime()) {
            data.remove(END);data.remove(EXEMPT);
            if (m.getTarget() instanceof Villager) m.setTarget(null);
        } else if (!valid(m,m.getTarget())) pursue(l,m,l.getEntitiesOfClass(Villager.class,m.getBoundingBox().inflate(64)));
    }
    @SubscribeEvent public static void target(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Mob m && e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && exempt(m,p))
            e.setNewAboutToBeSetTarget(null);
    }
    @SubscribeEvent public static void protect(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().getEntity() instanceof Mob m && m instanceof Enemy
                && (FourthRitual.protectedHere(p) || exempt(m,p))) e.setCanceled(true);
    }
}
