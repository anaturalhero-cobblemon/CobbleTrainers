
package com.cobbletrainers;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.WorldSavePath;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

public final class TrainerExport {
    private static final long MAX_BYTES = 1024L * 1024L;

    private TrainerExport() { }

    public static int exportTrainer(ServerCommandSource source, String id) {
        if (!id.matches("[a-z0-9_-]{1,64}")) {
            source.sendError(Text.literal(
                "Trainer ID must use lowercase letters, numbers, _ or -."));
            return 0;
        }

        Path library = CobbleTrainers.CONFIG_DIR.resolve("trainers");
        Path world = source.getServer().getSavePath(WorldSavePath.ROOT);
        Path exportDir = world.resolve("trainers");

        Path input = library.resolve(id + ".json");
        Path output = exportDir.resolve(id + ".json");

        try {
            Files.createDirectories(exportDir);

            if (Files.isSymbolicLink(library)
                || Files.isSymbolicLink(exportDir)
                || Files.isSymbolicLink(input)
                || Files.isSymbolicLink(output)) {
                source.sendError(Text.literal(
                    "Symbolic links are not supported for trainer export."));
                return 0;
            }

            if (!Files.isRegularFile(
                    input, LinkOption.NOFOLLOW_LINKS)) {
                source.sendError(Text.literal(
                    "Trainer not found in CobbleTrainers library: " + id));
                return 0;
            }

            if (Files.exists(output, LinkOption.NOFOLLOW_LINKS)) {
                source.sendError(Text.literal(
                    "Export refused: " + id +
                    ".json already exists in the TBCS destination."));
                return 0;
            }

            if (Files.size(input) > MAX_BYTES) {
                source.sendError(Text.literal(
                    "Trainer exceeds the 1 MB export limit."));
                return 0;
            }

            JsonElement parsed;
            try (Reader reader = Files.newBufferedReader(
                    input, StandardCharsets.UTF_8)) {
                parsed = JsonParser.parseReader(reader);
            }

            if (!parsed.isJsonObject()
                || !parsed.getAsJsonObject().has("team")
                || !parsed.getAsJsonObject()
                    .get("team").isJsonArray()) {
                source.sendError(Text.literal(
                    "Invalid trainer JSON: missing team array."));
                return 0;
            }

            Files.copy(input, output);

            source.sendFeedback(() -> Text.literal(
                "Exported " + id + ".json to " + output), false);

            source.sendFeedback(() -> Text.literal(
                "Run /tbcs reload tbcs:" + id +
                " to load the exported trainer."), false);

            return 1;

        } catch (FileAlreadyExistsException e) {
            source.sendError(Text.literal(
                "Export refused: destination already exists."));
            return 0;

        } catch (Exception e) {
            source.sendError(Text.literal(
                "Export failed: " + e.getMessage()));

            CobbleTrainers.LOGGER.error(
                "Trainer export failure for {}", id, e);
            return 0;
        }
    }
}
