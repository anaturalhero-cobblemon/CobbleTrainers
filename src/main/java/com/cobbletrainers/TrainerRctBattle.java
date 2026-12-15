package com.cobbletrainers;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Direct RCT battles. Owns only registrations created under the private cobbletrainers API instance. */
public final class TrainerRctBattle {
    private TrainerRctBattle() {}
    private static MinecraftServer initializedServer;
    private static Object registry;
    private static Object endListener;
    private static final Map<UUID,Encounter> encounters = new HashMap<>();
    private static final Set<UUID> playersInBattle = new HashSet<>();
    private static final Set<UUID> npcsInBattle = new HashSet<>();
    private static boolean dispatching;
    private static long ticks;
    private static final Map<UUID,Integer> missingChecks = new HashMap<>();

    private record Encounter(UUID battleId, UUID playerUuid, UUID npcUuid, String trainerId,
                             String npcRegistration, String playerRegistration) {}

    /** Explicitly called on server stop; never modify other mods' registries. */
    public static void onServerStopped(MinecraftServer server) {
        if (initializedServer != server) return;
        encounters.clear(); playersInBattle.clear(); npcsInBattle.clear(); missingChecks.clear(); ticks=0;
        initializedServer = null; registry = null; endListener = null; dispatching=false;
    }

    public static int run(ServerCommandSource source, String trainerId) { return run(source,trainerId,null); }

    /** A null entity uses the RCT dummy entity; real attachments are verified by TrainerAttachedBattle. */
    public static int run(ServerCommandSource source,String trainerId,LivingEntity entity) {
        ServerPlayerEntity player;
        try { player=source.getPlayerOrThrow(); }
        catch(Exception e){return fail(source,"Run as an in-game player.");}
        if (!trainerId.matches("[a-z0-9_-]{1,64}")) return fail(source,"Invalid trainer ID.");
        if (!FabricLoader.getInstance().isModLoaded("rctapi")) return fail(source,"RCT API unavailable.");
        MinecraftServer server=player.getServer();
        if(server==null)return fail(source,"Server unavailable.");
        UUID playerUuid=player.getUuid();
        UUID npcUuid=entity==null?null:entity.getUuid();
        if(dispatching||playersInBattle.contains(playerUuid))return fail(source,"You already have a CobbleTrainers battle starting or active.");
        // Check Cobblemon itself, not just this mod. This catches active TBCS / wild battles.
        try {
            UUID existing=TrainerBattleGuard.activeBattleId(player);
            if(existing!=null){
                CobbleTrainers.LOGGER.info("[RCT DIRECT] BLOCK player={} activeCobblemonBattle={}",playerUuid,existing);
                return fail(source,"Finish your current Cobblemon battle before challenging another trainer.");
            }
        }catch(ReflectiveOperationException ex){
            CobbleTrainers.LOGGER.error("[RCT DIRECT] Could not verify global Cobblemon battle state; refusing battle",ex);
            return fail(source,"Battle-state check unavailable. Ask an admin to inspect [RCT DIRECT] logs.");
        }
        if(npcUuid!=null&&npcsInBattle.contains(npcUuid))return fail(source,"That NPC is already in a CobbleTrainers battle.");
        Path folder=CobbleTrainers.CONFIG_DIR.resolve("trainers");
        Path file=folder.resolve(trainerId+".json");
        if(Files.isSymbolicLink(folder)||Files.isSymbolicLink(file)||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))
            return fail(source,"Trainer JSON not found in CobbleTrainers library.");
        String npcId="cbtr_npc_"+UUID.randomUUID().toString().replace("-","");
        String playerId="cbtr_player_"+UUID.randomUUID().toString().replace("-","");
        boolean registeredNpc=false,registeredPlayer=false,battleStarted=false,startInvoked=false,rejected=false;
        dispatching=true;
        try {
            if(Files.size(file)>24000)return fail(source,"Trainer JSON exceeds 24 KB.");
            JsonObject data=JsonParser.parseString(Files.readString(file,StandardCharsets.UTF_8)).getAsJsonObject();
            if(!data.has("team")||!data.get("team").isJsonArray()||data.getAsJsonArray("team").size()<1||data.getAsJsonArray("team").size()>6)
                return fail(source,"Trainer requires a fixed team of 1-6 Pokemon.");
            // All routes (OP test and Easy NPC dialogue) honor the same progression gate.
            String missing=TrainerProgression.missingRequirement(server,playerUuid,trainerId,data);
            if(missing!=null)return fail(source,"Trainer locked. Defeat '"+missing+"' first.");
            ClassLoader cl=TrainerRctBattle.class.getClassLoader();
            Class<?> apiType=Class.forName("com.gitlab.srcmc.rctapi.api.RCTApi",false,cl);
            Class<?> modelType=Class.forName("com.gitlab.srcmc.rctapi.api.models.TrainerModel",false,cl);
            Class<?> trainerType=Class.forName("com.gitlab.srcmc.rctapi.api.trainer.Trainer",false,cl);
            Class<?> npcType=Class.forName("com.gitlab.srcmc.rctapi.api.trainer.TrainerNPC",false,cl);
            Class<?> formatType=Class.forName("com.gitlab.srcmc.rctapi.api.battle.BattleFormat",false,cl);
            Class<?> formatProviderType=Class.forName("com.gitlab.srcmc.rctapi.api.battle.BattleFormatProvider",false,cl);
            Class<?> rulesType=Class.forName("com.gitlab.srcmc.rctapi.api.battle.BattleRules",false,cl);
            Object api;
            try{api=apiType.getMethod("getInstance",String.class).invoke(null,"cobbletrainers");}
            catch(InvocationTargetException ex){api=null;}
            if(api==null)api=apiType.getMethod("initInstance",String.class).invoke(null,"cobbletrainers");
            Object currentRegistry=apiType.getMethod("getTrainerRegistry").invoke(api);
            if(currentRegistry==null)throw new IllegalStateException("RCT registry unavailable");
            if(initializedServer!=server){
                // Initialize our private service and register an end listener before the first battle.
                currentRegistry.getClass().getMethod("init",MinecraftServer.class).invoke(currentRegistry,server);
                installEndListener(api,apiType,cl,server);
                initializedServer=server;
                registry=currentRegistry;
                CobbleTrainers.LOGGER.info("[RCT DIRECT] Registry and battle-end listener initialized");
            }
            Gson gson=((GsonBuilder)apiType.getMethod("gsonBuilder").invoke(api)).create();
            Object model=gson.fromJson(data,modelType);
            if(model==null)throw new IllegalArgumentException("RCT trainer model conversion failed");
            Object npc=currentRegistry.getClass().getMethod("registerNPC",String.class,modelType).invoke(currentRegistry,npcId,model);
            registeredNpc=true;
            Object battleEntity=entity==null?npcType.getMethod("getDummyEntity",MinecraftServer.class).invoke(null,server):entity;
            if(battleEntity==null)throw new IllegalStateException("No trainer entity");
            npcType.getMethod("setEntity",LivingEntity.class).invoke(npc,battleEntity);
            Object trainerPlayer=currentRegistry.getClass().getMethod("registerPlayer",String.class,ServerPlayerEntity.class)
                .invoke(currentRegistry,playerId,player);
            registeredPlayer=true;
            Object singles=null;
            for(Object option:formatType.getEnumConstants())if(((Enum<?>)option).name().equals("GEN_9_SINGLES")){singles=option;break;}
            if(singles==null)throw new IllegalStateException("GEN_9_SINGLES unavailable");
            Object rules=rulesType.getConstructor().newInstance();
            Object manager=apiType.getMethod("getBattleManager").invoke(api);
            Method start=manager.getClass().getMethod("startBattle",List.class,List.class,formatProviderType,rulesType);
            if(!trainerType.isInstance(npc)||!trainerType.isInstance(trainerPlayer))throw new IllegalStateException("Unexpected RCT trainers");
            // Re-check immediately before dispatch to avoid racing with other battle systems.
            if(TrainerBattleGuard.activeBattleId(player)!=null)
                return fail(source,"A Cobblemon battle started while this trainer was being prepared.");
            // Reserve before starting so a rapid second dialogue cannot reenter during dispatch.
            playersInBattle.add(playerUuid);
            if(npcUuid!=null)npcsInBattle.add(npcUuid);
            startInvoked=true;
            Object result=start.invoke(manager,List.of(trainerPlayer),List.of(npc),singles,rules);
            if(!(result instanceof UUID battleId)){
                rejected=true;
                CobbleTrainers.LOGGER.warn("[RCT DIRECT] Battle start rejected for trainer={} player={}",trainerId,playerUuid);
                return fail(source,"RCT could not start the battle; check the battle validation messages.");
            }
            encounters.put(battleId,new Encounter(battleId,playerUuid,npcUuid,trainerId,npcId,playerId));
            missingChecks.put(battleId,0);
            battleStarted=true;
            CobbleTrainers.LOGGER.info("[RCT DIRECT] START battle={} trainer={} player={} entity={}",battleId,trainerId,playerUuid,npcUuid);
            source.sendFeedback(()->Text.literal("CobbleTrainers battle started: "+trainerId),false);
            return 1;
        } catch(Throwable ex){
            Throwable root=ex instanceof InvocationTargetException it&&it.getCause()!=null?it.getCause():ex;
            CobbleTrainers.LOGGER.error("[RCT DIRECT] Battle failed for trainer {}",trainerId,root);
            return fail(source,"RCT battle failed: "+root.getClass().getSimpleName()+". See [RCT DIRECT].");
        } finally {
            dispatching=false;
            if(!battleStarted && (!startInvoked || rejected)){
                playersInBattle.remove(playerUuid);
                if(npcUuid!=null)npcsInBattle.remove(npcUuid);
                if(registeredPlayer)unregister(playerId);
                if(registeredNpc)unregister(npcId);
            } else if(!battleStarted && startInvoked){
                // Start returned null (rejected) or threw. The former is safe to clean,
                // while a throw may have queued a battle: do not release live trainers blindly.
                // A returned null is handled by the explicit rejection branch below.
                CobbleTrainers.LOGGER.warn("[RCT DIRECT] Unconfirmed start. Registrations retained for safety until restart: {} {}",npcId,playerId);
            }
        }
    }

    private static void installEndListener(Object api,Class<?> apiType,ClassLoader cl,MinecraftServer server) throws Exception {
        Class<?> eventsType=Class.forName("com.gitlab.srcmc.rctapi.api.events.Events",false,cl);
        Class<?> typeClass=Class.forName("com.gitlab.srcmc.rctapi.api.events.EventType",false,cl);
        Class<?> listenerClass=Class.forName("com.gitlab.srcmc.rctapi.api.events.EventListener",false,cl);
        Object endEvent=eventsType.getField("BATTLE_ENDED").get(null);
        Object context=apiType.getMethod("getEventContext").invoke(api);
        Object listener=Proxy.newProxyInstance(cl,new Class<?>[]{listenerClass},(proxy,method,args)->{
            if(method.getName().equals("notify")&&args!=null&&args.length==1){
                try{
                    Object state=args[0].getClass().getMethod("getValue").invoke(args[0]);
                    Object battle=state.getClass().getMethod("getBattle").invoke(state);
                    UUID id=(UUID)battle.getClass().getMethod("getBattleId").invoke(battle);
                    // Capture winner BEFORE unregistering our temporary player trainer.
                    // No victory is awarded when the outcome is missing, forced, or ambiguous.
                    boolean won=false;
                    try {
                        boolean forced=(boolean)state.getClass().getMethod("isEndForced").invoke(state);
                        if(!forced){
                            Object winners=state.getClass().getMethod("getWinners").invoke(state);
                            won=isRegisteredPlayerWinner(id,winners);
                        }
                    }catch(Exception winnerError){
                        CobbleTrainers.LOGGER.warn("[RCT PROGRESS] Could not verify victor for battle {}; no unlock",id,winnerError);
                    }
                    final boolean confirmedWin=won;
                    server.execute(()->finish(id,confirmedWin,server));
                }catch(Exception ex){CobbleTrainers.LOGGER.error("[RCT DIRECT] Could not process battle end event",ex);}
                return null;
            }
            if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);
            if(method.getName().equals("equals"))return proxy==args[0];
            if(method.getName().equals("toString"))return "CobbleTrainersBattleEndListener";
            return null;
        });
        context.getClass().getMethod("register",typeClass,listenerClass).invoke(context,endEvent,listener);
        endListener=listener; // strong reference for the entire server session
    }

    /** Compare actual RCT winner objects, never a guessed player name. */
    private static boolean isRegisteredPlayerWinner(UUID battleId,Object winners) throws Exception {
        Encounter encounter=encounters.get(battleId);
        if(encounter==null || !(winners instanceof java.util.Collection<?> collection))return false;
        if(registry==null)return false;
        Object player=registry.getClass().getMethod("getById",String.class).invoke(registry,encounter.playerRegistration());
        if(player==null)return false;
        for(Object winner:collection)if(winner==player || player.equals(winner))return true;
        return false;
    }

    private static void finish(UUID battleId,boolean confirmedWin,MinecraftServer server){
        Encounter encounter=encounters.remove(battleId);
        if(encounter!=null && confirmedWin) {
            try {
                TrainerProgression.recordVictory(server,encounter.playerUuid(),encounter.trainerId());
                CobbleTrainers.LOGGER.info("[RCT PROGRESS] VICTORY player={} trainer={} battle={}",
                    encounter.playerUuid(),encounter.trainerId(),battleId);
                ServerPlayerEntity winner=server.getPlayerManager().getPlayer(encounter.playerUuid());
                if(winner!=null)winner.sendMessage(Text.literal("Trainer defeated: "+encounter.trainerId()+". New challenges may be unlocked."),false);
            }catch(Exception ex){CobbleTrainers.LOGGER.error("[RCT PROGRESS] Victory could not be saved; unlock NOT granted",ex);}
        }
        cleanup(battleId,encounter);
    }
    private static void finish(UUID battleId){
        // Recovery is not proof of victory; only release registrations.
        cleanup(battleId,encounters.remove(battleId));
    }
    private static void cleanup(UUID battleId,Encounter encounter){
        missingChecks.remove(battleId);
        if(encounter==null)return; // ignore battles belonging to TBCS or other mods
        // Only our private per-encounter registrations may be removed.
        unregister(encounter.playerRegistration());
        unregister(encounter.npcRegistration());
        playersInBattle.remove(encounter.playerUuid());
        if(encounter.npcUuid()!=null)npcsInBattle.remove(encounter.npcUuid());
        CobbleTrainers.LOGGER.info("[RCT DIRECT] END and CLEANUP battle={} trainer={} player={}",
            battleId,encounter.trainerId(),encounter.playerUuid());
    }

    /** Server tick: only recover when BOTH the recorded battle and the player battle are absent.
     * A 15-second grace period prevents cleanup during RCT/Cobblemon asynchronous startup.
     * All checks are performed on the server thread; no world entities are killed.
     */
    public static void onServerTick(MinecraftServer server){
        if(initializedServer!=server || encounters.isEmpty())return;
        if(++ticks%20!=0)return;
        for(Encounter e:new ArrayList<>(encounters.values())){
            try{
                boolean recorded=TrainerBattleGuard.hasBattle(e.battleId());
                ServerPlayerEntity player=server.getPlayerManager().getPlayer(e.playerUuid());
                UUID current=player==null?null:TrainerBattleGuard.activeBattleId(player);
                boolean other=current!=null&&!current.equals(e.battleId());
                // Do not release while player is in ANY battle: this might be a crossover conflict.
                if(recorded||current!=null){
                    missingChecks.put(e.battleId(),0);
                    if(other && ticks%100==0)
                        CobbleTrainers.LOGGER.warn("[RCT DIRECT] OVERLAP trackedBattle={} otherBattle={} player={}; cleanup deferred",e.battleId(),current,e.playerUuid());
                    continue;
                }
                int missing=missingChecks.merge(e.battleId(),1,Integer::sum);
                if(missing==1)CobbleTrainers.LOGGER.warn("[RCT DIRECT] MISSING trackedBattle={} player={}; waiting for confirmed absence",e.battleId(),e.playerUuid());
                if(missing>=15){
                    CobbleTrainers.LOGGER.warn("[RCT DIRECT] RECOVERY CLEANUP battle={} after 15 checks with no registered battle",e.battleId());
                    finish(e.battleId());
                }
            }catch(ReflectiveOperationException ex){
                missingChecks.put(e.battleId(),0); // fail closed; do not unregister uncertain battle
                if(ticks%200==0)CobbleTrainers.LOGGER.error("[RCT DIRECT] Unable to inspect battle state for {}",e.battleId(),ex);
            }
        }
    }

    /** Read-only admin diagnostic for active CobbleTrainers encounters. */
    public static int status(ServerCommandSource source){
        if(!source.hasPermissionLevel(2))return 0;
        source.sendFeedback(()->Text.literal("CobbleTrainers tracked encounters: "+encounters.size()),false);
        for(Encounter e:encounters.values()){
            source.sendFeedback(()->Text.literal("Battle "+e.battleId()+" trainer="+e.trainerId()+" player="+e.playerUuid()+" NPC="+e.npcUuid()),false);
        }
        return 1;
    }

    private static void unregister(String id){
        try{
            if(registry!=null)registry.getClass().getMethod("unregisterById",String.class).invoke(registry,id);
        }catch(Exception ex){CobbleTrainers.LOGGER.error("[RCT DIRECT] Could not unregister {}",id,ex);}
    }
    private static int fail(ServerCommandSource source,String reason){source.sendError(Text.literal(reason));return 0;}
}
