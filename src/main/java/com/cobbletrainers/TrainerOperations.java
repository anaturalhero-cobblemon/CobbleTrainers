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

    /** Editor data is capped to avoid oversized Minecraft custom packets. */
    public record EditorDocument(String json,String hash) { }
    public static EditorDocument editorDocument(String id) throws Exception {
        if(!validId(id))throw new IllegalArgumentException("Invalid ID");
        Path file=trainer(id);
        read(file,false);
        byte[] bytes=Files.readAllBytes(file);
        if(bytes.length>24000)throw new IllegalArgumentException("File exceeds 24 KB editor limit");
        return new EditorDocument(new String(bytes,StandardCharsets.UTF_8),digest(bytes));
    }
    /** Save an OP-authored editor document while protecting external file changes. */
    public static String saveEdited(MinecraftServer server,String id,String json,String expectedHash) {
        if(!validId(id))return "Invalid trainer ID.";
        if(json==null||json.getBytes(StandardCharsets.UTF_8).length>24000)return "Editor payload too large.";
        try {
            Path library=trainer(id);
            if(!safeFile(library))return "Trainer file missing or unsafe.";
            byte[] before=Files.readAllBytes(library);
            if(!digest(before).equals(expectedHash))return "Trainer changed since editor opened. Save cancelled; reopen editor.";
            JsonObject root=JsonParser.parseString(json).getAsJsonObject();
            // Validate editable fields and refuse edits without a team.
            if(!root.has("name")||!root.get("name").isJsonPrimitive()||root.get("name").getAsString().isBlank()
              ||root.get("name").getAsString().length()>60)return "Trainer name must be 1-60 characters.";
            if(!root.has("team")||!root.get("team").isJsonArray()
              ||root.getAsJsonArray("team").size()<1||root.getAsJsonArray("team").size()>6)return "Team size must be 1-6.";
            JsonObject beforeRoot=JsonParser.parseString(new String(before,StandardCharsets.UTF_8)).getAsJsonObject();
            boolean teamChanged=!beforeRoot.has("team") || !root.get("team").equals(beforeRoot.get("team"));
            for(var element:root.getAsJsonArray("team")) {
                if(!element.isJsonObject())return "Invalid Pokemon entry.";
                if(!teamChanged)continue;
                JsonObject mon=element.getAsJsonObject();
                if(!mon.has("species")||!mon.get("species").isJsonPrimitive()
                   ||mon.get("species").getAsString().isBlank())return "Each Pokemon needs a species.";
                if(mon.has("level") && (mon.get("level").getAsInt()<1||mon.get("level").getAsInt()>100))return "Levels must be 1-100.";
                for(String key:new String[]{"ivs","evs"})if(mon.has(key)&&mon.get(key).isJsonObject()){
                    int sum=0;
                    for(var stat:mon.getAsJsonObject(key).entrySet()) {
                        int n=stat.getValue().getAsInt();sum+=n;
                        if(n<0||n>(key.equals("ivs")?31:252))return "Invalid "+key+" value.";
                    }
                    if(key.equals("evs") && sum>508)return "EV total cannot exceed 508.";
                }
            }
            if(root.has("bag")&&root.get("bag").isJsonArray())for(var e:root.getAsJsonArray("bag")){
                if(!e.isJsonObject())return "Invalid bag entry.";
                JsonObject item=e.getAsJsonObject();
                if(!item.has("item")||!item.has("quantity")||item.get("quantity").getAsInt()<1
                    ||item.get("quantity").getAsInt()>64)return "Invalid trainer bag entry.";
            }
            byte[] next=root.toString().getBytes(StandardCharsets.UTF_8);
            Path marker=MANAGED.resolve(id+".sha256"),live=worldTrainer(server,id);
            boolean managed=safeFile(marker);
            if(Files.exists(marker,LinkOption.NOFOLLOW_LINKS)&&!managed)return "Unsafe tracking marker.";
            if(managed) {
                if(!safeFile(live))return "Managed world copy missing. Save cancelled.";
                if(!Files.readString(marker,StandardCharsets.UTF_8).trim().equals(digest(Files.readAllBytes(live))))
                    return "World copy changed externally. Save cancelled.";
            }
            Path backup=library.resolveSibling(id+".json.bak");
            Files.write(backup,before);
            byte[] liveBefore=null;
            if(managed){liveBefore=Files.readAllBytes(live);Files.write(live.resolveSibling(id+".json.cbtr.bak"),liveBefore);}
            try {
                if(managed)writeAtomic(live,next);
                writeAtomic(library,next);
                if(managed)writeAtomic(marker,digest(next).getBytes(StandardCharsets.UTF_8));
            }catch(Exception ex){
                if(managed)try{writeAtomic(live,liveBefore);}catch(Exception e){CobbleTrainers.LOGGER.error("World rollback failed",e);}
                try{writeAtomic(library,before);}catch(Exception e){CobbleTrainers.LOGGER.error("Library rollback failed",e);}
                throw ex;
            }
            return managed?"Saved library + managed TBCS JSON. Click RELOAD TRAINER.":"Saved library only. Unmanaged world JSON unchanged.";
        }catch(Exception ex){
            CobbleTrainers.LOGGER.error("Trainer editor save failed for {}",id,ex);
            return "Save failed: "+ex.getClass().getSimpleName()+". Check server log.";
        }
    }

}
