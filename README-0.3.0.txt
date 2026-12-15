COBBLETRAINERS 0.3.0 — PHASE 3A.2 READ-ONLY RCT PROBE

Apply ONLY these files to the existing CobbleTrainers 0.2.10 GitHub project:
REPLACE src/main/java/com/cobbletrainers/CobbleTrainers.java
ADD     src/main/java/com/cobbletrainers/TrainerRctProbe.java
REPLACE gradle.properties

No other files are changed. This does NOT include or replace a full mod project.

After GitHub Actions compile succeeds, replace the CobbleTrainers jar on the server
at a planned maintenance restart. Because no GUI/network payloads changed, the
existing 0.2.10 client jar can remain for this probe (assuming the server
configuration does not enforce exact matching mod versions).

In-game as operator: /cbtr rct probe
Search latest.log or the server console for [RCT PROBE].
Share the [RCT PROBE] lines and the displayed RCT API version.

The diagnostic only introspects class names, methods and metadata. It does not
create trainers, change Easy NPC, write JSON, or start battles.

Compatibility target: Minecraft 1.21.1, Fabric, Java 21.
Status: source-only package; full Gradle compilation still must run on GitHub Actions.
