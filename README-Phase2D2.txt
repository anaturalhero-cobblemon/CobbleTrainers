CobbleTrainers Phase 2D.2 — Combined LeafGreen UI refinement and trainer-management actions
Version 0.2.1. From repository version 0.2.0.

NEW:
  src/main/java/com/cobbletrainers/TrainerOperations.java
  src/main/java/com/cobbletrainers/client/TrainerActionScreen.java
REPLACE:
  src/main/java/com/cobbletrainers/TrainerScreenNetworking.java
  src/main/java/com/cobbletrainers/client/TrainerAdminScreen.java
EDIT:
  gradle.properties (mod_version=0.2.1)

New GUI: large 18x18 pixel Pokeball, bold Trainer Administration heading,
bold trainer name, taller lower preview, evenly-aligned two-column buttons and full-width disabled Delete,
Pokemon species + level in 2x3 tiles. Team/weighted pool share one preview area;
weighted pools are NOT yet generated or configured by this build.

Working GUI actions: Create, Duplicate, Edit Trainer display name, Import, Export.
Edit Team, Rewards and Delete are disabled pending those server operations.
GUI-managed exports are synchronized with SHA-256 safety checks upon name edits;
preexisting exports are NOT silently adopted. /tbcs reload is still manual.

Upload matching JAR to client and server once all files pass GitHub Actions.
Existing CobbleTrainers.java, TrainerClient.java, TrainerUiStyle.java, build.gradle,
fabric.mod.json, and fallback commands remain unchanged.

Import / Export uses a combined button and a choice modal.
