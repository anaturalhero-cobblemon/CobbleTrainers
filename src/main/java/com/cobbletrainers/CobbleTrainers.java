package com.cobbletrainers;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CobbleTrainers implements ModInitializer {
    public static final String MOD_ID = "cobbletrainers";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);

    @Override public void onInitialize() {
        TrainerScreenNetworking.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(createCommands("cbtr"));
            dispatcher.register(createCommands("cobbletrainers"));
            dispatcher.register(CommandManager.literal("cbtrbattle")
                .then(CommandManager.argument("npc_uuid", StringArgumentType.word())
                    .executes(ctx -> TrainerAttachedBattle.run(ctx.getSource(),
                        StringArgumentType.getString(ctx,"npc_uuid")))));
        });
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            try {
                Files.createDirectories(CONFIG_DIR.resolve("trainers"));
                Files.createDirectories(CONFIG_DIR.resolve("imports"));
            } catch (IOException e) {
                throw new IllegalStateException("Unable to initialize CobbleTrainers configuration", e);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(TrainerRctBattle::onServerStopped);
        ServerTickEvents.END_SERVER_TICK.register(TrainerRctBattle::onServerTick);
        LOGGER.info("CobbleTrainers initialized.");
    }

    private static LiteralArgumentBuilder<ServerCommandSource> createCommands(String root) {
        return CommandManager.literal(root)
            .requires(source -> source.hasPermissionLevel(2))
            .executes(context -> {
                if (context.getSource().getPlayer() == null) {
                    context.getSource().sendError(Text.literal("Open the GUI in-game as an OP."));
                    return 0;
                }
                TrainerScreenNetworking.send(context.getSource().getPlayer(), true);
                return 1;
            })
            .then(CommandManager.literal("rct")
                .then(CommandManager.literal("status")
                    .executes(context -> TrainerRctBattle.status(context.getSource())))
                .then(CommandManager.literal("probe")
                    .executes(context -> TrainerRctProbe.run(context.getSource())))
                .then(CommandManager.literal("battle")
                    .then(CommandManager.argument("id", StringArgumentType.word())
                        .executes(context -> TrainerRctBattle.run(context.getSource(),
                            StringArgumentType.getString(context, "id"))))))
            .then(CommandManager.literal("rctbattle")
                .then(CommandManager.argument("id", StringArgumentType.word())
                    .executes(context -> TrainerRctBattle.run(context.getSource(),
                        StringArgumentType.getString(context, "id")))))
            .then(CommandManager.literal("trainers")
                .then(CommandManager.literal("list")
                    .executes(context -> TrainerLibrary.list(context.getSource())))
                .then(CommandManager.literal("inspect")
                    .then(CommandManager.argument("id", StringArgumentType.word())
                        .executes(context -> TrainerLibrary.inspect(context.getSource(),
                            StringArgumentType.getString(context, "id")))))
                .then(CommandManager.literal("import")
                    .then(CommandManager.argument("id", StringArgumentType.word())
                        .executes(context -> TrainerImport.importTrainer(context.getSource(),
                            StringArgumentType.getString(context, "id")))))
                .then(CommandManager.literal("export")
                    .then(CommandManager.argument("id", StringArgumentType.word())
                        .executes(context -> TrainerExport.exportTrainer(context.getSource(),
                            StringArgumentType.getString(context, "id"))))));
    }
}
