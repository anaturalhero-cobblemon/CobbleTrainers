package com.cobbletrainers.client;

import com.cobbletrainers.TrainerScreenNetworking;
import com.cobbletrainers.TrainerSpeciesCatalog.Species;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Batched, server-authoritative species catalog. Never exposes incomplete transfers. */
public final class TrainerSpeciesClient {
    private static final Gson GSON=new Gson();
    private static List<Species> catalog=List.of();
    private static final Map<Integer,List<Species>> batches=new HashMap<>();
    private static String token="",error="";
    private static int expected=0;
    private static boolean loading=false,ready=false;
    private static long lastRequest=0;
    private TrainerSpeciesClient(){}
    public static List<Species> entries(){return catalog;}
    public static boolean ready(){return ready;}
    public static boolean loading(){return loading;}
    public static String status(){return error.isEmpty()?(ready?catalog.size()+" species loaded":loading?"Loading species catalog...":"Catalog not loaded"):error;}
    public static void reset(){catalog=List.of();batches.clear();token="";error="";ready=false;loading=false;expected=0;lastRequest=0;}
    public static void request(boolean force){
        if(!force&&ready||loading)return;
        if(System.nanoTime()-lastRequest<1_500_000_000L)return;
        if(!ClientPlayNetworking.canSend(TrainerScreenNetworking.SpeciesRequest.ID)){error="Server does not support species search";return;}
        lastRequest=System.nanoTime();batches.clear();token="";expected=0;loading=true;ready=false;catalog=List.of();error="";
        ClientPlayNetworking.send(new TrainerScreenNetworking.SpeciesRequest(force));
    }
    public static void receive(String json){
        TrainerScreenNetworking.SpeciesBatchBody body;
        try {body=GSON.fromJson(json,TrainerScreenNetworking.SpeciesBatchBody.class);}catch(Exception ex){error="Invalid species response";loading=false;return;}
        if(body==null||body.transfer()==null||body.count()<1||body.count()>1000||body.index()<0||body.index()>=body.count()||body.entries()==null)return;
        if(!loading)return;
        if(token.isEmpty()){token=body.transfer();expected=body.count();}
        if(!token.equals(body.transfer())||expected!=body.count()||batches.containsKey(body.index()))return;
        if(body.error()!=null&&!body.error().isBlank()){error=body.error();loading=false;return;}
        if(body.entries().size()>40)return;
        batches.put(body.index(),List.copyOf(body.entries()));
        if(batches.size()==expected){
            ArrayList<Species> result=new ArrayList<>();
            for(int i=0;i<expected;i++){List<Species> part=batches.get(i);if(part==null)return;result.addAll(part);}
            catalog=List.copyOf(result);ready=true;loading=false;batches.clear();
        }
    }
}
