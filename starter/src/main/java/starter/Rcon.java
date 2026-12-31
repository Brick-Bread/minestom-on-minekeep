package starter;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.function.UnaryOperator;

/** Minecraft's remote console, which MineKeep's panel uses to see who is on, to type commands and to stop the server. */
final class Rcon {
    private static final int LOGIN = 3, COMMAND = 2, ANSWER = 0, LARGEST = 4096;

    private final byte[] password;
    private final UnaryOperator<String> commands;

    Rcon(String address, int port, String password, UnaryOperator<String> commands) throws IOException {
        this.password = password.getBytes(StandardCharsets.UTF_8);
        this.commands = commands;
        ServerSocket server = address.isEmpty() ? new ServerSocket(port) : new ServerSocket(port, 50, InetAddress.getByName(address));
        Thread.ofPlatform().daemon().name("starter-rcon").start(() -> {
            while (true) {
                try {
                    Socket socket = server.accept();
                    Thread.ofVirtual().start(() -> talk(socket));
                } catch (IOException e) {
                    return;
                }
            }
        });
    }

    private void talk(Socket socket) {
        boolean known = false;
        try (socket) {
            DataInputStream in = new DataInputStream(socket.getInputStream());
            while (true) {
                int length = Integer.reverseBytes(in.readInt());
                if (length < 10 || length > LARGEST) return;
                ByteBuffer packet = ByteBuffer.wrap(in.readNBytes(length)).order(ByteOrder.LITTLE_ENDIAN);
                if (packet.limit() < length) return;
                int id = packet.getInt(), type = packet.getInt();
                byte[] text = new byte[length - 10];
                packet.get(text);
                if (type == LOGIN) {
                    known = MessageDigest.isEqual(text, password);
                    send(socket, known ? id : -1, COMMAND, new byte[0]);
                    if (!known) return;
                } else if (type == COMMAND && known) {
                    byte[] answer = commands.apply(new String(text, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
                    int from = 0;
                    do {
                        int to = Math.min(answer.length, from + LARGEST);
                        send(socket, id, ANSWER, Arrays.copyOfRange(answer, from, to));
                        from = to;
                    } while (from < answer.length);
                } else send(socket, id, ANSWER, "Unknown request".getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException | RuntimeException e) {
            // They hung up.
        }
    }

    private static void send(Socket socket, int id, int type, byte[] text) throws IOException {
        ByteBuffer packet = ByteBuffer.allocate(text.length + 14).order(ByteOrder.LITTLE_ENDIAN);
        packet.putInt(text.length + 10).putInt(id).putInt(type).put(text).putShort((short) 0);
        socket.getOutputStream().write(packet.array());
    }
}
