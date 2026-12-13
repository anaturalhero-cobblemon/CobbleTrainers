package com.cobbletrainers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/** Safely copies a trainer JSON from the import inbox to the staged library; never touches TBCS. */
public final class TrainerImport {
    private TrainerImport() { }

    public static int importTrainer(ServerCommandSource source, String id) {
        if (!id.matches("[a-z0-9_-]{1,64}")) {
            source.sendError(Text.literal("Trainer ID must use lowercase letters, digits, _ or - (max 64), without .json"));
            return 0;
        }
        Path inbox = CobbleTrainers.CONFIG_DIR.resolve("imports");
        Path library = CobbleTrainers.CONFIG_DIR.resolve("trainers");
        Path input = inbox.resolve(id + ".json");
        Path output = library.resolve(id + ".json");
        try {
            Files.createDirectories(inbox);
            Files.createDirectories(library);
            if (Files.isSymbolicLink(inbox) || Files.isSymbolicLink(library)
                || Files.isSymbolicLink(input) || Files.isSymbolicLink(output)) {
                source.sendError(Text.literal("CobbleTrainers: Symbolic links are not supported for imports."));
                return 0;
            }
            if (!Files.isRegularFile(input, LinkOption.NOFOLLOW_LINKS)) {
                source.sendError(Text.literal("Missing config/cobbletrainers/imports/" + id + ".json"));
                return 0;
            }
            if (Files.exists(output, LinkOption.NOFOLLOW_LINKS)) {
                source.sendError(Text.literal("Trainer " + id + ".json already exists in the library. No overwrite allowed."));
                return 0;
            }
            if (Files.size(input) > 1024 * 1024) {
                source.sendError(Text.literal("Trainer JSON is larger than the 1 MB limit."));
                return 0;
            }
            JsonElement parsed;
            try (Reader reader = Files.newBufferedReader(input, StandardCharsets.UTF_8)) {
                parsed = JsonParser.parseReader(reader);
            }
            if (!parsed.isJsonObject()) {
                source.sendError(Text.literal("Trainer JSON root must be an object."));
                return 0;
            }
            JsonObject obj = parsed.getAsJsonObject();
            if (!obj.has("team") || !obj.get("team").isJsonArray()) {
                source.sendError(Text.literal("Trainer JSON needs a 'team' array."));
                return 0;
            }
            JsonArray team = obj.getAsJsonArray("team");
            if (team.size() == 0) {
                source.sendError(Text.literal("Trainer team is empty."));
                return 0;
            }
            for (int i = 0; i < team.size(); i++) {
                JsonElement pokemon = team.get(i);
                if (!pokemon.isJsonObject()) {
                    source.sendError(Text.literal("Team entry " + (i + 1) + " is not an object."));
                    return 0;
                }
                JsonElement species = pokemon.getAsJsonObject().get("species");
                if (species == null || !species.isJsonPrimitive() || !species.getAsJsonPrimitive().isString()
                    || species.getAsString().isBlank()) {
                    source.sendError(Text.literal("Team entry " + (i + 1) + " lacks a species string."));
                    return 0;
                }
            }
            Files.copy(input, output); // Does not overwrite existing files.
            source.sendFeedback(() -> Text.literal("Imported " + id + ".json to library (" + team.size() + " Pokémon). Original retained."), false);
            source.sendFeedback(() -> Text.literal("No live TBCS trainer files or NPC attachments were modified."), false);
            return 1;
        } catch (FileAlreadyExistsException e) {
            source.sendError(Text.literal("Library already has this trainer. Nothing overwritten."));
            return 0;
        } catch (Exception e) {
            source.sendError(Text.literal("Could not import " + id + ": " + e.getMessage()));
            CobbleTrainers.LOGGER.error("Trainer import failure for {}", id, e);
            return 0;
        }
    }
}
