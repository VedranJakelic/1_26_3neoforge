package net.beamex.shamaschizm.stylite;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Scope the damage multiplier to the actual synchronous hit from a tagged spell bolt. */
@EventBusSubscriber(modid="shamaschizm")
public final class StyliteLightningDamage {
    private static final ThreadLocal<LivingEntity> STRUCK = new ThreadLocal<>();
    private StyliteLightningDamage() {}

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void strike(EntityStruckByLightningEvent event) {
        if (!(event.getEntity() instanceof LivingEntity victim)
                || !(victim.level() instanceof ServerLevel level)
                || !event.getLightning().entityTags().contains("shamaschizm_stylite_lightning")) return;
        // The event occurs before thunderHit. Execute it once here, preserving
        // vanilla fire/transformation behavior, and suppress the duplicate call.
        event.setCanceled(true);
        LivingEntity previous = STRUCK.get();
        STRUCK.set(victim);
        try {
            victim.thunderHit(level, event.getLightning());
        } finally {
            if (previous == null) STRUCK.remove(); else STRUCK.set(previous);
        }
    }

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        if (STRUCK.get() == event.getEntity() && event.getSource().is(DamageTypes.LIGHTNING_BOLT)) {
            event.setAmount(event.getAmount() * 2F);
        }
    }
}
