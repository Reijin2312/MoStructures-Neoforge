# Mo’ Structures

Mo’ Structures adds towers, ruins, mini-dungeons and other places to explore in the Overworld. The structures use vanilla blocks and contain their original loot and encounters.

This branch targets Minecraft **1.21.11** on **NeoForge**.

## Configuration

Start the game or dedicated server once to create `config/mostructures-config-v5.json5`. Set a structure's `activated` field to `false` to disable future generation. Existing chunks keep their structures. Use a datapack to customise the biome tags for individual structures.

The optional `spacing` and `separation` fields override the structure set values from the datapack. Both values are measured in chunks and spacing must be greater than separation.

## Build

Run `./gradlew build` with Java 21. The jar is written to `build/libs`.

## Automated server checks

Run `./gradlew build runGameTestServer` for the native tests of placement rules, structure processors, lake protection and killer rabbits.

Then run `python tools/smoke_test.py` with the same Java version. It verifies the release JAR, checks all structure starts in a fresh seeded world, places every template, rolls every loot table and exercises legacy and malformed configuration in isolated dedicated worlds.

## Authors

- [Frqnny](https://github.com/frqnny), original author
- [Raijin](https://github.com/Reijin2312), Forge and NeoForge continuation
- [Samouxx](https://github.com/Samouxx), Minecraft version updates used by this branch

Original project licensed under the [GNU LGPL 3.0](LICENSE).
