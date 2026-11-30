# Mo’ Structures

Mo’ Structures adds towers, ruins, mini-dungeons and other places to explore in the Overworld. The structures use vanilla blocks and contain their original loot and encounters.

This branch targets Minecraft **1.21.1** on **NeoForge**.

## Configuration

Start the game or dedicated server once to create `config/mostructures-config-v5.json5`. Set a structure's `activated` field to `false` to disable future generation. Existing chunks keep their structures. Use a datapack to customise the biome tags for individual structures.

Set `spacing` and `separation` to customise structure placement in chunks. Spacing must be greater than separation.

## Build

Run `./gradlew build` with Java 21. The jar is written to `build/libs`.

## Automated server checks

After building, run `python tools/smoke_test.py` with the same Java version. It checks the packaged structure resources and starts two isolated dedicated worlds to check template placement, locating structures and legacy configuration.

## Authors

- [Frqnny](https://github.com/frqnny), original author
- [Raijin](https://github.com/Reijin2312), Forge and NeoForge continuation

Original project licensed under the [GNU LGPL 3.0](LICENSE).
