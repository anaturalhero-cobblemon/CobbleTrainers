package com.cobbletrainers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** World-scoped, player-UUID keyed progression for CobbleTrainers direct RCT battles. */
public final class TrainerProgression {
    private TrainerProgression() { }
    private static final String FIELD="victories";
    private static Path path(MinecraftServer server){
        return server.getSavePath(WorldSavePath.ROOT).resolve("data").resolve("cobbletrainers").resolve("progression.json");
    }
    private static JsonObject read(MinecraftServer server) throws Exception {
        Path file=path(server);
        if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS))return new JsonObject();
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>2_000_000)
            throw new IllegalStateException("Progression file unsafe or too large");
        return JsonParser.parseString(Files.readString(file,StandardCharsets.UTF_8)).getAsJsonObject();
    }
    private static void write(MinecraftServer server,JsonObject root) throws Exception {
        Path file=path(server),dir=file.getParent();
        Files.createDirectories(dir);
        if(Files.isSymbolicLink(dir)||Files.isSymbolicLink(file))
            throw new IllegalStateException("Unsafe progression path");
        Path temp=Files.createTempFile(dir,".cbtr-progress-",".tmp");
        try{
            Files.writeString(temp,root.toString(),StandardCharsets.UTF_8);
            try{Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(java.nio.file.AtomicMoveNotSupportedException ex){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
    }
    private static JsonArray victories(JsonObject root,UUID player){
        JsonObject p=root.has(player.toString())&&root.get(player.toString()).isJsonObject()
            ?root.getAsJsonObject(player.toString()):new JsonObject();
        if(!root.has(player.toString()))root.add(player.toString(),p);
        if(!p.has(FIELD)||!p.get(FIELD).isJsonArray())p.add(FIELD,new JsonArray());
        return p.getAsJsonArray(FIELD);
    }
    public static String missingRequirement(MinecraftServer server,UUID player,String trainerId,JsonObject trainer) throws Exception {
        if(!trainer.has("requiresVictoryOf"))return null;
        if(!trainer.get("requiresVictoryOf").isJsonPrimitive())throw new IllegalStateException("Invalid prerequisite field");
        String required=trainer.get("requiresVictoryOf").getAsString().trim();
        if(required.isEmpty())return null;
        if(!required.matches("[a-z0-9_-]{1,64}")||required.equals(trainerId))
            throw new IllegalStateException("Invalid trainer prerequisite");
        Path requiredFile=CobbleTrainers.CONFIG_DIR.resolve("trainers").resolve(required+".json");
        if(!Files.isRegularFile(requiredFile,LinkOption.NOFOLLOW_LINKS))
            throw new IllegalStateException("Prerequisite trainer does not exist: "+required);
        for(JsonElement entry:victories(read(server),player))
            if(entry.isJsonPrimitive()&&required.equals(entry.getAsString()))return null;
        return required;
    }
    public static void recordVictory(MinecraftServer server,UUID player,String trainerId) throws Exception {
        if(!trainerId.matches("[a-z0-9_-]{1,64}"))throw new IllegalArgumentException("Invalid trainer ID");
        JsonObject root=read(server);JsonArray list=victories(root,player);
        for(JsonElement entry:list)if(entry.isJsonPrimitive()&&trainerId.equals(entry.getAsString()))return;
        list.add(trainerId);
        write(server,root);
    }
}
