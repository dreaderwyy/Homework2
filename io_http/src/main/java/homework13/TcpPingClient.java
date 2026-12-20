package homework13;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class TcpPingClient {
    public static String sendAndReceive(String host, int port, String message, int timeoutMs)
            throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            socket.setSoTimeout(timeoutMs);

            var reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            var writer = new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            writer.write(message + "\n");
            writer.flush();
            return reader.readLine();
        }
    }

    public static void main(String[] args) throws Exception {
        try (ServerSocket server = new ServerSocket()) {
            server.bind(new InetSocketAddress("127.0.0.1", 0));
            Thread thread = new Thread(() -> {
                try (Socket client = server.accept()) {
                    var in = new BufferedReader(
                            new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                    var out = new BufferedWriter(
                            new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8));
                    out.write("PONG: " + in.readLine() + "\n");
                    out.flush();
                } catch (IOException e) {
                    System.err.println(e.getMessage());
                }
            });
            thread.setDaemon(true);
            thread.start();

            System.out.println(sendAndReceive("127.0.0.1", server.getLocalPort(), "PING", 2000));
        }
    }
}
