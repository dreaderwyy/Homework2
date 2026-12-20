package homework13;

import com.sun.net.httpserver.HttpServer;

import java.io.BufferedWriter;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;

public class EndpointHealthChecker {
    public static void checkAll(List<String> urls, Path logFile) throws IOException, InterruptedException {
        if (logFile.getParent() != null) {
            Files.createDirectories(logFile.getParent());
        }

        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
             BufferedWriter writer = Files.newBufferedWriter(logFile, StandardCharsets.UTF_8,
                     StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            for (String url : urls) {
                String result = checkEndpoint(client, url);
                writer.write(url + " -> " + result);
                writer.newLine();
            }
        }
    }

    private static String checkEndpoint(HttpClient client, String url) throws InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(3))
                .GET()
                .build();

        try {
            int code = client.send(request, BodyHandlers.discarding()).statusCode();
            if (code >= 200 && code < 300) {
                return "UP (" + code + ")";
            }
            return "DOWN (" + code + ")";
        } catch (HttpTimeoutException e) {
            return "TIMEOUT";
        } catch (IOException e) {
            return "ERROR";
        }
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", exchange -> {
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.createContext("/fail", exchange -> {
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });
        server.createContext("/slow", exchange -> {
            try {
                Thread.sleep(4000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });

        int closedPort;
        try (ServerSocket socket = new ServerSocket()) {
            socket.bind(new InetSocketAddress("127.0.0.1", 0));
            closedPort = socket.getLocalPort();
        }

        Path directory = Files.createTempDirectory("logs");
        Path log = directory.resolve("health.log");
        server.start();
        try {
            int port = server.getAddress().getPort();
            List<String> urls = List.of(
                    "http://127.0.0.1:" + port + "/ok",
                    "http://127.0.0.1:" + port + "/fail",
                    "http://127.0.0.1:" + port + "/slow",
                    "http://127.0.0.1:" + closedPort + "/down"
            );
            checkAll(urls, log);
            System.out.println(Files.readString(log, StandardCharsets.UTF_8));
        } finally {
            server.stop(0);
            Files.deleteIfExists(log);
            Files.deleteIfExists(directory);
        }
    }
}
