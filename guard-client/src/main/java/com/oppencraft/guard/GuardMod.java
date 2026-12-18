package com.oppencraft.guard;

import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;

import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import com.oppencraft.guard.client.AdminScreen;
import com.oppencraft.guard.client.EspRenderer;
import com.oppencraft.guard.client.EspState;

/**
 * Oppencraft Guard: the small mod every player needs to join.
 * It tells the server which computer it runs on (for bans) and shows staff the admin panel.
 * It decides nothing itself: the server checks every staff action.
 */
@Mod(value = GuardMod.MODID, dist = Dist.CLIENT)
public final class GuardMod {
    public static final String MODID = "oppencraft_guard";
    public static final String VERSION = "1.1.2";
    public static final Logger LOG = LoggerFactory.getLogger("OppencraftGuard");
    private static final StreamCodec<ByteBuf, String> BIG_STRING = ByteBufCodecs.stringUtf8(1 << 20);

    public record ToServer(String json) implements CustomPacketPayload {
        public static final Type<ToServer> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MODID, "c2s"));
        public static final StreamCodec<ByteBuf, ToServer> CODEC = BIG_STRING.map(ToServer::new, ToServer::json);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record ToClient(String json) implements CustomPacketPayload {
        public static final Type<ToClient> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MODID, "s2c"));
        public static final StreamCodec<ByteBuf, ToClient> CODEC = BIG_STRING.map(ToClient::new, ToClient::json);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static final KeyMapping OPEN_KEY = new KeyMapping("key.oppencraft_guard.admin", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_SHIFT, "key.categories.oppencraft");
    private static long wantOpenUntil;

    public GuardMod(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> {
            var r = e.registrar("1");
            r.playToServer(ToServer.TYPE, ToServer.CODEC, (m, c) -> {});
            r.playToClient(ToClient.TYPE, ToClient.CODEC, (m, c) -> c.enqueueWork(() -> receive(m.json())));
        });
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(OPEN_KEY));

        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, e -> {
            JsonObject o = new JsonObject();
            o.addProperty("a", "hello");
            o.addProperty("hwid", hardwareId());
            o.addProperty("v", VERSION);
            addClientInfo(o);
            send(o);
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> EspState.clear());
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            while (OPEN_KEY.consumeClick()) {
                if (mc.player != null && mc.getConnection() != null) {
                    wantOpenUntil = System.currentTimeMillis() + 5000;
                    JsonObject o = new JsonObject();
                    o.addProperty("a", "open");
                    send(o);
                }
            }
            if (mc.screen instanceof AdminScreen s) s.tick2();
            limitDebugTools(mc);
        });
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, EspRenderer::render);
    }

    /** The mod list, resource packs and brightness, so the server can spot cheat / x-ray / fullbright mods. */
    private static void addClientInfo(JsonObject o) {
        try {
            com.google.gson.JsonArray mods = new com.google.gson.JsonArray();
            for (var m : net.neoforged.fml.ModList.get().getMods()) {
                com.google.gson.JsonArray a = new com.google.gson.JsonArray();
                a.add(m.getModId());
                a.add(m.getVersion().toString());
                a.add(m.getDisplayName());
                String file = "";
                try { file = m.getOwningFile().getFile().getFileName(); } catch (Throwable ignored) {}
                a.add(file);
                mods.add(a);
            }
            o.add("mods", mods);
            com.google.gson.JsonArray packs = new com.google.gson.JsonArray();
            Minecraft mc = Minecraft.getInstance();
            for (String id : mc.getResourcePackRepository().getSelectedIds()) packs.add(id);
            o.add("packs", packs);
            o.addProperty("gamma", mc.options.gamma().get());
        } catch (Throwable t) {
            LOG.warn("Could not list client mods", t);
        }
    }

    public static void send(JsonObject o) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new ToServer(o.toString()));
    }

    public static void action(String a, Object... kv) {
        JsonObject o = new JsonObject();
        o.addProperty("a", a);
        for (int i = 0; i + 1 < kv.length; i += 2) {
            Object v = kv[i + 1];
            if (v instanceof Number n) o.addProperty((String) kv[i], n);
            else if (v instanceof Boolean b) o.addProperty((String) kv[i], b);
            else o.addProperty((String) kv[i], String.valueOf(v));
        }
        send(o);
    }

    private static void receive(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        String t = o.has("t") ? o.get("t").getAsString() : "";
        Minecraft mc = Minecraft.getInstance();
        switch (t) {
            case "open" -> wantOpenUntil = System.currentTimeMillis() + 5000;
            case "panel" -> {
                if (mc.screen instanceof AdminScreen s) s.update(o);
                else if (System.currentTimeMillis() < wantOpenUntil) {
                    wantOpenUntil = 0;
                    AdminScreen s = new AdminScreen();
                    mc.setScreen(s);
                    s.update(o);
                }
            }
            case "esp" -> EspState.update(o);
            case "mods" -> { if (mc.screen instanceof AdminScreen s) s.setMods(o); }
            case "profile" -> { if (mc.screen instanceof AdminScreen s) s.setProfile(o); }
            case "close" -> {
                wantOpenUntil = 0;
                EspState.clear();
                if (mc.screen instanceof AdminScreen) mc.setScreen(null);
            }
            default -> { }
        }
    }

    /** A fingerprint of this computer: network cards, processor and system. Same computer = same id. */
    static String hardwareId() {
        try {
            List<String> parts = new ArrayList<>();
            List<String> macs = new ArrayList<>();
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                try {
                    if (ni.isLoopback() || ni.isVirtual()) continue;
                    byte[] mac = ni.getHardwareAddress();
                    if (mac == null || mac.length != 6) continue;
                    String name = ni.getName().toLowerCase() + " " + ni.getDisplayName().toLowerCase();
                    if (name.contains("virtual") || name.contains("vmware") || name.contains("vbox") || name.contains("docker")
                            || name.contains("tap") || name.contains("tun") || name.contains("vpn") || name.contains("hyper-v")) continue;
                    macs.add(HexFormat.of().formatHex(mac));
                } catch (Exception ignored) {}
            }
            Collections.sort(macs);
            parts.add(String.join(",", macs));
            parts.add(System.getProperty("os.name", ""));
            parts.add(System.getProperty("os.arch", ""));
            parts.add(String.valueOf(Runtime.getRuntime().availableProcessors()));
            parts.add(String.valueOf(System.getenv("PROCESSOR_IDENTIFIER")));
            parts.add(String.valueOf(System.getenv("COMPUTERNAME") != null ? System.getenv("COMPUTERNAME") : System.getenv("HOSTNAME")));
            byte[] h = MessageDigest.getInstance("SHA-256").digest(String.join("|", parts).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h);
        } catch (Exception e) {
            LOG.warn("Could not read hardware id", e);
            return "unknown";
        }
    }

    /**
     * On servers, hitboxes (F3+B) and the debug pie chart (Shift+F3) only work in creative mode:
     * they show where hidden players and mobs are. Turned straight back off otherwise.
     */
    private static void limitDebugTools(Minecraft mc) {
        if (mc.player == null || mc.hasSingleplayerServer() || mc.player.isCreative()) return;
        boolean blocked = false;
        if (mc.getEntityRenderDispatcher().shouldRenderHitBoxes()) { mc.getEntityRenderDispatcher().setRenderHitBoxes(false); blocked = true; }
        if (mc.getDebugOverlay().showProfilerChart()) { mc.getDebugOverlay().toggleProfilerChart(); blocked = true; }
        if (blocked) mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("Hitboxes and the pie chart only work in creative mode on this server.")
                .withStyle(net.minecraft.ChatFormatting.RED), true);
    }
}
