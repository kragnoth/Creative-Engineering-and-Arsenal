package com.kragnoth.creativearsenal.content.arsenal;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kragnoth.creativearsenal.CreativeArsenal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Gun stats from datapacks: data/<namespace>/arsenal/guns/<gun>.json, where the file's id is the gun's item id
 * (data/creative_arsenal/arsenal/guns/musket.json is creative_arsenal:musket). On every datapack load each gun
 * goes back to its Java defaults (GunStats builders in ModArsenal) and then takes what its file sets, so a pack only
 * writes the keys it changes (GunStatsJson lists them). A bad file is logged and skipped; the gun keeps its defaults.
 * After a load every gun's resulting stats are sent to the players (they drive the HUD, tooltips, recoil and the
 * reload animation), and again to each player who joins.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class GunData {
    private GunData() {}

    /** Each gun's Java defaults, captured before any file, or a server's stats, are applied. */
    private static final Map<GunItem, JsonObject> DEFAULTS = new ConcurrentHashMap<>();

    private static JsonObject defaults(GunItem gun) {
        return DEFAULTS.computeIfAbsent(gun, g -> GunStatsJson.write(g.stats()));
    }

    @SubscribeEvent
    public static void listeners(AddServerReloadListenersEvent event) {
        event.addListener(CreativeArsenal.id("guns"), new SimpleJsonResourceReloadListener<JsonElement>(ExtraCodecs.JSON, FileToIdConverter.json("arsenal/guns")) {
            @Override
            protected void apply(Map<Identifier, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                int applied = 0;
                for (GunItem gun : guns()) {
                    Identifier id = BuiltInRegistries.ITEM.getKey(gun);
                    GunStatsJson.read(gun.stats(), defaults(gun));
                    JsonElement file = files.get(id);
                    if (file == null) {
                        continue;
                    }
                    try {
                        GunStatsJson.read(gun.stats(), file.getAsJsonObject());
                        applied++;
                    } catch (RuntimeException e) {
                        GunStatsJson.read(gun.stats(), defaults(gun));
                        CreativeArsenal.LOGGER.error("Gun data {} skipped: {}", id, e.getMessage());
                    }
                }
                for (Identifier id : files.keySet()) {
                    if (!(BuiltInRegistries.ITEM.getValue(id) instanceof GunItem)) {
                        CreativeArsenal.LOGGER.warn("Gun data {} names no gun", id);
                    }
                }
                CreativeArsenal.LOGGER.info("Gun data: {} guns from JSON", applied);
            }
        });
    }

    static Iterable<GunItem> guns() {
        java.util.List<GunItem> out = new java.util.ArrayList<>();
        for (var item : BuiltInRegistries.ITEM) {
            if (item instanceof GunItem g) {
                out.add(g);
            }
        }
        return out;
    }

    /** Every gun's current stats, for the client. */
    public record Sync(Map<Identifier, String> stats) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(CreativeArsenal.id("gun_data"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, s) -> {
                    buf.writeVarInt(s.stats.size());
                    s.stats.forEach((k, v) -> {
                        buf.writeIdentifier(k);
                        buf.writeUtf(v, 16384);
                    });
                },
                buf -> {
                    int n = buf.readVarInt();
                    Map<Identifier, String> m = new LinkedHashMap<>();
                    for (int i = 0; i < n; i++) {
                        m.put(buf.readIdentifier(), buf.readUtf(16384));
                    }
                    return new Sync(m);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static Sync now() {
            Map<Identifier, String> m = new LinkedHashMap<>();
            for (GunItem g : guns()) {
                m.put(BuiltInRegistries.ITEM.getKey(g), GunStatsJson.write(g.stats()).toString());
            }
            return new Sync(m);
        }

        /** Client: take the server's stats (on a single-player world these are the same objects already). */
        public void apply() {
            stats.forEach((id, json) -> {
                if (BuiltInRegistries.ITEM.getValue(id) instanceof GunItem g) {
                    defaults(g);   // before they change: a world opened later must not take the server's for ours
                    try {
                        GunStatsJson.read(g.stats(), JsonParser.parseString(json).getAsJsonObject());
                    } catch (RuntimeException e) {
                        CreativeArsenal.LOGGER.warn("Gun data {} from server not applied: {}", id, e.getMessage());
                    }
                }
            });
        }
    }

    @SubscribeEvent
    public static void sync(OnDatapackSyncEvent event) {
        Sync packet = Sync.now();
        event.getRelevantPlayers().forEach(p -> PacketDistributor.sendToPlayer(p, packet));
    }

    /** A fitted bayonet (GunStats.bayonet) adds melee damage while the gun is in the main hand. */
    private static final Identifier BAYONET = CreativeArsenal.id("bayonet");

    @SubscribeEvent
    public static void bayonet(ItemAttributeModifierEvent event) {
        if (event.getItemStack().getItem() instanceof GunItem gun && gun.stats().bayonet() > 0) {
            event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(BAYONET, gun.stats().bayonet(), AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
    }
}
