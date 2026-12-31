# How it works

MineKeep has no setting for a jar of your own. It starts Paper, Purpur, Fabric, Forge or NeoForge. But Paper loads plugins, and a plugin can replace the running program.

1. MineKeep starts Paper, with its own Java options.
2. Paper reads `plugins/` and runs the *plugin loader* of JarSwap. That is the first code of a plugin that Paper runs. No world is loaded yet and the port isn't open.
3. JarSwap reads the command line of the running Java from `/proc/self/cmdline`. It keeps the Java options, such as the memory limit, and drops what was about Paper's own classes.
4. It doesn't start proxies ([why](../README.md#not-covered-proxies)).
5. It marks every open file except the console to be closed, and calls Linux's `execv`. From that moment the process *is* `custom.jar`.

`execv` doesn't start a second program next to the first one. The process keeps its number, its console and its limits. So MineKeep still sees the process it started, stopping it works, and Paper takes no memory.

If `custom.jar` is a Paper server itself, it finds JarSwap in `plugins/` again. The option `-Djarswap.active=true` tells JarSwap to do nothing that time.

## What your jar has to do

MineKeep believes that it runs Paper. Your jar has to behave like it where MineKeep looks:

| What | Why | In the starter |
| --- | --- | --- |
| Listen on `server-port` from `server.properties` | MineKeep sends the players there | `Main` |
| Accept players that are already logged in, in BungeeCord's old way ("legacy forwarding") | MineKeep's proxy checks the account, and passes on the name, UUID and skin | `Auth.Bungee` in `Main` |
| Answer the remote console (RCON) with `rcon.port` and `rcon.password` | The panel types commands and asks who is on | `Rcon` |
| Answer `list` as Minecraft does | The number of players in the panel | `Main.command` |
| Write `logs/latest.log` | The panel's log | `Logs` |
| Print `Done (1.234s)! For help, type "help"` | The usual sign that a server is ready | `Main` |
| Stop by itself on `stop` and on the signal SIGTERM | The panel's stop button. This is when you save | `Main` |

A server that is built on Minecraft's own does all of this except the second row. That row decides which kinds of jar let players in, see [the kinds of jar](jar-types.md).

MineKeep writes the port, the RCON password and some other keys in `server.properties` again at every start. Read them there, never put them in your code.

## Is this safe?

- With legacy forwarding, a server believes whatever the connection says about who the player is. That is fine behind MineKeep's proxy. Never run such a server on a port that anybody can reach, because then anybody can join as you.
- MineKeep doesn't tell servers the real address of a player. You get a made-up one that stays the same for that player ([IP masking](https://docs.minekeep.net/player-protection/ip-masking)). It works for bans, but not for finding a country.
- MineKeep doesn't document or support this. It can stop working with any change on their side. MineKeep's [rules](https://minekeep.net/rules.txt) apply as for every other server: only run a Minecraft server in it.
