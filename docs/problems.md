# Problems

Look at the log in the panel first, and search for the first error, not the last line.

| What you see | Reason | What to do |
| --- | --- | --- |
| Paper starts as usual, and nothing says `[JarSwap]` | The plugin isn't loaded | It has to be in `plugins/` and Paper has to be 26.1 or newer |
| `There is no custom.jar, so Paper starts as usual` | The jar isn't in the server's folder, or has another name | Put it next to `server.properties`, or set `jar` |
| `UnsupportedClassVersionError: jarswap/...` | The panel is set to an older Java | Set Java to 25 |
| `custom.jar can't be started, so the server stops` | The line below it says why | Often a wrong path in `jarswap.properties` |
| `This is a proxy` | JarSwap doesn't start proxies | [Why](../README.md#not-covered-proxies) |
| `Unrecognized VM option` | An option in `jvm-args` that this Java doesn't know | Take it out |
| Your jar starts, and joining fails with a lost connection | It can't read legacy forwarding | [Kinds of jar](jar-types.md) says what each one needs |
| `Unknown data in login hostname` | A fork of Paper 26.4 or newer with forwarding turned off | Set `proxies.bungee-cord.enabled` to `true` in `config/paper-global.yml` |
| Everybody has the wrong UUID or no skin | Your server ignores what the proxy says | In Minestom, use `Auth.Bungee` |
| The panel shows nobody online, and commands do nothing | There is no remote console, or `list` answers in another way | Copy `Rcon` and `Main.command` from the starter |
| The server is gone without an error | It used more memory than the plan has | Lower `-Xmx` in `jvm-args`. Java needs memory outside of the heap too |
| It stops by itself after some minutes | Nobody was on | That is [hibernation](https://docs.minekeep.net/hibernation), and it's normal |
| Progress is lost after a stop | It wasn't saved in the shutdown hook, or saving took too long | Save while running too |
