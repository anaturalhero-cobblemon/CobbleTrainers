package com.cobbletrainers;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Optional Easy NPC utility items. No hard dependency on Easy NPC classes. */
public final class TrainerNpcItems {
    private TrainerNpcItems() { }

    /** Caller must enforce the OP permission check on the server thread. */
    public static String grant(ServerPlayerEntity player, String action) {
        final String itemId;
        final String label;
        switch (action) {
            case "npc_egg" -> {
                itemId = "easy_npc:humanoid_spawn_egg";
                label = "Humanoid Spawn Egg";
            }
            case "npc_wand" -> {
                itemId = "easy_npc_config_ui:easy_npc_wand";
                label = "Easy NPC Wand";
            }
            default -> { return "Unknown Easy NPC item request."; }
        }

        Identifier id = Identifier.of(itemId);
        Item item = Registries.ITEM.getOrEmpty(id).orElse(null);
        if (item == null) return "Easy NPC item unavailable: " + itemId;

        ItemStack stack = new ItemStack(item, 1);
        if (!player.getInventory().insertStack(stack)) {
            if (!stack.isEmpty()) player.dropItem(stack, false);
            return "Inventory full; dropped " + label + " nearby.";
        }
        return "Received " + label + ".";
    }
}
