package triage;
import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/** REST API: POST /events, GET /alerts[?severity=HIGH], GET /health */
public class App {
    private final List<Alert> store = new CopyOnWriteArrayList<>();
    private final Detector detector = new Detector();
    private final Summarizer summarizer;

    public App(Summarizer summarizer) { this.summarizer = summarizer; }

    public HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/health", x -> reply(x, 200, "{\"status\":\"UP\"}"));
        server.createContext("/events", this::events);
        server.createContext("/alerts", this::alerts);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        return server;
    }

    private void events(HttpExchange x) throws IOException {
        if (!x.getRequestMethod().equals("POST")) { reply(x, 405, "{\"error\":\"Use POST\"}"); return; }
        String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        try {
            List<Event> events = body.lines().filter(l -> !l.isBlank()).map(Event::parse).toList();
            List<Alert> found = detector.detect(events).stream()
                    .map(a -> a.withSummary(summarizer.summarize(a))).toList();
            store.addAll(found);
            reply(x, 201, toJson(found));
        } catch (RuntimeException e) {
            reply(x, 400, "{\"error\":\"" + Json.escape(String.valueOf(e.getMessage())) + "\"}");
        }
    }

    private void alerts(HttpExchange x) throws IOException {
        if (!x.getRequestMethod().equals("GET")) { reply(x, 405, "{\"error\":\"Use GET\"}"); return; }
        String q = x.getRequestURI().getQuery();
        List<Alert> result = store.stream()
                .filter(a -> q == null || q.equalsIgnoreCase("severity=" + a.severity()))
                .sorted(Comparator.comparing(Alert::severity)).toList();
        reply(x, 200, toJson(result));
    }

    private static String toJson(List<Alert> list) {
        return list.stream().map(Alert::toJson).collect(Collectors.joining(",", "[", "]"));
    }

    private static void reply(HttpExchange x, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        x.sendResponseHeaders(status, bytes.length);
        try (var out = x.getResponseBody()) { out.write(bytes); }
    }

    public static void main(String[] args) throws IOException {
        new App(Summarizer.fromEnv()).start(8080);
        System.out.println("Running on http://localhost:8080");
    }
}
