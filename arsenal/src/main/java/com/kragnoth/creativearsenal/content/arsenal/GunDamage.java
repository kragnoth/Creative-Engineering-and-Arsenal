package com.kragnoth.creativearsenal.content.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Applies the server config's gun damage multipliers (ArsenalConfig "damage" section) to everything a gun does, in
 * one place: any damage of the creative_arsenal:bullet type, so direct hits, pellets, grenade and rocket bursts and
 * relic arcs all follow the same settings. The damage type itself does not scale with difficulty ("never"); the
 * per-difficulty mob-versus-player multipliers here take vanilla's place.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class GunDamage {
    private GunDamage() {}

    @SubscribeEvent
    public static void scale(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (!(source.is(ModArsenal.BULLET_DAMAGE) || source.is(ModArsenal.BULLET_UNSEEN_DAMAGE)) || source.getEntity() == null) {
            return;
        }
        float m = ArsenalConfig.gunDamage(source.getEntity(), event.getEntity());
        if (m != 1.0F) {
            event.setAmount(event.getAmount() * m);
        }
    }
}
