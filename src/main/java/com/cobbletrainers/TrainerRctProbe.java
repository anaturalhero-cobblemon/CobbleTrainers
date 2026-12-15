package com.cobbletrainers;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Read-only RCT API compatibility diagnostic. Never registers a trainer, starts a battle,
 * modifies NPC state or accesses the CobbleTrainers trainer library.
 */
public final class TrainerRctProbe {
    private TrainerRctProbe() { }

    public static int run(ServerCommandSource source) {
        Optional<ModContainer> mod = FabricLoader.getInstance().getModContainer("rctapi");
        if (mod.isEmpty()) {
            source.sendError(Text.literal("RCT API mod (rctapi) is not loaded. Existing TBCS trainers were not changed."));
            return 0;
        }
        String version = mod.get().getMetadata().getVersion().getFriendlyString();
        source.sendFeedback(() -> Text.literal("CobbleTrainers RCT probe: loaded rctapi " + version), false);
        List<String> names = new ArrayList<>();
        for (Path root : mod.get().getRootPaths()) {
            try (Stream<Path> files = Files.walk(root, 25)) {
                files.filter(Files::isRegularFile).map(root::relativize)
                    .map(Path::toString).map(s -> s.replace('\\', '/'))
                    .filter(s -> s.endsWith(".class") && !s.contains("$") &&
                        (s.endsWith("RCTApi.class") || s.endsWith("TrainerRegistry.class") ||
                         s.endsWith("BattleManager.class") || s.endsWith("TrainerNPC.class") ||
                         s.endsWith("TrainerModel.class") || s.endsWith("BattleRules.class")))
                    .map(s -> s.substring(0, s.length() - 6).replace('/', '.'))
                    .distinct().forEach(names::add);
            } catch (Exception e) {
                CobbleTrainers.LOGGER.warn("RCT probe could not inspect root {}: {}", root, e.toString());
            }
        }
        names.sort(Comparator.naturalOrder());
        if (names.isEmpty()) {
            source.sendError(Text.literal("RCT API loaded, but its class files could not be enumerated. See server log."));
            return 0;
        }
        int relevant = 0;
        for (String name : names) {
            try {
                Class<?> cls = Class.forName(name, false, TrainerRctProbe.class.getClassLoader());
                List<String> methods = new ArrayList<>();
                for (Method method : cls.getDeclaredMethods()) {
                    String lower = method.getName().toLowerCase(Locale.ROOT);
                    if (lower.contains("register") || lower.contains("battle") ||
                        lower.contains("trainer") || lower.contains("instance") ||
                        lower.contains("gson") || lower.contains("entity") ||
                        lower.contains("getbyid") || lower.contains("init")) {
                        methods.add(method.toGenericString());
                    }
                }
                methods.sort(Comparator.naturalOrder());
                CobbleTrainers.LOGGER.info("[RCT PROBE] CLASS {} ({} relevant methods)", name, methods.size());
                for (String signature : methods) CobbleTrainers.LOGGER.info("[RCT PROBE]   {}", signature);
                relevant += methods.size();
            } catch (Throwable e) {
                // A linkage failure is important compatibility evidence, not a reason to crash a server.
                CobbleTrainers.LOGGER.warn("[RCT PROBE] Could not load {}: {}", name, e.toString());
            }
        }
        final int methodCount = relevant;
        source.sendFeedback(() -> Text.literal("RCT probe scanned " + names.size() + " class names; found " + methodCount +
            " candidate methods. Filter the server console/log for [RCT PROBE]. No trainer data or battles were changed."), false);
        return 1;
    }
}
