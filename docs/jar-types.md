# Kinds of jar

Any server that runs with `java -jar` can be `custom.jar`. Whether **players get in** depends on one thing: the server has to read who the player is in BungeeCord's old way, because that is what MineKeep sends to a server with Paper.

## Tested

Run on 31 December 2026 with [`tests/try.py`](../tests/try.py): Paper 26.4.1 with JarSwap and 1 GB of heap, on our own machine. The player was made up and logged in the way MineKeep's proxy does it.

| Kind | Version | Starts | Players get in | Remote console, log | Memory when empty |
| --- | --- | --- | --- | --- | --- |
| [Minestom](minestom.md), one file | 26.4.1 | yes | yes | yes | 0.35 GB |
| Minestom, folder of libraries | 26.4.1 | yes | yes | yes | 0.4 GB |
| Minestom, without `-jar` | 26.4.1 | yes | yes | yes | 0.4 GB |
| [Paper](#paper-and-its-forks) | 26.3 | yes | yes | yes | 1.5 GB |
| Paper on Java 17 | 1.20.1 | yes | yes | yes | 1.3 GB |
| [Purpur](#paper-and-its-forks) | 26.4.1 | yes | yes | yes | 1.5 GB |
| [Folia](#paper-and-its-forks) | 26.3 | yes | yes | yes | 1.3 GB |
| [SpongeVanilla](#sponge) | 26.4.1 | yes | yes, after a setting | yes | 1.5 GB |
| [Fabric](#fabric-and-quilt) with FabricProxyPlus | 1.21.8 | yes | yes, with the mod | yes | 1.2 GB |
| [Forge](#forge-and-neoforge) with Proxy Compatible Forge | 26.2 | yes | yes, with the mod | yes | 1.1 GB |
| [NeoForge](#forge-and-neoforge) with Proxy Compatible Forge | 26.2 | yes | yes, with the mod | yes | 1.1 GB |
| [Vanilla](#vanilla) | 26.4.1 | yes | **no** | yes | 1.1 GB |
| Fabric without a mod | 26.4.1 | yes | **no** | yes | 1.1 GB |
| [Quilt](#fabric-and-quilt) without a mod | 26.4.1 | yes | **no** | yes | 1.3 GB |

On MineKeep itself we have only tried the starter in this repo, on a free server with Paper 26.3. The others may still meet something there that our machine doesn't have.

## Which one do you need?

If MineKeep offers your software, take it from the panel under **Settings**. It is simpler, and the pages for plugins and mods work. JarSwap is for what isn't there: Minestom, Folia, Sponge, Quilt, a fork, or a version you built yourself.

## Paper and its forks

Pufferfish, Leaf, and anything else built from Paper or Spigot. Upload the jar as `custom.jar`. Nothing else is needed: MineKeep's `spigot.yml` and `config/paper-global.yml` already turn forwarding on, and your fork reads the same files.

- If the log says `Unknown data in login hostname`, set `proxies.bungee-cord.enabled` to `true` in `config/paper-global.yml`.
- It uses the same `plugins/` and `world/` as the Paper of the panel. An older version can't open a world from a newer one.
- **Folia** only loads plugins that say they support it.
- **Older than Paper 26.1** it writes an error about `JarSwap.jar`, which it can't read. It doesn't matter, because JarSwap has done its work by then. You may need [another Java](setup.md#another-version-of-java).
- Paper 1.20.1 sometimes hung when we stopped it a few seconds after it had started. It did the same without JarSwap.

## Sponge

SpongeVanilla works as `custom.jar`. Forwarding is off at first, and has two settings in `config/sponge/sponge.conf`:

```
modules {
    ip-forwarding=true
}
ip-forwarding {
    mode=LEGACY
}
```

## Fabric and Quilt

Fabric's server jar from [fabricmc.net](https://fabricmc.net/use/server/) works as `custom.jar`. For Quilt, run its installer at home, upload everything that it makes, and set `jar=quilt-server-launch.jar`.

Neither can read what the proxy says about the player without a mod. [FabricProxyPlus](https://modrinth.com/mod/fabricproxyplus) worked on 1.21.8, together with the Fabric API. We found no such mod for 26.4.1. FabricProxy-Lite doesn't help, because it only knows Velocity's newer way. We haven't tried a mod on Quilt.

So for Fabric take MineKeep's own, unless you need a changed loader.

## Forge and NeoForge

Both have to be installed at home first. Upload everything the installer makes, with the folder `libraries/`.

**Forge**: `java -jar forge-<version>-installer.jar --installServer`, then in `jarswap.properties`

```properties
jar=forge-<version>-shim.jar
```

**NeoForge**: `java -jar neoforge-<version>-installer.jar --install-server`. It has no jar to start, only a file with everything Java should know:

```properties
jar=
args=@libraries/net/neoforged/neoforge/<version>/unix_args.txt nogui
```

Both need the mod [Proxy Compatible Forge](https://modrinth.com/mod/proxy-compatible-forge), with this in `config/proxy-compatible-forge.toml`:

```toml
[forwarding]
enabled = true
mode = "LEGACY"
secret = ""
```

MineKeep has both in the panel too, which is simpler.

## Vanilla

Mojang's jar starts, and the panel works with it, but nobody can join. The address that the proxy sends has the player's skin in it. That makes it longer than vanilla allows, so vanilla hangs up. No setting changes that. Take Paper, or Fabric from the panel.

## Your own server

A server from scratch, in any language for Java, needs what is in [this table](how-it-works.md#what-your-jar-has-to-do). The way in for players is the part that isn't in Minecraft's own protocol. In the handshake, the address is four parts with a zero byte (`\0`) between them:

1. the address the player typed
2. the player's address, which MineKeep has made up
3. the player's UUID, without dashes
4. the player's properties as JSON, a list of `name`, `value` and `signature`. The skin is in `textures`

Allow a few thousand characters for it. Don't ask for encryption. Send the UUID and the properties back in the packet that ends the login. If a connection comes without the four parts, turn it away.

Then test it: put your jar into a new kind in [`tests/try.py`](../tests/try.py), which logs in exactly like this.

## Not covered

- **Proxies**, [on purpose](../README.md#not-covered-proxies).
- **Programs that aren't Java**, because there is no jar to start.
- **Anything that isn't a Minecraft server.** MineKeep's [rules](https://minekeep.net/rules.txt) forbid it.
