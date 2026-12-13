CobbleTrainers Phase 2D.3 | v0.2.4
===================================
Based on Phase 2D.2F v0.2.3.

Replace exactly these existing files on GitHub main:
 src/main/java/com/cobbletrainers/client/TrainerAdminScreen.java
 src/main/java/com/cobbletrainers/client/TrainerUiStyle.java
 src/main/java/com/cobbletrainers/TrainerScreenNetworking.java
 gradle.properties

Create these new files:
 src/main/java/com/cobbletrainers/client/TrainerRegisterScreen.java
 src/main/java/com/cobbletrainers/TrainerTbcsCommands.java

Do NOT replace other Java files in the repository.

UI changes:
 - Wider, shorter 480x460 LeafGreen layout
 - Exact CobbleQuest rounded Pokeball pixel geometry
 - CobbleQuest-inspired complementary button border shading
 - Three rows: [Trainer Detail, Edit Pokemon, Rewards];
   [Load Trainer, Export Trainer, Register Trainer, Reload Trainer];
   [Humanoid Egg, Easy NPC Wand, Delete Trainer]
 - Consistent 5 logical pixel horizontal and vertical button gaps
 - Disabled Load Trainer / Edit Pokemon / Rewards / Delete until implemented
 - Uses existing trainer admin selection, species/level preview and create/duplicate actions

Commands:
 - REGISTER TRAINER: confirms and requests Minecraft /reload, which reloads
   server resources including datapacks; no automatic server restart.
 - RELOAD TRAINER: sends /tbcs reload tbcs:<selected id>.
 - Both require an existing world/trainers/<id>.json and an admin OP check.
 - Neither command claims that reload succeeded merely because it was submitted.
 - If an individual trainer is not registered, TBCS may reject its reload.
 - Existing exported files and trainer library remain unchanged by these buttons.

Installation:
 1. Commit files and wait for GitHub Actions to build successfully.
 2. Replace 0.2.3 mod jar on both client and server with 0.2.4 build jar.
 3. Test GUI spacing, header, hover, Create/Duplicate, Easy NPC tools.
 4. Test Export then Register (confirm warning), and Reload on a known trainer.

Not compiled in this environment; GitHub Actions build is the compile gate.
