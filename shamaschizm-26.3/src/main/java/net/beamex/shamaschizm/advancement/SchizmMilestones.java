package net.beamex.shamaschizm.advancement;

import net.beamex.shamaschizm.world.Schizm;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = "shamaschizm")
public final class SchizmMilestones {
    private static final String KEY = "shamaschizm:depth_history";
    private static final Identifier ENTRY = id("schizm/rift_of_legend");
    private static final Identifier RECORD = id("schizm/depth_record");
    static final String TITLE = "New depth record reached";
    static final String DESCRIPTION = "Delve deeper into the Schizm than ever before - consider if it is truly worth it";
    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("shamaschizm", path);
    }

    // Only the recipient's HUD consumes this value. No client classes on the server.
    static volatile long noticeTime;
    public record Notice() implements CustomPacketPayload {
        static final Type<Notice> TYPE = new Type<>(id("depth_notice"));
        public Type<Notice> type() { return TYPE; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        StreamCodec<RegistryFriendlyByteBuf, Notice> codec = StreamCodec.unit(new Notice());
        event.registrar("1").playToClient(Notice.TYPE, codec, (msg, ctx) -> noticeTime = System.nanoTime());
    }

    @SubscribeEvent public static void clonePlayer(PlayerEvent.Clone event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            event.getOriginal().getPersistentData().getCompound(KEY).ifPresent(old ->
                player.getPersistentData().put(KEY, old.copy()));
        }
    }

    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sample(player);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) sample(player);
    }

    private static void sample(ServerPlayer p) {
        CompoundTag data = p.getPersistentData();
        boolean inside = p.level().dimension().equals(Schizm.KEY);
        if (!inside && !data.contains(KEY)) return;
        CompoundTag history = data.getCompoundOrEmpty(KEY);
        if (!inside) {
            if (history.getBooleanOr("Inside", false)) {
                history.putBoolean("Inside", false);
                history.putBoolean("HasExited", true);
                history.putBoolean("Notified", false);
            }
            return;
        }
        if (!p.isAlive() || p.isSpectator() || p.getBlockY() < p.level().getMinY()) return;
        if (!history.getBooleanOr("Inside", false)) {
            history.putBoolean("Inside", true);
            data.put(KEY, history);
            award(p, ENTRY);
        }
        int y = p.getBlockY();
        int best = history.getIntOr("LowestY", Integer.MAX_VALUE);
        if (y >= best) return;
        history.putInt("LowestY", y);
        if (best != Integer.MAX_VALUE && history.getBooleanOr("HasExited", false)
                && !history.getBooleanOr("Notified", false)) {
            history.putBoolean("Notified", true);
            award(p, RECORD);
            PacketDistributor.sendToPlayer(p, new Notice());
        }
    }

    private static void award(ServerPlayer p, Identifier id) {
        var advancement = p.level().getServer().getAdvancements().get(id);
        if (advancement != null) p.getAdvancements().award(advancement, "reached");
    }
}
