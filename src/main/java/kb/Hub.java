package kb;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.concurrent.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** Replay and publish share one lock, so a client sees no gap and no duplicate. */
@Configuration @EnableWebSocket
public class Hub extends TextWebSocketHandler implements WebSocketConfigurer {
    private record Client(String match, BlockingQueue<String> queue, Thread sender) {}
    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private final BallStore store;
    private final ObjectMapper json;
    Hub(BallStore store, ObjectMapper json) { this.store = store; this.json = json; }

    public void registerWebSocketHandlers(WebSocketHandlerRegistry r) {
        r.addHandler(this, "/ws").setAllowedOriginPatterns("*");
    }
    @Override
    public synchronized void afterConnectionEstablished(WebSocketSession s) throws Exception {
        var q = UriComponentsBuilder.fromUri(s.getUri()).build().getQueryParams();
        String match = q.getFirst("matchId");
        if (match == null) { s.close(CloseStatus.BAD_DATA); return; }
        long since = Long.parseLong(q.getFirst("since") == null ? "0" : q.getFirst("since"));
        var queue = new LinkedBlockingQueue<String>(10_000);
        for (Ball b : store.since(match, since)) {
            if (!queue.offer(json.writeValueAsString(b))) { break; }
        }
        // A replay larger than the queue closes the socket after the first batch; the client resumes.
        boolean truncated = queue.remainingCapacity() == 0;
        var sender = Thread.ofVirtual().unstarted(() -> {
            try {
                while (s.isOpen()) {
                    s.sendMessage(new TextMessage(queue.take()));
                    if (truncated && queue.isEmpty()) s.close(CloseStatus.SERVICE_RESTARTED);
                }
            } catch (Exception e) { drop(s); }
        });
        if (!truncated) clients.put(s.getId(), new Client(match, queue, sender));
        sender.start();
    }
    /** Saves first, then queues. Queuing never blocks, so a slow phone cannot delay others. */
    synchronized void publish(String match, Ball b) throws Exception {
        store.save(match, b);
        String msg = json.writeValueAsString(b);
        for (var e : clients.entrySet()) {
            Client c = e.getValue();
            if (c.match().equals(match) && !c.queue().offer(msg)) {
                clients.remove(e.getKey());
                c.sender().interrupt();
            }
        }
    }
    /** Chat and commentary: live only, never replayed. */
    synchronized void send(String match, Object message) {
        try {
            String msg = json.writeValueAsString(message);
            for (Client c : clients.values()) if (c.match().equals(match)) c.queue().offer(msg);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    boolean hasViewers(String match) { return clients.values().stream().anyMatch(c -> c.match().equals(match)); }
    private void drop(WebSocketSession s) {
        clients.remove(s.getId());
        try { s.close(); } catch (Exception ignored) {}
    }
    @Override
    public void afterConnectionClosed(WebSocketSession s, CloseStatus status) {
        Client c = clients.remove(s.getId());
        if (c != null) c.sender().interrupt();
    }
}
