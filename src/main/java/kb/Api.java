package kb;
import java.util.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api")
public class Api {
    private final BallStore store;
    Api(BallStore store) { this.store = store; }
    @GetMapping("/health") Map<String,String> health() { return Map.of("status", "ok"); }
    @GetMapping("/matches") Map<String,Object> matches() {
        return Map.of("matches", List.of(Map.of("id", "demo", "name", "Demo Match", "status", "live")));
    }
    @GetMapping("/matches/{id}/balls") Map<String,Object> balls(@PathVariable String id,
            @RequestParam(defaultValue = "0") long since) {
        return Map.of("balls", store.since(id, since));
    }
    @GetMapping("/matches/{id}/score") Object score(@PathVariable String id) {
        Ball l = store.last(id);
        return Score.of(l == null ? List.of() : store.innings(id, l.game(), l.innings()));
    }
}
