package com.cobbletrainers;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;

/** All GUI operations run on the logical server thread after an OP check. */
public final class TrainerOperations {
    private static final long MAX_BYTES = 1024L * 1024L;
    private static final Path LIBRARY = CobbleTrainers.CONFIG_DIR.resolve("trainers");
    private static final Path INBOX = CobbleTrainers.CONFIG_DIR.resolve("imports");
    private static final Path MANAGED = CobbleTrainers.CONFIG_DIR.resolve("managed_exports");

    private TrainerOperations() { }

    public static String apply(MinecraftServer server, String action, String id, String value) {
        if (!validId(id)) return "Invalid trainer ID (lowercase a-z, 0-9, _ or -; max 64).";
        try {
            Files.createDirectories(LIBRARY);
            Files.createDirectories(INBOX);
            Files.createDirectories(MANAGED);
            if (Files.isSymbolicLink(LIBRARY) || Files.isSymbolicLink(INBOX)
                    || Files.isSymbolicLink(MANAGED)) return "Symbolic-link directories are not supported.";
            return switch (action) {
                case "create" -> create(id, value);
                case "duplicate" -> duplicate(id, value);
                case "rename" -> rename(server, id, value);
                case "import" -> importFile(id);
                case "export" -> export(server, id);
                default -> "Unknown trainer action.";
            };
        } catch (Exception e) {
            CobbleTrainers.LOGGER.error("Trainer GUI operation {} failed for {}", action, id, e);
            return "Operation failed: " + e.getClass().getSimpleName() + ". Check server log.";
        }
    }

    private static boolean validId(String id) {
        return id != null && id.matches("[a-z0-9_-]{1,64}");
    }

    private static Path trainer(String id) { return LIBRARY.resolve(id + ".json"); }

    private static boolean safeFile(Path file) {
        return !Files.isSymbolicLink(file) && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS);
    }

    /**
     * Read a trainer without rewriting its Pokémon representation.
     * Copying and renaming require valid JSON only; importing/exporting additionally
     * checks for a nonempty team of JSON objects. TBCS, not this helper, owns the
     * detailed Pokémon schema.
     */
    private static JsonObject read(Path file, boolean validateTeam) throws Exception {
        if (!safeFile(file) || Files.size(file) > MAX_BYTES)
            throw new IllegalArgumentException("Missing or oversized trainer JSON");
        JsonObject root = JsonParser.parseString(
            Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        if (validateTeam) {
            if (!root.has("team") || !root.get("team").isJsonArray()
                    || root.getAsJsonArray("team").size() == 0)
                throw new IllegalArgumentException("Trainer requires a nonempty team array");
            for (var entry : root.getAsJsonArray("team")) {
                if (!entry.isJsonObject())
                    throw new IllegalArgumentException("Trainer team entries must be JSON objects");
            }
        }
        return root;
    }

    private static String create(String id, String displayName) throws Exception {
        if (displayName == null || displayName.isBlank() || displayName.length() > 60
                || displayName.contains("\n") || displayName.contains("\r"))
            return "Trainer display name must be 1-60 characters on one line.";
        displayName = displayName.trim();
        Path dest = trainer(id);
        if (Files.exists(dest, LinkOption.NOFOLLOW_LINKS)) return "Trainer already exists: " + id;
        JsonObject root = new JsonObject();
        root.addProperty("name", displayName);
        root.addProperty("battleFormat", "GEN_9_SINGLES");
        JsonObject ai = new JsonObject();
        ai.addProperty("type", "rct");
        JsonObject data = new JsonObject();
        data.addProperty("maxSelectMargin", 0.25);
        ai.add("data", data);
        root.add("ai", ai);
        JsonObject starter = new JsonObject();
        starter.addProperty("species", "cobblemon:pikachu");
        starter.addProperty("level", 5);
        JsonArray team = new JsonArray();
        team.add(starter);
        root.add("team", team);
        Files.writeString(dest, root.toString(), StandardCharsets.UTF_8,
            java.nio.file.StandardOpenOption.CREATE_NEW, java.nio.file.StandardOpenOption.WRITE);
        return "Created draft " + id + ". Edit its team before exporting.";
    }

    private static String duplicate(String original, String target) throws Exception {
        if (!validId(target) || original.equals(target)) return "Choose a different valid new trainer ID.";
        Path source = trainer(original), dest = trainer(target);
        read(source, false);
        if (Files.isSymbolicLink(dest)) return "Refusing symbolic-link destination.";
        Files.copy(source, dest); // CREATE_NEW semantics; will not overwrite.
        return "Duplicated " + original + " as " + target + ".";
    }

    private static String importFile(String id) throws Exception {
        Path source = INBOX.resolve(id + ".json"), dest = trainer(id);
        read(source, true);
        if (Files.isSymbolicLink(dest)) return "Refusing symbolic-link destination.";
        Files.copy(source, dest);
        return "Imported " + id + " into the trainer library.";
    }

    private static Path worldTrainer(MinecraftServer server, String id) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("trainers").resolve(id + ".json");
    }

    private static String digest(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static String export(MinecraftServer server, String id) throws Exception {
        Path source = trainer(id);
        read(source, true);
        Path output = worldTrainer(server, id), folder = output.getParent();
        Files.createDirectories(folder);
        if (Files.isSymbolicLink(folder) || Files.exists(output, LinkOption.NOFOLLOW_LINKS))
            return "Export refused: world/trainers/" + id + ".json already exists.";
        Path marker = MANAGED.resolve(id + ".sha256");
        if (Files.exists(marker, LinkOption.NOFOLLOW_LINKS))
            return "Export refused: an existing tracking marker needs review.";
        byte[] bytes = Files.readAllBytes(source);
        Files.copy(source, output); // Refuses to overwrite.
        Files.writeString(marker, digest(bytes), StandardCharsets.UTF_8,
            java.nio.file.StandardOpenOption.CREATE_NEW);
        return "Exported " + id + ". Run /tbcs reload tbcs:" + id + " to register it.";
    }

    private static String rename(MinecraftServer server, String id, String displayName) throws Exception {
        if (displayName == null || displayName.isBlank() || displayName.length() > 60
                || displayName.contains("\n") || displayName.contains("\r"))
            return "Name must be 1-60 characters on one line.";
        Path library = trainer(id);
        JsonObject root = read(library, false);
        root.addProperty("name", displayName.trim());
        byte[] next = root.toString().getBytes(StandardCharsets.UTF_8);
        if (next.length > MAX_BYTES) return "Trainer file too large.";
        Path marker = MANAGED.resolve(id + ".sha256");
        Path live = worldTrainer(server, id);
        boolean managed = safeFile(marker);
        if (Files.exists(marker, LinkOption.NOFOLLOW_LINKS) && !managed) return "Invalid export tracking marker.";
        if (managed) {
            if (!safeFile(live) || Files.size(live) > MAX_BYTES) return "Managed export missing or invalid; nothing saved.";
            String expected = Files.readString(marker, StandardCharsets.UTF_8).trim();
            if (!expected.equals(digest(Files.readAllBytes(live))))
                return "Live trainer changed externally. Save cancelled to protect it.";
        }
        // Backups allow manual recovery if a filesystem operation fails mid-save.
        byte[] before = Files.readAllBytes(library);
        Path backup = CobbleTrainers.CONFIG_DIR.resolve("trainers").resolve(id + ".json.bak");
        Files.write(backup, before);
        Path liveBackup = managed ? live.resolveSibling(id + ".json.cbtr.bak") : null;
        if (managed) Files.copy(live, liveBackup, StandardCopyOption.REPLACE_EXISTING);
        // Temporary file + atomic move where supported; fail rather than unsafe in-place write.
        if (managed) writeAtomic(live, next);
        try {
            writeAtomic(library, next);
            if (managed) writeAtomic(marker, digest(next).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            if (managed) {
                try { writeAtomic(live, Files.readAllBytes(liveBackup)); }
                catch (Exception rollbackError) { CobbleTrainers.LOGGER.error("Live trainer rollback failed for {}", id, rollbackError); }
            }
            try { writeAtomic(library, before); }
            catch (Exception rollbackError) { CobbleTrainers.LOGGER.error("Library rollback failed for {}", id, rollbackError); }
            throw e;
        }
        return managed
            ? "Saved library and managed world JSON. Run /tbcs reload tbcs:" + id
            : "Saved library name only. Existing untracked world files were NOT changed.";
    }

    private static void writeAtomic(Path path, byte[] bytes) throws Exception {
        Path temp = Files.createTempFile(path.getParent(), ".cbtr-", ".tmp");
        try {
            Files.write(temp, bytes);
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temp); }
    }
}
