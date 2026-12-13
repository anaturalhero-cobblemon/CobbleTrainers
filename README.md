# CobbleTrainers

Fabric 1.21.1 / Java 21. Standalone server-side trainer administration companion project.

## Phase 2A: Read-only trainer JSON staging library

- Install the built JAR on the server in place of the Phase 1 JAR.
- The mod creates `config/cobbletrainers/trainers/`.
- Put a **copy** of an existing TBCS JSON such as `nncopy.json` inside that directory.
- As an OP: `/cobbletrainers trainers list`
- As an OP: `/cobbletrainers trainers inspect nncopy` (omit `.json`).

Inspection checks JSON syntax, a root object, a `team` array and nonempty `species` values. It **does not** verify the complete RCT/TBCS schema, reload trainers, modify NPCs, or write to the live TBCS trainer folder. The trainer library is a safe staging area until Phase 2B import/export is tested.

Build using GitHub Actions or Gradle 8.12.1: `gradle clean build`. No dependency on CobbleQuest.
