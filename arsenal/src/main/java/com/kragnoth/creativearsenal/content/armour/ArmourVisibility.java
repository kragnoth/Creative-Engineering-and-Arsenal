package com.kragnoth.creativearsenal.content.armour;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalConfig;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Show / hide each worn equipment slot (head, chest, legs, feet) - any item from any mod: armour, elytra, heads and
 * pumpkins. Purely cosmetic: the item is still worn and still protects. The choice is saved on the player (a data
 * attachment, kept through death) and sent to everyone who can see them, so other players see it too. Toggled by
 * the little check boxes on the inventory's armour slots (client/armour/ArmourToggleButtons). Server config
 * [equipment] allowHidingEquipment lets a pack turn the whole feature off (boxes vanish, everything shows).
 */
public final class ArmourVisibility {
    private ArmourVisibility() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
            CreativeArsenal.MODID);
    /** Bit per hidden slot: 1 head, 2 chest, 4 legs, 8 feet. */
    public static final Supplier<AttachmentType<Integer>> HIDDEN = ATTACHMENTS.register("hidden_equipment",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.optionalFieldOf("mask", 0)).copyOnDeath().build());

    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public static int bit(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 1;
            case CHEST -> 2;
            case LEGS -> 4;
            case FEET -> 8;
            default -> 0;
        };
    }

    // ---- client-side view of everyone's choices (filled by Sync; read by the render mixins)
    private static final Map<Integer, Integer> CLIENT = new HashMap<>();
    private static boolean clientAllowed = true;

    public static boolean clientAllowed() {
        return clientAllowed;
    }

    /** Client: is this slot of this entity hidden? */
    public static boolean hidden(Entity e, EquipmentSlot slot) {
        return e instanceof Player && hidden(e.getId(), slot);
    }

    /** Client: the same by the player's entity id, for render states (AvatarRenderState.id). */
    public static boolean hidden(int playerId, EquipmentSlot slot) {
        return clientAllowed && (CLIENT.getOrDefault(playerId, 0) & bit(slot)) != 0;
    }

    public static boolean allowed() {
        try {
            return ArsenalConfig.ALLOW_HIDING.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    // ---- packets
    public record Toggle(int slot) implements CustomPacketPayload {
        public static final Type<Toggle> TYPE = new Type<>(CreativeArsenal.id("toggle_equipment"));
        public static final StreamCodec<ByteBuf, Toggle> CODEC = ByteBufCodecs.VAR_INT.map(Toggle::new, Toggle::slot);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Sync(int entity, int mask, boolean allowed) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(CreativeArsenal.id("hidden_equipment"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Sync::entity,
                ByteBufCodecs.VAR_INT, Sync::mask, ByteBufCodecs.BOOL, Sync::allowed, Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @EventBusSubscriber(modid = CreativeArsenal.MODID)
    public static final class Net {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            var r = event.registrar("1");
            r.playToServer(Toggle.TYPE, Toggle.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer p && allowed() && msg.slot() >= 0 && msg.slot() < 4) {
                    p.setData(HIDDEN, p.getData(HIDDEN) ^ bit(SLOTS[msg.slot()]));
                    broadcast(p);
                }
            }));
            r.playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                clientAllowed = msg.allowed();
                if (msg.mask() == 0) {
                    CLIENT.remove(msg.entity());
                } else {
                    CLIENT.put(msg.entity(), msg.mask());
                }
            }));
        }
    }

    private static Sync syncOf(ServerPlayer p) {
        return new Sync(p.getId(), allowed() ? p.getData(HIDDEN) : 0, allowed());
    }

    /** The player's choice to themself and everyone tracking them. */
    public static void broadcast(ServerPlayer p) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, syncOf(p));
    }

    @EventBusSubscriber(modid = CreativeArsenal.MODID)
    public static final class Events {
        @SubscribeEvent
        public static void login(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer p) {
                broadcast(p);
            }
        }

        @SubscribeEvent
        public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
            if (event.getEntity() instanceof ServerPlayer p) {
                broadcast(p);
            }
        }

        @SubscribeEvent
        public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
            if (event.getEntity() instanceof ServerPlayer p) {
                broadcast(p);
            }
        }

        @SubscribeEvent
        public static void track(PlayerEvent.StartTracking event) {
            if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer) {
                PacketDistributor.sendToPlayer(viewer, syncOf(target));
            }
        }
    }
}
