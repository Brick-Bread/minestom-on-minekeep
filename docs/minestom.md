# Minestom

[`starter/`](../starter) is a small Minestom server that does everything MineKeep expects. Copy it and put your game where `Main` makes the world.

```bash
./gradlew :starter:shadowJar     # starter/build/libs/custom.jar
```

## The parts that matter

**Players.** MineKeep's proxy has already checked the account. Start Minestom with

```java
MinecraftServer.init(new Auth.Bungee());
```

Then `player.getUuid()` and the skin are the real ones. With `Auth.Offline` everybody gets another UUID, and with `Auth.Online` nobody can join.

**The port.** Read `server-port` from `server.properties`.

**Compression.** `MinecraftServer.setCompressionThreshold(0)` turns it off. The proxy compresses for the player already.

**Stopping.** MineKeep stops an empty server after five minutes, unless the plan is without hibernation ([hibernation](https://docs.minekeep.net/hibernation)). It starts again when somebody joins. So:

- Save in the shutdown hook, and also while running, because a crash has no hook.
- Go by the clock and not by how long the server runs. A timer of an hour never ends on a server that sleeps in between.
- Start quickly. Somebody is waiting in the lobby.

**Files.** Anything in the server's folder stays. Keep your data in a folder of its own, such as `data/`.

**Resource packs.** MineKeep loads the pack for the player and passes it on. The address has to be on port 80 or 443, or on the server itself ([which addresses work](https://docs.minekeep.net/player-protection/resource-packs)).

**A web page or an API.** Ports 2053, 2083, 2087 and 2096 are open to the internet as `https://<name>.minekeep.dev:<port>` while the server runs ([HTTP ports](https://docs.minekeep.net/opening-http-ports)). Anybody can reach them, so ask for a secret, and keep that out of git.

## Other versions of Minecraft

Minestom only speaks one version. Players with another one can't join, unless you put ViaVersion into your own network code. A Paper plugin can't help, because there is no Paper any more. The starter doesn't have it.

## A known problem in Minestom

Somebody can be thrown out while joining when Minestom's write buffer is full at the wrong moment ([issue 3472](https://github.com/Minestom/Minestom/issues/3472)). It happens with a lot of registry data or a big world around the spawn. A bigger buffer makes it rare. Set it in `jarswap.properties`:

```properties
jvm-args=-Dminestom.pooled-buffer-size=327679
```

## Without the starter

Any Minestom project works if it does what is in [this table](how-it-works.md#what-your-jar-has-to-do). The least you need for people to join is `Auth.Bungee` and the right port. Without the remote console the panel can't show who is on, or type commands.
