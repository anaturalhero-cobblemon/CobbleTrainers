package com.cobbletrainers;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

/** OP-managed persistent UUID -> trainer ID mapping, independent of TBCS JSON. */
public final class TrainerAttachments {
    private static final Path FILE = CobbleTrainers.CONFIG_DIR.resolve("npc_attachments.json");
    private TrainerAttachments() { }
    public record Attachment(String trainerId, String dimension) { }

    public static LivingEntity findEntity(MinecraftServer server, UUID uuid) {
        for(ServerWorld world : server.getWorlds()) {
            Entity entity=world.getEntity(uuid);
            if(entity instanceof LivingEntity living && !(living instanceof net.minecraft.entity.player.PlayerEntity))
                return living;
        }
        return null; // Require loaded real entities, never select an arbitrary nearest NPC.
    }
    private static JsonObject read() throws Exception {
        if(!Files.exists(FILE,LinkOption.NOFOLLOW_LINKS))return new JsonObject();
        if(Files.isSymbolicLink(FILE)||!Files.isRegularFile(FILE,LinkOption.NOFOLLOW_LINKS)||Files.size(FILE)>131072)
            throw new IllegalStateException("Attachment store is unsafe or too large");
        return JsonParser.parseString(Files.readString(FILE,StandardCharsets.UTF_8)).getAsJsonObject();
    }
    private static void write(JsonObject root) throws Exception {
        Files.createDirectories(FILE.getParent());
        if(Files.isSymbolicLink(FILE.getParent())||Files.isSymbolicLink(FILE))throw new IllegalStateException("Unsafe attachment path");
        Path tmp=Files.createTempFile(FILE.getParent(),".attachments-",".tmp");
        try {
            Files.writeString(tmp,root.toString(),StandardCharsets.UTF_8);
            try {Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(java.nio.file.AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
    public static String attach(MinecraftServer server,String trainerId,String uuidText) {
        if(!trainerId.matches("[a-z0-9_-]{1,64}"))return "Invalid trainer ID";
        try {
            Path trainer=CobbleTrainers.CONFIG_DIR.resolve("trainers").resolve(trainerId+".json");
            if(!Files.isRegularFile(trainer,LinkOption.NOFOLLOW_LINKS)||Files.isSymbolicLink(trainer))return "Trainer does not exist in CobbleTrainers library.";
            UUID uuid=UUID.fromString(uuidText.trim());
            LivingEntity npc=findEntity(server,uuid);
            if(npc==null)return "NPC not loaded, or UUID does not identify a living non-player entity. Load its chunk and retry.";
            JsonObject root=read();
            if(root.has(uuid.toString()))return "NPC already attached. Detach first to reassign.";
            JsonObject record=new JsonObject();record.addProperty("trainerId",trainerId);
            record.addProperty("dimension",npc.getWorld().getRegistryKey().getValue().toString());
            root.add(uuid.toString(),record);write(root);
            return "Attached "+trainerId+" to NPC "+uuid+". Use /cbtrbattle "+uuid+" to test.";
        }catch(IllegalArgumentException ex){return "Invalid entity UUID.";}
        catch(Exception ex){CobbleTrainers.LOGGER.error("Attachment save failed",ex);return "Attachment failed: "+ex.getClass().getSimpleName();}
    }
    public static String detach(String trainerId,String uuidText) {
        try {
            UUID uuid=UUID.fromString(uuidText.trim()); JsonObject root=read();
            if(!root.has(uuid.toString()))return "No attachment found for that UUID.";
            JsonObject entry=root.getAsJsonObject(uuid.toString());
            if(!trainerId.equals(entry.get("trainerId").getAsString()))return "UUID belongs to another trainer. Select that trainer to detach.";
            root.remove(uuid.toString());write(root);return "Detached NPC "+uuid;
        }catch(IllegalArgumentException ex){return "Invalid entity UUID.";}
        catch(Exception ex){CobbleTrainers.LOGGER.error("Detach failed",ex);return "Detach failed: "+ex.getClass().getSimpleName();}
    }
    public static Attachment get(UUID uuid){
        try {JsonObject root=read();
            if(!root.has(uuid.toString())||!root.get(uuid.toString()).isJsonObject())return null;
            JsonObject e=root.getAsJsonObject(uuid.toString());
            return new Attachment(e.get("trainerId").getAsString(),e.get("dimension").getAsString());
        }catch(Exception ex){CobbleTrainers.LOGGER.error("Attachment lookup failed",ex);return null;}
    }
}
