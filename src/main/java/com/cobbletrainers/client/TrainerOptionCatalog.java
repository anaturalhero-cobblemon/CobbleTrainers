package com.cobbletrainers.client;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Optional runtime registry lookup without a compile-time Cobblemon dependency. */
final class TrainerOptionCatalog {
    private TrainerOptionCatalog() {}
    static List<String> options(String kind){
        TreeSet<String> result=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if(kind.equals("move")){
            collect("com.cobblemon.mod.common.api.moves.Moves",result);
            collect("com.cobblemon.mod.common.api.moves.MovesKt",result);
        }else if(kind.equals("ability")){
            collect("com.cobblemon.mod.common.api.abilities.Abilities",result);
        }
        // Explicitly limited fallbacks; don't claim this covers the entire installed registry.
        if(result.isEmpty() && kind.equals("ability")){
            result.addAll(List.of("adaptability","blaze","chlorophyll","clearbody","cursedbody",
                "flashfire","hugepower","illusion","immunity","innerfocus","intimidate",
                "levitate","lightningrod","overgrow","pressure","prankster","regenerator",
                "roughskin","serenegrace","sturdy","swarm","synchronize","torrent","unaware"));
        }else if(result.isEmpty() && kind.equals("move")){
            result.addAll(List.of("airslash","aerialace","blizzard","bodyslam","calmmind",
                "closecombat","crunch","darkpulse","dragonclaw","dragonpulse","earthquake",
                "energyball","fireblast","flamethrower","focusblast","focuspunch","hydropump",
                "hyperbeam","icebeam","ironhead","nastyplot","outrage","protect",
                "psychic","quickattack","recover","rest","roost","shadowball","sludgebomb",
                "stealthrock","stoneedge","substitute","surf","swordsdance","tackle",
                "thunderbolt","thunderwave","toxic","uturn","waterfall","willowisp"));
        }
        return List.copyOf(result);
    }
    private static void collect(String className, TreeSet<String> result){
        try{
            Class<?> type=Class.forName(className);
            Object owner=null;
            try {owner=type.getField("INSTANCE").get(null);}catch(Exception ignored){}
            for(Method method:type.getMethods()){
                if(method.getParameterCount()!=0 || method.getName().equals("getClass"))continue;
                String name=method.getName().toLowerCase(java.util.Locale.ROOT);
                if(!(name.equals("getall")||name.equals("all")||name.equals("getmoves")
                     ||name.equals("getabilities")||name.equals("getallmoves")||name.equals("getallabilities")))continue;
                if(!Modifier.isStatic(method.getModifiers()) && owner==null)continue;
                Object raw=method.invoke(Modifier.isStatic(method.getModifiers())?null:owner);
                if(raw instanceof Map<?,?> map){for(Object v:map.values())extract(v,result);}
                else if(raw instanceof Iterable<?> values){for(Object v:values)extract(v,result);}
                else if(raw!=null&&raw.getClass().isArray()){
                    for(int i=0;i<Array.getLength(raw);i++)extract(Array.get(raw,i),result);
                }
            }
        }catch(Exception ignored){}
    }
    private static void extract(Object entry,TreeSet<String> result){
        if(entry==null)return;
        if(entry instanceof String s){add(s,result);return;}
        for(String name:List.of("getShowdownId","getName","getId","getIdentifier")){
            try{
                Object v=entry.getClass().getMethod(name).invoke(entry);
                if(v!=null){add(v.toString(),result);return;}
            }catch(Exception ignored){}
        }
    }
    private static void add(String raw,TreeSet<String> result){
        String s=raw.trim().toLowerCase(java.util.Locale.ROOT);
        if(s.startsWith("cobblemon:"))s=s.substring(10);
        if(!s.matches("[a-z0-9_ -]{2,65}"))return;
        s=s.replace(" ","").replace("-","");
        if(!s.isBlank()&&result.size()<3000)result.add(s);
    }
}
