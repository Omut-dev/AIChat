package omut.aichat.support;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class StubHttpServer implements AutoCloseable {

    private final ServerSocket serverSocket;

    private final ExecutorService executor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "stub-http");
        t.setDaemon(true);
        return t;
    });

    private final Map<String, Response> routes = new ConcurrentHashMap<>();

    private volatile boolean running = true;

    private record Response(int status, String body) {}

    public StubHttpServer() throws IOException {
        this.serverSocket = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        executor.submit(this::acceptLoop);
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + port();
    }

    public void route(int status, String body) {
        routes.put("/api/tags", new Response(status, body));
    }

    public void route(int status) {
        route(status, "");
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                executor.submit(() -> handle(socket));
            } catch (IOException ignored) {
            }
        }
    }

    private void handle(Socket socket) {
        try (socket) {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));

            String requestLine = reader.readLine();
            if (requestLine == null) {
                return;
            }

            String path = requestLine.split(" ")[1];
            int q = path.indexOf('?');
            if (q >= 0) {
                path = path.substring(0, q);
            }

            Response resp = routes.get(path);
            if (resp == null) {
                resp = new Response(404, "");
            }

            byte[] bodyBytes = resp.body().getBytes(StandardCharsets.UTF_8);

            String statusLine = "HTTP/1.1 " + resp.status() + " " + reason(resp.status()) + "\r\n";
            String headers =
                    "Content-Type: application/json\r\n" +
                            "Content-Length: " + bodyBytes.length + "\r\n" +
                            "Connection: close\r\n" +
                            "\r\n";

            OutputStream out = socket.getOutputStream();
            out.write(statusLine.getBytes(StandardCharsets.US_ASCII));
            out.write(headers.getBytes(StandardCharsets.US_ASCII));
            out.write(bodyBytes);
            out.flush();
        } catch (IOException ignored) {
        }
    }

    private static String reason(int status) {
        return switch (status) {
            case 200 -> "OK";
            case 404 -> "Not Found";
            case 500 -> "Internal Server Error";
            default -> "Status";
        };
    }

    @Override
    public void close() {
        running = false;

        try {
            serverSocket.close();
        } catch (IOException ignored) {
        }

        executor.shutdownNow();
    }
}