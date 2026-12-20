package homework13;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public class HttpFileDownloader {
    public static long download(String url, Path target) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();

            HttpResponse<InputStream> response = client.send(request, BodyHandlers.ofInputStream());
            try (InputStream input = response.body()) {
                if (response.statusCode() != 200) {
                    return -1;
                }
                if (target.getParent() != null) {
                    Files.createDirectories(target.getParent());
                }
                try (OutputStream output = Files.newOutputStream(target)) {
                    return input.transferTo(output);
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/data.bin", exchange -> {
            byte[] data = new byte[128 * 1024];
            exchange.sendResponseHeaders(200, data.length);
            try (var out = exchange.getResponseBody()) {
                out.write(data);
            }
        });
        server.createContext("/missing", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });

        Path directory = Files.createTempDirectory("downloads");
        Path dst = directory.resolve("data.bin");
        Path missingDst = directory.resolve("missing.bin");
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            System.out.println("200 -> скачано байт: " + download(base + "/data.bin", dst));
            long res404 = download(base + "/missing", missingDst);
            System.out.println("404 -> " + res404 + ", файл создан: " + Files.exists(missingDst));
        } finally {
            server.stop(0);
            Files.deleteIfExists(dst);
            Files.deleteIfExists(missingDst);
            Files.deleteIfExists(directory);
        }
    }
}
