package jarswap;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;

/** The earliest moment at which Paper runs code of a plugin: before worlds, before other plugins, and before the port is open. */
@SuppressWarnings("UnstableApiUsage")
public final class Loader implements PluginLoader {
    @Override
    public void classloader(PluginClasspathBuilder builder) {
        // custom.jar can be a Paper server too, which finds this same plugin in plugins/.
        if (System.getProperty(Swap.ACTIVE) != null) return;
        try {
            Swap.run();
        } catch (Throwable e) {
            // Carrying on would let players into a Paper world that nobody meant to open.
            System.err.println("[JarSwap] custom.jar can't be started, so the server stops");
            e.printStackTrace();
            System.err.flush();
            Runtime.getRuntime().halt(1);
        }
    }
}
