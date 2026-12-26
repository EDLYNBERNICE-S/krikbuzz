package kb;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
/** Any OpenAI-compatible provider: change LLM_URL, LLM_KEY and the model names. */
@Component
public class Llm {
    @Value("${LLM_URL:https://api.groq.com/openai/v1/chat/completions}") String url;
    @Value("${LLM_KEY:}") String key;
    @Value("${LLM_MODEL:openai/gpt-oss-120b}") String mainModel;
    @Value("${LLM_FAST_MODEL:openai/gpt-oss-20b}") String fastModel;
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json;
    Llm(ObjectMapper json) { this.json = json; }
    /** Empty on any failure, so every caller has to have a fallback. */
    Optional<String> ask(String model, String system, String user) {
        if (key.isBlank()) return Optional.empty();
        try {
            var body = Map.of("model", model, "temperature", 0, "messages", List.of(
                Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));
            var req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + key).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
            var res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) return Optional.empty();
            String text = json.readTree(res.body()).path("choices").path(0).path("message").path("content").asText("").strip();
            return text.isEmpty() ? Optional.empty() : Optional.of(text);
        } catch (Exception e) { return Optional.empty(); }
    }
}
