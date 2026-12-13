package com.cobbletrainers;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Uses Cobblemon's installed species registry without a compile-time Cobblemon dependency. */
public final class TrainerSpeciesCatalog {
    public record Species(String id, String name, String primaryType, String secondaryType) { }
    private TrainerSpeciesCatalog() { }
    private static Object call(Object object, String method) throws Exception {
        if (object == null) return null;
        Method m = object instanceof Class<?> cls ? cls.getMethod(method) : object.getClass().getMethod(method);
        return m.invoke(object instanceof Class<?> ? null : object);
    }
    public static List<Species> collect() throws Exception {
        Class<?> api = Class.forName("com.cobblemon.mod.common.api.pokemon.PokemonSpecies");
        Object result = call(api, "getImplemented");
        if (!(result instanceof Iterable<?>)) throw new IllegalStateException("Cobblemon registry not ready");
        List<Species> list = new ArrayList<>();
        for (Object species : (Iterable<?>) result) {
            Object id=call(species,"getResourceIdentifier");
            Object name=call(species,"getName");
            Object primary=call(species,"getPrimaryType");
            Object secondary=call(species,"getSecondaryType");
            if (id == null || name == null || primary == null) continue;
            String primaryName=String.valueOf(call(primary,"getName"));
            String secondaryName=secondary==null?"":String.valueOf(call(secondary,"getName"));
            list.add(new Species(id.toString(),name.toString(),primaryName,secondaryName));
        }
        list.sort(Comparator.comparing(Species::name,String.CASE_INSENSITIVE_ORDER).thenComparing(Species::id));
        return List.copyOf(list);
    }
}
