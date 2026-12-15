package com.cobbletrainers;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Isolated admin-only experimental battle via RCT API. No compile-time RCT dependency.
 * Temporary registrations intentionally remain until restart in this first prototype;
 * automatic battle-end cleanup requires a subsequent, observed event integration.
 */
public final class TrainerRctBattle {
    private static final int MAX_TESTS_PER_SERVER_SESSION = 4;
    private static final List<String> activeTestIds = new ArrayList<>();
    private static boolean registryInitialized = false;
    private TrainerRctBattle() { }

    public static int run(ServerCommandSource source, String trainerId) {
        return run(source, trainerId, null);
    }

    /** entity==null selects RCT dummy mode. A real NPC entity is validated upstream. */
    public static int run(ServerCommandSource source, String trainerId, net.minecraft.entity.LivingEntity entity) {
        // Command permissions are checked by Brigadier for the OP test command.
        // Player-triggered attached battles are verified by TrainerAttachedBattle before entry.
        ServerPlayerEntity player;
        try {player=source.getPlayerOrThrow();}
        catch (Exception ex) {return fail(source,"Run this command as an in-game OP, not from console.");}
        if (!trainerId.matches("[a-z0-9_-]{1,64}"))
            return fail(source,"Invalid trainer ID; use the CobbleTrainers library ID.");
        if (!FabricLoader.getInstance().isModLoaded("rctapi"))
            return fail(source,"RCT API is not installed.");
        if (activeTestIds.size()/2>=MAX_TESTS_PER_SERVER_SESSION)
            return fail(source,"Test limit reached (4 per server session). No automatic cleanup is implemented yet.");
        if (player.getServer()==null) return fail(source,"Server unavailable.");

        Path folder = CobbleTrainers.CONFIG_DIR.resolve("trainers");
        Path file = folder.resolve(trainerId+".json");
        if (Files.isSymbolicLink(folder)||Files.isSymbolicLink(file)||
            !Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))
            return fail(source,"Trainer not found in config/cobbletrainers/trainers: "+trainerId);

        String npcId="cbtr_test_npc_"+UUID.randomUUID().toString().replace("-","");
        String playerId="cbtr_test_player_"+UUID.randomUUID().toString().replace("-","");
        Object registry=null;
        boolean npcCreated=false, playerCreated=false;
        try {
            if (Files.size(file)>24000) return fail(source,"Trainer JSON exceeds 24 KB.");
            String json=Files.readString(file,StandardCharsets.UTF_8);
            JsonObject modelJson=JsonParser.parseString(json).getAsJsonObject();
            if (!modelJson.has("team")||!modelJson.get("team").isJsonArray()||
                modelJson.getAsJsonArray("team").isEmpty())
                return fail(source,"Trainer has no fixed team.");
            if(modelJson.getAsJsonArray("team").size()>6)
                return fail(source,"First prototype supports only fixed teams of up to six Pokemon.");

            ClassLoader cl=TrainerRctBattle.class.getClassLoader();
            Class<?> apiType=Class.forName("com.gitlab.srcmc.rctapi.api.RCTApi",false,cl);
            Class<?> modelType=Class.forName("com.gitlab.srcmc.rctapi.api.models.TrainerModel",false,cl);
            Class<?> registryType=Class.forName("com.gitlab.srcmc.rctapi.api.trainer.TrainerRegistry",false,cl);
            Class<?> npcType=Class.forName("com.gitlab.srcmc.rctapi.api.trainer.TrainerNPC",false,cl);
            Class<?> playerType=Class.forName("com.gitlab.srcmc.rctapi.api.trainer.TrainerPlayer",false,cl);
            Class<?> trainerType=Class.forName("com.gitlab.srcmc.rctapi.api.trainer.Trainer",false,cl);
            Class<?> formatType=Class.forName("com.gitlab.srcmc.rctapi.api.battle.BattleFormat",false,cl);
            Class<?> formatProviderType=Class.forName("com.gitlab.srcmc.rctapi.api.battle.BattleFormatProvider",false,cl);
            Class<?> rulesType=Class.forName("com.gitlab.srcmc.rctapi.api.battle.BattleRules",false,cl);
            Object api;
            try {api=apiType.getMethod("getInstance",String.class).invoke(null,"cobbletrainers");}
            catch(InvocationTargetException ex){api=null;}
            if(api==null)api=apiType.getMethod("initInstance",String.class).invoke(null,"cobbletrainers");
            if(api==null)throw new IllegalStateException("RCT API returned no instance");
            registry=apiType.getMethod("getTrainerRegistry").invoke(api);
            if(registry==null)throw new IllegalStateException("RCT trainer registry unavailable");
            // RCTApi.initInstance() creates a registry but does not initialize the
            // server-scoped converters. TrainerRegistry.init(server) is mandatory
            // before registerNPC(String, TrainerModel); without it `tmc` is null.
            // This is our private cobbletrainers API instance, not TBCS's registry.
            if(!registryInitialized){
                registryType.getMethod("init",net.minecraft.server.MinecraftServer.class)
                    .invoke(registry,player.getServer());
                registryInitialized=true;
                CobbleTrainers.LOGGER.info("[RCT DIRECT] Initialized CobbleTrainers RCT trainer registry");
            }

            GsonBuilder builder=(GsonBuilder)apiType.getMethod("gsonBuilder").invoke(api);
            Gson gson=builder.create();
            Object model=gson.fromJson(modelJson,modelType);
            if(model==null)throw new IllegalArgumentException("RCT could not parse trainer model");

            Object npc=registryType.getMethod("registerNPC",String.class,modelType)
                .invoke(registry,npcId,model);
            npcCreated=true;
            if(npc==null)throw new IllegalStateException("RCT returned null NPC");
            // RCT requires an associated LivingEntity even for an in-memory NPC.
            // Its own dummy-entity factory is specifically intended for NPC-free battles.
            // Never attach the enemy trainer to the executing player or a shared Easy NPC.
            Object battleEntity=entity;
            if(battleEntity==null)battleEntity=npcType.getMethod("getDummyEntity",net.minecraft.server.MinecraftServer.class)
                .invoke(null,player.getServer());
            if(battleEntity==null)throw new IllegalStateException("RCT battle entity unavailable");
            npcType.getMethod("setEntity",net.minecraft.entity.LivingEntity.class)
                .invoke(npc,battleEntity);
            CobbleTrainers.LOGGER.info("[RCT DIRECT] Attached temporary trainer {} to {} entity",npcId,
                entity==null?"dummy":"real NPC");
            Object rctPlayer=registryType.getMethod("registerPlayer",String.class,ServerPlayerEntity.class)
                .invoke(registry,playerId,player);
            playerCreated=true;
            if(rctPlayer==null)throw new IllegalStateException("RCT returned null player trainer");

            // Resolve the actual singles format enum by name, avoiding compile dependencies.
            Object singles=null;
            for(Object c:formatType.getEnumConstants()){
                if(((Enum<?>)c).name().equals("GEN_9_SINGLES")){singles=c;break;}
            }
            if(singles==null)throw new IllegalStateException("RCT GEN_9_SINGLES format unavailable");
            Object rules=rulesType.getConstructor().newInstance();
            Object manager=apiType.getMethod("getBattleManager").invoke(api);
            Method start=manager.getClass().getMethod("startBattle",
                List.class,List.class,formatProviderType,rulesType);
            // The list elements are validated by RCT internally; types were checked above.
            if(!npcType.isInstance(npc)||!playerType.isInstance(rctPlayer)||
                !trainerType.isInstance(npc)||!trainerType.isInstance(rctPlayer))
                throw new IllegalStateException("RCT returned unexpected trainer types");
            // Counts as a test before startBattle to avoid removing active registrations on partial failures.
            activeTestIds.add(npcId);
            activeTestIds.add(playerId);
            Object battleId=start.invoke(manager,List.of(rctPlayer),List.of(npc),singles,rules);
            CobbleTrainers.LOGGER.info("[RCT DIRECT] dispatched test battle={} trainer={} npcId={} playerId={}",
                battleId,trainerId,npcId,playerId);
            source.sendFeedback(()->Text.literal("RCT battle requested for "+trainerId+
                ". Check battle start and console [RCT DIRECT]; no trainer JSON was changed."),false);
            return 1;
        }catch(Throwable ex){
            Throwable root=ex instanceof InvocationTargetException ite && ite.getCause()!=null?ite.getCause():ex;
            CobbleTrainers.LOGGER.error("[RCT DIRECT] Battle prototype failed for trainer {}",trainerId,root);
            // If battle initiation threw, RCT may have already queued a start; preserve registrations
            // rather than unregistering a trainer that the battle system could still reference.
            if(npcCreated||playerCreated){
                if(!activeTestIds.contains(npcId))activeTestIds.add(npcId);
                if(!activeTestIds.contains(playerId))activeTestIds.add(playerId);
            }
            return fail(source,"RCT battle failed: "+root.getClass().getSimpleName()+
                ". See [RCT DIRECT] in latest.log; existing TBCS trainers were not changed.");
        }
    }
    private static int fail(ServerCommandSource source,String msg){
        source.sendError(Text.literal(msg));return 0;
    }
}
