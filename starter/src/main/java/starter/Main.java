package starter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import net.minestom.server.Auth;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent;
import net.minestom.server.event.server.ServerListPingEvent;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.block.Block;
import net.minestom.server.ping.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** A flat world, and everything around it that MineKeep expects of a server. Put your game where the world is made. */
public final class Main {
    private Main() {}

    public static void main(String[] args) throws Exception {
        long begin = System.nanoTime();
        Logs.start(); // before anything can log
        Logger log = LoggerFactory.getLogger("Starter");

        // MineKeep writes the port, the slots and the console's password in here at every start.
        Properties settings = new Properties();
        try (Reader in = Files.newBufferedReader(Path.of("server.properties"))) {
            settings.load(in);
        }
        int slots = Integer.parseInt(settings.getProperty("max-players", "10"));

        // MineKeep has checked who the player is already, and says it in the old way of BungeeCord.
        MinecraftServer server = MinecraftServer.init(new Auth.Bungee());
        // MineKeep's proxy compresses for the player. Between the proxy and here it only costs time.
        MinecraftServer.setCompressionThreshold(0);

        InstanceContainer world = MinecraftServer.getInstanceManager().createInstanceContainer();
        world.setChunkSupplier(LightingChunk::new);
        world.setGenerator(unit -> unit.modifier().fillHeight(0, 40, Block.GRASS_BLOCK));
        MinecraftServer.getGlobalEventHandler().addListener(AsyncPlayerConfigurationEvent.class, event -> {
            event.setSpawningInstance(world);
            event.getPlayer().setRespawnPoint(new Pos(0.5, 40, 0.5));
            event.getPlayer().setGameMode(GameMode.CREATIVE);
        });
        MinecraftServer.getGlobalEventHandler().addListener(ServerListPingEvent.class, event -> event.setStatus(Status.builder()
            .description(net.kyori.adventure.text.Component.text(settings.getProperty("motd", "Minestom")))
            .playerInfo(MinecraftServer.getConnectionManager().getOnlinePlayerCount(), slots).build()));

        // The panel stops a server with the command "stop" or with a signal. Both end up here.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Stopping server");
            // Save your players here.
        }, "starter-stop"));

        String address = settings.getProperty("server-ip", "").strip();
        server.start(address.isEmpty() ? "0.0.0.0" : address, Integer.parseInt(settings.getProperty("server-port", "25565")));

        String password = settings.getProperty("rcon.password", "");
        if (settings.getProperty("enable-rcon", "false").equals("true") && !password.isEmpty()) {
            new Rcon(address, Integer.parseInt(settings.getProperty("rcon.port", "25575")), password, line -> command(line, slots));
        }
        log.info("Done ({}s)! For help, type \"help\"", String.format(Locale.ROOT, "%.3f", (System.nanoTime() - begin) / 1e9));

        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in))) {
            for (String line; (line = in.readLine()) != null; ) if (!line.isBlank()) System.out.println(command(line, slots));
        } catch (IOException e) {
            log.warn("There is no console", e);
        }
    }

    /** What was typed in the panel, by a person or by the panel itself. */
    private static String command(String typed, int slots) {
        String line = typed.strip().replaceFirst("^/", "");
        switch (line) {
            case "stop" -> {
                new Thread(() -> System.exit(0), "starter-exit").start(); // so that the answer still gets out
                return "Stopping the server";
            }
            // The panel reads who is on from this, so it has to look as it does in Minecraft.
            case "list" -> {
                List<String> names = MinecraftServer.getConnectionManager().getOnlinePlayers().stream().map(Player::getUsername).toList();
                return "There are " + names.size() + " of a max of " + slots + " players online: " + String.join(", ", names);
            }
            // The panel asks Paper every few seconds how fast it runs. Without this the log fills up.
            case "tps", "mspt", "minecraft:tick query" -> {
                return "";
            }
            default -> {
                var commands = MinecraftServer.getCommandManager();
                commands.execute(commands.getConsoleSender(), line);
                return "";
            }
        }
    }
}
