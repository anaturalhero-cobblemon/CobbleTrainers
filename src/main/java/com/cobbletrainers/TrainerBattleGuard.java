package com.cobbletrainers;

import net.minecraft.server.network.ServerPlayerEntity;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.UUID;

/** Cobblemon-wide battle checks, including TBCS and wild encounters. Read-only. */
final class TrainerBattleGuard {
    private TrainerBattleGuard() {}
    private static Class<?> registryType() throws ReflectiveOperationException {
        return Class.forName("com.cobblemon.mod.common.battles.BattleRegistry");
    }
    static UUID activeBattleId(ServerPlayerEntity player) throws ReflectiveOperationException {
        Method m=registryType().getMethod("getBattleByParticipatingPlayer",ServerPlayerEntity.class);
        Object battle=invoke(m,null,player);
        return battle==null?null:battleId(battle);
    }
    static boolean hasBattle(UUID uuid) throws ReflectiveOperationException {
        Method m=registryType().getMethod("getBattle",UUID.class);
        return invoke(m,null,uuid)!=null;
    }
    private static UUID battleId(Object battle) throws ReflectiveOperationException {
        Object id=invoke(battle.getClass().getMethod("getBattleId"),battle);
        if(id instanceof UUID uuid)return uuid;
        throw new ReflectiveOperationException("Cobblemon returned an invalid battle UUID");
    }
    private static Object invoke(Method method,Object target,Object... args) throws ReflectiveOperationException {
        try {return method.invoke(target,args);}
        catch(InvocationTargetException ex){
            throw new ReflectiveOperationException("Cobblemon BattleRegistry query failed",ex.getCause());
        }
    }
}
