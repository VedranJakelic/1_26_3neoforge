package net.beamex.shamaschizm.providence;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.Difficulty;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="shamaschizm")
public final class Birthright {
    static Identifier id(String path) { return Identifier.fromNamespaceAndPath("shamaschizm", path); }
    private static final Identifier[] RELICS = {id("finger_of_great_anthias"), id("uncorrupted_tongue"),
        id("sacred_heart"), id("grimoire_of_nerodemus"), id("music_disc_gallop_of_the_damned")};
    private static final Identifier WINGS = id("natural_wings");
    private static final String CURSE = "shamaschizm:dread_ticks", GIFT = "shamaschizm:natural_wings";
    static boolean relic(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        for (var entry : RELICS) if (entry.equals(key)) return true;
        return false;
    }

    @SubscribeEvent public static void trader(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof WanderingTrader trader) || trader.level().isClientSide()
                || trader.getType()!=net.minecraft.world.entity.EntityTypes.WANDERING_TRADER) return;
        var data=trader.getPersistentData();
        if (data.contains("shamaschizm:relic_roll")) return;
        data.putBoolean("shamaschizm:relic_roll", true);
        var rng=trader.getRandom();
        if (rng.nextInt(10)!=0) return;
        Item item=BuiltInRegistries.ITEM.getValue(RELICS[rng.nextInt(RELICS.length)]);
        if (item!=null && item!=Items.AIR)
            trader.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD,20+rng.nextInt(21)),new ItemStack(item),1,0,0F));
    }

    // A zero-value modifier is synchronized to tracking clients and never changes movement speed.
    public static boolean winged(Entity e) {
        return e instanceof Player p && (p.getPersistentData().getBooleanOr(GIFT,false) || marked(p));
    }
    private static boolean marked(Player p) {
        var attr=p.getAttribute(Attributes.MOVEMENT_SPEED);
        return attr!=null && attr.hasModifier(WINGS);
    }
    public static boolean canFly(Player p) {
        return winged(p) && p.isAlive() && !p.isSpectator() && !p.getAbilities().flying && !p.onGround()
            && !p.isPassenger() && !p.isInLiquid() && !p.onClimbable()
            && !p.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION);
    }
    static void receiveGift(Player p) {
        if(p.level().isClientSide()) p.getPersistentData().putBoolean(GIFT,true);
    }
    static void sync(ServerPlayer p) {
        if (p.level().dimension()==net.minecraft.world.level.Level.OVERWORLD) BloodStorm.get(p.level()).sync(p);
        if (winged(p)) PacketDistributor.sendToPlayer(p,new Omen(p.getId(),-3));
    }
    static void bless(ServerPlayer p) {
        p.getPersistentData().putBoolean(GIFT,true);
        if (!marked(p)) p.getAttribute(Attributes.MOVEMENT_SPEED).addPermanentModifier(
            new AttributeModifier(WINGS,0,AttributeModifier.Operation.ADD_VALUE));
    }
    static void curse(ServerPlayer p) {
        if (!p.getPersistentData().contains(CURSE)) reset(p);
    }
    private static void reset(ServerPlayer p) {
        p.getPersistentData().putInt(CURSE,12000+p.getRandom().nextInt(18001));
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) sync(p);
    }
    @SubscribeEvent public static void travel(PlayerEvent.PlayerChangedDimensionEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) sync(p);
    }
    @SubscribeEvent public static void resume(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p);
        if (e.getEntity() instanceof ServerPlayer p && p.getPersistentData().getIntOr(CURSE,12000)<=60)
            p.getPersistentData().putInt(CURSE,61);
    }
    @SubscribeEvent public static void copy(PlayerEvent.Clone e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var old=e.getOriginal().getPersistentData();
        if (old.getBooleanOr(GIFT,false)) bless(p);
        if (old.getBooleanOr("shamaschizm:first_glide",false)) p.getPersistentData().putBoolean("shamaschizm:first_glide",true);
        if (old.contains(CURSE)) p.getPersistentData().putInt(CURSE,Math.max(61,old.getIntOr(CURSE,12000)));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        var data=p.getPersistentData();
        if (p.tickCount%40==0 && winged(p)) {
            if (!marked(p) || !data.getBooleanOr(GIFT,false)) bless(p);
            sync(p);
        }
        if (p.isSpectator()) return;
        if (p.isFallFlying() && winged(p) && data.getBooleanOr(GIFT,false)
                && !data.getBooleanOr("shamaschizm:first_glide",false)) {
            var award=p.level().getServer().getAdvancements().get(id("schizm/first_glide"));
            if (award!=null) {
                p.getAdvancements().award(award,"reached");
                data.putBoolean("shamaschizm:first_glide",true);
            }
        }
        FourthRitual.lookForAltar(p);
        if (!data.contains(CURSE) || p.level().getDifficulty()==Difficulty.PEACEFUL
                || net.beamex.shamaschizm.loading.DungeonLoading.active(p)) return;
        int left=data.getIntOr(CURSE,12000)-1;
        if (left==60) PacketDistributor.sendToPlayer(p,new Omen(0,-1));
        if (left<=0) {
            Horde.spawn(p.level(),p.blockPosition(),p,6,false);
            reset(p);
        } else data.putInt(CURSE,left);
    }
}
