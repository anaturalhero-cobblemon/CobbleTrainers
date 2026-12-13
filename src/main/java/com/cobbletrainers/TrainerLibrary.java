package com.cobbletrainers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Read-only staging library. Does not write to TBCS or modify any NPC attachments. */
public final class TrainerLibrary {
    private static final Path TRAINERS = CobbleTrainers.CONFIG_DIR.resolve("trainers");
    private TrainerLibrary() { }

    public static int list(ServerCommandSource source) {
        try {
            Files.createDirectories(TRAINERS);
            List<String> names = new ArrayList<>();
            try (Stream<Path> stream = Files.list(TRAINERS)) {
                stream.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json"))
                    .sorted(Comparator.naturalOrder())
                    .forEach(names::add);
            }
            if (names.isEmpty()) {
                source.sendFeedback(() -> Text.literal("CobbleTrainers: No JSON trainers in config/cobbletrainers/trainers/"), false);
            } else {
                source.sendFeedback(() -> Text.literal("CobbleTrainers: " + names.size() + " JSON trainer file(s): " + String.join(", ", names)), false);
            }
            return names.size();
        } catch (Exception e) {
            source.sendError(Text.literal("CobbleTrainers: Unable to list trainers: " + e.getMessage()));
            CobbleTrainers.LOGGER.error("Could not list trainer library", e);
            return 0;
        }
    }

    public static int inspect(ServerCommandSource source, String id) {
        // Reject paths, extension tricks and unsafe names. This command is read-only.
        if (!id.matches("[a-z0-9_-]{1,64}")) {
            source.sendError(Text.literal("Trainer ID must use lowercase letters, numbers, _ or - (max 64). Do not include .json"));
            return 0;
        }
        Path path = TRAINERS.resolve(id + ".json");
        if (!Files.isRegularFile(path)) {
            source.sendError(Text.literal("No staged trainer file found: " + id + ".json"));
            return 0;
        }
        try {
            if (Files.size(path) > 1024 * 1024) {
                source.sendError(Text.literal("Trainer JSON exceeds the Phase 2A 1 MB inspection limit."));
                return 0;
            }
            JsonElement parsed;
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                parsed = JsonParser.parseReader(reader);
            }
            if (!parsed.isJsonObject()) {
                source.sendError(Text.literal(id + ".json: root must be a JSON object."));
                return 0;
            }
            JsonObject obj = parsed.getAsJsonObject();
            if (!obj.has("team") || !obj.get("team").isJsonArray()) {
                source.sendError(Text.literal(id + ".json: missing 'team' array."));
                return 0;
            }
            JsonArray team = obj.getAsJsonArray("team");
            if (team.size() == 0) {
                source.sendError(Text.literal(id + ".json: 'team' must not be empty."));
                return 0;
            }
            for (int i = 0; i < team.size(); i++) {
                JsonElement pokemon = team.get(i);
                if (!pokemon.isJsonObject() || !pokemon.getAsJsonObject().has("species") ||
                    !pokemon.getAsJsonObject().get("species").isJsonPrimitive() ||
                    !pokemon.getAsJsonObject().get("species").getAsJsonPrimitive().isString() ||
                    pokemon.getAsJsonObject().get("species").getAsString().isBlank()) {
                    source.sendError(Text.literal(id + ".json: team entry " + (i + 1) + " needs a nonempty 'species' string."));
                    return 0;
                }
            }
            String name = obj.has("name") && obj.get("name").isJsonPrimitive()
                ? obj.get("name").getAsString() : "(unnamed)";
            source.sendFeedback(() -> Text.literal("CobbleTrainers: " + id + ".json | Name: " + name + " | Team size: " + team.size() + " | Basic JSON check passed."), false);
            source.sendFeedback(() -> Text.literal("Note: This is NOT full TBCS/RCT schema validation and does not register or reload the trainer."), false);
            return 1;
        } catch (Exception e) {
            source.sendError(Text.literal("CobbleTrainers: Could not inspect " + id + ".json: " + e.getMessage()));
            CobbleTrainers.LOGGER.warn("Error inspecting staged trainer {}", id, e);
            return 0;
        }
    }
}
