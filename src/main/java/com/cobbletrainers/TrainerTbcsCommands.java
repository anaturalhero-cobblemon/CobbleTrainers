package com.cobbletrainers;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/** Admin-only TBCS command bridge; no direct dependency on TBCS implementation classes. */
public final class TrainerTbcsCommands {
    private TrainerTbcsCommands() { }

    /** Caller must first verify permission level 2 on the server thread. */
    public static String run(MinecraftServer server, String action, String id) {
        if (id == null || !id.matches("[a-z0-9_-]{1,64}"))
            return "Invalid trainer ID.";
        Path directory = server.getSavePath(WorldSavePath.ROOT).resolve("trainers");
        Path file = directory.resolve(id + ".json");
        if (Files.isSymbolicLink(directory) || Files.isSymbolicLink(file)
                || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
            return "Export the selected trainer to world/trainers first.";

        try {
            if ("register_trainer".equals(action)) {
                // Called ONLY after the admin confirms the full resource reload in the client.
                server.getCommandManager().executeWithPrefix(
                    server.getCommandSource().withLevel(4), "reload");
                return "Minecraft resource reload requested. Check the server log for completion.";
            }
            if ("reload_trainer".equals(action)) {
                server.getCommandManager().executeWithPrefix(
                    server.getCommandSource().withLevel(4), "tbcs reload tbcs:" + id);
                return "TBCS reload requested for " + id + ". Check command output if not refreshed.";
            }
            return "Unknown TBCS operation.";
        } catch (Exception e) {
            CobbleTrainers.LOGGER.error("Unable to run TBCS action {} on {}", action, id, e);
            return "TBCS action failed. Check the server log.";
        }
    }
}
