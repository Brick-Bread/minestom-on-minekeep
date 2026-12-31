# Setup

## You need

- A MineKeep server with **Paper**, best the newest version. JarSwap needs Paper 26.1 or newer (we tried 26.3 and 26.4.1), and **Java 25**. The version of Paper has nothing to do with the version of your jar.
- `JarSwap.jar` from the [releases](https://github.com/Brick-Bread/minestom-on-minekeep/releases), or `./gradlew :launcher:jar`.
- Your server as `custom.jar`. To try it, take the one from the releases, which is the [starter](minestom.md).

Take a new server for this, or make a backup first. Another server program in the same folder can change or break the world and the settings there.

## Steps

1. In the panel under **Settings**, set the software to Paper and Java to 25 (or auto, with Paper 26.1 and newer).
2. Start the server once, so that MineKeep makes `server.properties`, and stop it again.
3. Upload `JarSwap.jar` into `plugins/`.
4. Upload `custom.jar` into the server's folder, next to `server.properties`.
5. Start the server. The log says:

   ```
   [JarSwap] Starting custom.jar in the place of Paper
   ```

   and after that everything comes from your jar.
6. Join.

For a new version of your server, replace `custom.jar` and restart. While a server runs, upload to another name and rename it afterwards: Java reads classes from the open file, and a half-written one crashes it.

Going back to Paper: delete `plugins/JarSwap.jar`, or only `custom.jar`. Without `custom.jar` JarSwap says so and Paper starts as usual.

## jarswap.properties

Optional, in the server's folder. Without it JarSwap runs `custom.jar` with `nogui`.

| Key | Without it | What it does |
| --- | --- | --- |
| `jar` | `custom.jar` | The jar to run. Leave it empty (`jar=`) to run without `-jar`, then `args` says what to start |
| `args` | `nogui` | What comes after the jar |
| `jvm-args` | nothing | More options for Java. They come after MineKeep's own, so they win if both set the same one |
| `java` | the Java that runs Paper | Another `java` to run the jar with |

Put double quotes around something with a space in it. In this file a backslash needs another one in front of it.

```properties
jar=my-server.jar
args=nogui --world lobby
jvm-args=-XX:TrimNativeHeapInterval=30000 -Dmy.setting=true
```

If the file names a jar that isn't there, the server stops with an error. It doesn't start Paper then, so that nobody ends up in a world you didn't mean to open.

### Memory

MineKeep's own limit for Java's heap goes along. Don't raise it with `-Xmx`: the server as a whole has a limit too, and Linux kills a server that goes over it, without a word in the log. `-XX:TrimNativeHeapInterval=30000` is worth setting. It gives memory outside of the heap back every 30 seconds.

### Another version of Java

Your jar runs with the Java of the panel, and JarSwap itself needs Java 25. So for a jar that only works with an older Java, unpack a Linux build of that Java into the server's folder and name it:

```properties
java=jre-21/bin/java
```

The file has to be executable. MineKeep's options that the older Java doesn't know are ignored.
