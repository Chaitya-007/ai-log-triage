package triage;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.regex.*;

/** Asks an LLM to explain an alert. Falls back to plain text if no provider is set or the call fails. */
public class Summarizer {
    public enum Provider { NONE, GEMINI, OLLAMA, CLAUDE }

    private static final Pattern TEXT = Pattern.compile("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern RESPONSE = Pattern.compile("\"response\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Provider provider;
    private final String baseUrl, apiKey, model;

    public Summarizer(Provider provider, String baseUrl, String apiKey, String model) {
        this.provider = provider;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.model = model;
    }

    /** Free options first: GEMINI_API_KEY (Google AI Studio), then OLLAMA_MODEL (local), then ANTHROPIC_API_KEY. */
    public static Summarizer fromEnv() {
        String gemini = System.getenv("GEMINI_API_KEY");
        String ollama = System.getenv("OLLAMA_MODEL");
        String claude = System.getenv("ANTHROPIC_API_KEY");
        if (gemini != null && !gemini.isBlank()) {
            String m = System.getenv("GEMINI_MODEL");
            return new Summarizer(Provider.GEMINI, "https://generativelanguage.googleapis.com", gemini,
                    m == null ? "gemini-3.8-flash" : m);
        }
        if (ollama != null && !ollama.isBlank())
            return new Summarizer(Provider.OLLAMA, "http://localhost:11434", null, ollama);
        if (claude != null && !claude.isBlank())
            return new Summarizer(Provider.CLAUDE, "https://api.anthropic.com", claude, "claude-haiku-5-5");
        return new Summarizer(Provider.NONE, null, null, null);
    }

    public String summarize(Alert a) {
        String fallback = a.rule() + " from " + a.ip() + ". " + a.detail() + ".";
        if (provider == Provider.NONE) return fallback;
        String prompt = Json.escape("In two short sentences, explain this security alert and the next step: " + fallback);
        try {
            HttpRequest.Builder req = HttpRequest.newBuilder().timeout(Duration.ofSeconds(60))
                    .header("content-type", "application/json");
            String body;
            Pattern pattern = TEXT;
            switch (provider) {
                case GEMINI -> {
                    req.uri(URI.create(baseUrl + "/v1beta/models/" + model + ":generateContent"))
                       .header("x-goog-api-key", apiKey);
                    body = "{\"contents\":[{\"parts\":[{\"text\":\"" + prompt + "\"}]}]}";
                }
                case OLLAMA -> {
                    req.uri(URI.create(baseUrl + "/api/generate"));
                    body = "{\"model\":\"" + Json.escape(model) + "\",\"prompt\":\"" + prompt + "\",\"stream\":false}";
                    pattern = RESPONSE;
                }
                default -> {
                    req.uri(URI.create(baseUrl + "/v1/messages")).header("x-api-key", apiKey)
                       .header("anthropic-version", "2023-06-01");
                    body = "{\"model\":\"" + Json.escape(model) + "\",\"max_tokens\":1000,"
                         + "\"messages\":[{\"role\":\"user\",\"content\":\"" + prompt + "\"}]}";
                }
            }
            HttpResponse<String> response = client.send(
                    req.POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
            Matcher m = pattern.matcher(response.body());
            return response.statusCode() == 200 && m.find() ? Json.unescape(m.group(1)).trim() : fallback;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return fallback;
        } catch (Exception e) {
            return fallback;
        }
    }
}
