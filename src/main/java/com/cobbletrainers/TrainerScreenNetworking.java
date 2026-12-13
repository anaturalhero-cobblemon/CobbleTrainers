package com.cobbletrainers;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public final class TrainerScreenNetworking {
    private static final Gson GSON = new Gson();
    private TrainerScreenNetworking() { }

    public record ScreenData(String json) implements CustomPayload {
        public static final Id<ScreenData> ID = new Id<>(Identifier.of("cobbletrainers", "screen_data"));
        public static final PacketCodec<RegistryByteBuf, ScreenData> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, ScreenData::json, ScreenData::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record ScreenRequest(String action) implements CustomPayload {
        public static final Id<ScreenRequest> ID = new Id<>(Identifier.of("cobbletrainers", "screen_request"));
        public static final PacketCodec<RegistryByteBuf, ScreenRequest> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, ScreenRequest::action, ScreenRequest::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }


    public record ScreenAction(String action, String id, String value) implements CustomPayload {
        public static final Id<ScreenAction> ID = new Id<>(Identifier.of("cobbletrainers", "screen_action"));
        public static final PacketCodec<RegistryByteBuf, ScreenAction> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, ScreenAction::action,
                PacketCodecs.STRING, ScreenAction::id,
                PacketCodecs.STRING, ScreenAction::value, ScreenAction::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record TrainerInfo(String id, String name, String format, String ai,
                              List<String> species, List<Integer> levels) { }
    public record ScreenSnapshot(boolean open, List<TrainerInfo> trainers, String message) { }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ScreenData.ID, ScreenData.CODEC);
        PayloadTypeRegistry.playC2S().register(ScreenRequest.ID, ScreenRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(ScreenAction.ID, ScreenAction.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ScreenRequest.ID, (packet, context) -> {
            if (!"refresh".equals(packet.action())) return;
            context.server().execute(() -> {
                if (context.player().hasPermissionLevel(2)) send(context.player(), false);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(ScreenAction.ID, (packet, context) -> {
            if (packet.action().length() > 24 || packet.id().length() > 64 || packet.value().length() > 90)
                return;
            context.server().execute(() -> {
                if (!context.player().hasPermissionLevel(2)) return;
                String result = switch (packet.action()) {
                    case "npc_egg", "npc_wand" -> TrainerNpcItems.grant(context.player(), packet.action());
                    case "register_trainer", "reload_trainer" ->
                        TrainerTbcsCommands.run(context.server(), packet.action(), packet.id());
                    default -> TrainerOperations.apply(context.server(), packet.action(), packet.id(), packet.value());
                };
                send(context.player(), false, result);
            });
        });
    }

        
    public static void send(ServerPlayerEntity player, boolean open) {
        send(player, open, "Trainer library refreshed.");
    }

    public static void send(ServerPlayerEntity player, boolean open, String message) {
        if (!ServerPlayNetworking.canSend(player, ScreenData.ID)) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "CobbleTrainers GUI requires the client-side mod."), false);
            return;
        }
        List<TrainerInfo> entries = new ArrayList<>();
        String status = message;
        Path folder = CobbleTrainers.CONFIG_DIR.resolve("trainers");
        try {
            Files.createDirectories(folder);
            try (Stream<Path> stream = Files.list(folder)) {
                List<Path> paths = stream.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .filter(p -> p.getFileName().toString().matches("[a-z0-9_-]{1,64}\\.json"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .limit(80).toList();
                for (Path path : paths) {
                    if (Files.size(path) > 1024 * 1024) continue;
                    try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                        String id = path.getFileName().toString().replaceFirst("\\.json$", "");
                        String name = safeString(json, "name", id);
                        String format = safeString(json, "battleFormat", "Unknown");
                        String ai = "Unknown";
                        if (json.has("ai") && json.get("ai").isJsonObject())
                            ai = safeString(json.getAsJsonObject("ai"), "type", "Unknown");
                        List<String> species = new ArrayList<>();
                        List<Integer> levels = new ArrayList<>();
                        if (json.has("team") && json.get("team").isJsonArray()) {
                            JsonArray team = json.getAsJsonArray("team");
                            for (int i = 0; i < Math.min(6, team.size()); i++) {
                                if (team.get(i).isJsonObject()) {
                                    JsonObject pokemon = team.get(i).getAsJsonObject();
                                    species.add(safeString(pokemon, "species", "Unknown"));
                                    int level = 1;
                                    try {
                                        if (pokemon.has("level") && pokemon.get("level").isJsonPrimitive())
                                            level = pokemon.get("level").getAsInt();
                                    } catch (Exception ignored) { }
                                    levels.add(Math.max(1, Math.min(100, level)));
                                }
                            }
                        }
                        entries.add(new TrainerInfo(id, name, format, ai, species, levels));
                    } catch (Exception ignored) {
                        CobbleTrainers.LOGGER.warn("Skipping unreadable trainer JSON: {}", path);
                    }
                }
            }
        } catch (Exception e) {
            CobbleTrainers.LOGGER.warn("Could not read trainer library", e);
            status = "Unable to read trainer library.";
        }
        ServerPlayNetworking.send(player,
            new ScreenData(GSON.toJson(new ScreenSnapshot(open, entries, status))));
    }

    private static String safeString(JsonObject json, String key, String fallback) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()) return fallback;
        String value = json.get(key).getAsString();
        return value.length() > 90 ? value.substring(0, 90) : value;
    }
}
