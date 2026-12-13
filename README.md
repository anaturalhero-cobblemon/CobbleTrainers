# CobbleTrainers

Fabric 1.21.1 and Java 21 standalone server-side trainer administration companion.

## Phase 2B: Safe trainer JSON import

The server creates `config/cobbletrainers/imports/` and `config/cobbletrainers/trainers/`.

1. Copy an existing TBCS trainer file, e.g. `nncopy.json`, into `config/cobbletrainers/imports/nncopy.json`.
2. As OP, run `/cobbletrainers trainers import nncopy`.
3. Run `/cobbletrainers trainers list` and `/cobbletrainers trainers inspect nncopy`.
4. Repeat the import to verify that existing files cannot be overwritten.

The import checks basic JSON structure, limits files to 1 MB, and copies into the staging library only. The original stays in `imports/`. It never modifies live TBCS trainer files, NPC attachments, or loaded trainers. Full TBCS schema validation and export are not implemented yet.

Only these four files have changed compared with Phase 2A; keep `TrainerLibrary.java`, other Gradle files, resources, and workflow as they are.
