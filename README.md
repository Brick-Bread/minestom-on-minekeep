# Minestom on MineKeep

Run a [Minestom](https://minestom.net) server, or another server jar of your own, on [MineKeep](https://minekeep.net).

MineKeep only offers Paper, Purpur, Fabric, Forge and NeoForge. **JarSwap**, a Paper plugin in this repo, replaces Paper with your `custom.jar` before Paper has loaded a world. Paper doesn't stay in memory, and players never see it.

This is not made or supported by MineKeep. [How it works, and what is safe](docs/how-it-works.md).

## Quick start

1. Make a MineKeep server with the newest **Paper** and **Java 25**. Start it once and stop it.
2. From the [releases](https://github.com/Brick-Bread/minestom-on-minekeep/releases), upload `JarSwap.jar` into `plugins/`, and `custom.jar` next to `server.properties`.
3. Start it and join. You stand in a flat world made by Minestom.

Then build your own from [`starter/`](starter):

```bash
./gradlew :starter:shadowJar      # starter/build/libs/custom.jar
./gradlew :launcher:jar           # launcher/build/libs/JarSwap.jar
```

## Documentation

- [Setup](docs/setup.md): every step, `jarswap.properties`, memory, other versions of Java, going back to Paper
- [Minestom](docs/minestom.md): what a Minestom server needs on MineKeep
- [Kinds of jar](docs/jar-types.md): Paper forks, Folia, Sponge, vanilla, Fabric, Quilt, Forge, NeoForge and your own, with what was tested
- [Building the jar](docs/packaging.md): one file, a folder of libraries, Kotlin and others
- [How it works](docs/how-it-works.md): the swap, and what MineKeep expects of a server
- [Problems](docs/problems.md)

## Not covered: proxies

JarSwap doesn't start proxies, because MineKeep's [rules](https://minekeep.net/rules.txt) forbid sending players to servers outside of MineKeep.

For a server that runs elsewhere, MineKeep has [external servers](https://docs.minekeep.net/external-servers).

## Tests

`python3 tests/try.py` starts every kind of jar on a real Paper with JarSwap, on your own machine, and checks starting, joining, the remote console, the log and stopping. Never point its made-up player at MineKeep, where bots are forbidden.

## Licence

[MIT](LICENSE). Not affiliated with MineKeep, Mojang or Microsoft.
