import triage.*;
import java.net.URI;
import java.net.http.*;
import java.util.*;

public class Tests {
    static int passed = 0;
    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError("FAILED: " + name);
        passed++;
        System.out.println("PASS " + name);
    }
    static Event ev(int minute, String user, String outcome) {
        return Event.parse(String.format("2026-12-01T10:%02d:00Z,%s,10.0.0.9,LOGIN,%s", minute, user, outcome));
    }
    static List<Event> fails(int count, int gap) {
        List<Event> list = new ArrayList<>();
        for (int i = 0; i < count; i++) list.add(ev(i * gap, "amit", "FAIL"));
        return list;
    }
    static void reply(com.sun.net.httpserver.HttpExchange x, String json) throws java.io.IOException {
        byte[] b = json.getBytes();
        x.sendResponseHeaders(200, b.length);
        try (var o = x.getResponseBody()) { o.write(b); }
    }

    public static void main(String[] args) throws Exception {
        Detector d = new Detector();
        check(d.detect(fails(4, 0)).isEmpty(), "4 failures is normal");
        check(d.detect(fails(5, 1)).get(0).severity() == Alert.Severity.HIGH, "5 failures is HIGH");
        check(d.detect(fails(5, 3)).isEmpty(), "slow failures are ignored");
        List<Event> breach = fails(5, 0);
        breach.add(ev(1, "amit", "SUCCESS"));
        check(d.detect(breach).get(0).severity() == Alert.Severity.CRITICAL, "success after failures is CRITICAL");
        var spray = List.of(ev(0, "a", "FAIL"), ev(1, "b", "FAIL"), ev(2, "c", "FAIL"));
        check(d.detect(spray).get(0).rule().equals("Password spray"), "password spray");

        var alert = d.detect(fails(5, 1)).get(0);
        var fake = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        fake.createContext("/api/generate", x -> reply(x, "{\"response\":\"Mock Ollama.\"}"));
        fake.createContext("/v1beta", x -> reply(x, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Mock Gemini.\"}]}}]}"));
        fake.start();
        String url = "http://127.0.0.1:" + fake.getAddress().getPort();
        check(new Summarizer(Summarizer.Provider.OLLAMA, url, null, "llama3.2").summarize(alert).equals("Mock Ollama."), "Ollama response is parsed");
        check(new Summarizer(Summarizer.Provider.GEMINI, url, "k", "m").summarize(alert).equals("Mock Gemini."), "Gemini response is parsed");
        check(new Summarizer(Summarizer.Provider.OLLAMA, "http://127.0.0.1:1", null, "x").summarize(alert).startsWith("Brute force attempt"), "provider failure uses fallback");
        fake.stop(0);

        var server = new App(new Summarizer(Summarizer.Provider.NONE, null, null, null)).start(0);
        var uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/events");
        var bad = HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri)
                .POST(HttpRequest.BodyPublishers.ofString("junk")).build(), HttpResponse.BodyHandlers.ofString());
        check(bad.statusCode() == 400, "bad input returns 400");
        System.out.println(passed + " tests passed");
        System.exit(0);
    }
}
