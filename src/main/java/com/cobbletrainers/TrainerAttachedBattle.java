package com.cobbletrainers;

import net.minecraft.entity.LivingEntity;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.UUID;

/** Player-executed command for a previously OP-attached, loaded NPC. */
public final class TrainerAttachedBattle {
    private TrainerAttachedBattle() { }
    public static int run(ServerCommandSource source,String uuidText){
        ServerPlayerEntity player;
        try{player=source.getPlayerOrThrow();}
        catch(Exception ex){source.sendError(Text.literal("Run as the interacting player, not the server console."));return 0;}
        try {
            UUID uuid=UUID.fromString(uuidText);
            TrainerAttachments.Attachment attached=TrainerAttachments.get(uuid);
            if(attached==null){source.sendError(Text.literal("NPC has no CobbleTrainers attachment."));return 0;}
            LivingEntity entity=TrainerAttachments.findEntity(player.getServer(),uuid);
            if(entity==null){source.sendError(Text.literal("Attached NPC is not loaded."));return 0;}
            if(!entity.getWorld().getRegistryKey().getValue().toString().equals(attached.dimension())
                ||entity.getWorld()!=player.getWorld() || entity.getPos().squaredDistanceTo(player.getPos())>64.0){
                source.sendError(Text.literal("You must be within 8 blocks of the attached NPC."));return 0;
            }
            return TrainerRctBattle.run(source,attached.trainerId(),entity);
        }catch(IllegalArgumentException ex){source.sendError(Text.literal("Invalid NPC UUID."));return 0;}
    }
}
