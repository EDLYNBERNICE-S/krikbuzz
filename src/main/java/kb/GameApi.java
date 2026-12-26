package kb;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/matches/{id}")
public class GameApi {
    record Pick(int innings, int over, String bucket) {}
    record Next(int game, int innings, int over) {}
    private static final List<String> BUCKETS = List.of("0-5", "6-10", "11+");
    private final JdbcTemplate db;
    private final BallStore store;
    private final Hub hub;
    private final Auth auth;
    private final Simulator sim;
    GameApi(JdbcTemplate db, BallStore store, Hub hub, Auth auth, Simulator sim) {
        this.db = db; this.store = store; this.hub = hub; this.auth = auth; this.sim = sim;
    }
    /** The only over open for predictions: the next one that has no ball yet. */
    @GetMapping("/next") Next next(@PathVariable String id) {
        Ball l = store.last(id);
        if (l == null) return new Next(1, 1, 1);
        Score s = Score.of(store.innings(id, l.game(), l.innings()));
        boolean done = s.legalBalls() == 120 || s.wickets() == 10
            || (l.innings() == 2 && s.runs() > Score.of(store.innings(id, l.game(), 1)).runs());
        int over = s.legalBalls() / 6 + 1;
        if (l.over() == over) over++;
        if (done || over > 20)
            return l.innings() == 1 ? new Next(l.game(), 2, 1) : new Next(l.game() + 1, 1, 1);
        return new Next(l.game(), l.innings(), over);
    }
    @PostMapping("/predictions") Map<String,Object> predict(@PathVariable String id, @RequestBody Pick p,
            @RequestHeader(value = "Authorization", required = false) String header) {
        var user = auth.require(header);
        int bucket = BUCKETS.indexOf(p.bucket());
        if (!id.equals("demo") || bucket < 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown match or bucket");
        // Same lock as publishing, so no ball can arrive between this check and the insert.
        synchronized (hub) {
            Next n = next(id);
            if (p.innings() != n.innings() || p.over() != n.over())
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That over is not open for predictions");
            try { db.update("INSERT INTO predictions VALUES(?,?,?,?,?,?)", id, n.game(), n.innings(), n.over(), user.id(), bucket); }
            catch (DuplicateKeyException e) { throw new ResponseStatusException(HttpStatus.CONFLICT, "You already predicted this over"); }
        }
        return Map.of("innings", p.innings(), "over", p.over(), "bucket", p.bucket());
    }
    @GetMapping("/leaderboard") Map<String,Object> leaderboard(@PathVariable String id) {
        Ball last = store.last(id);
        Map<String,Integer> points = new HashMap<>();
        Map<String,String> names = new HashMap<>();
        Map<String,List<Ball>> cache = new HashMap<>();
        for (var r : db.queryForList("SELECT p.*, u.name FROM predictions p JOIN users u ON u.id=p.user_id WHERE match_id=?", id)) {
            if (last == null) break;
            int game = (Integer) r.get("game"), inn = (Integer) r.get("innings"), over = (Integer) r.get("over_no");
            var balls = cache.computeIfAbsent(game + ":" + inn, k -> store.innings(id, game, inn))
                .stream().filter(b -> b.over() == over).toList();
            boolean movedOn = last.game() > game || (last.game() == game && last.innings() > inn);
            if (balls.isEmpty() || (!movedOn && balls.stream().filter(Ball::legal).count() < 6)) continue;
            int runs = balls.stream().mapToInt(Ball::runs).sum();
            int actual = runs <= 5 ? 0 : runs <= 10 ? 1 : 2;
            int diff = Math.abs(actual - (Integer) r.get("bucket"));
            String user = (String) r.get("user_id");
            names.put(user, (String) r.get("name"));
            points.merge(user, diff == 0 ? 10 : diff == 1 ? 3 : 0, Integer::sum);
        }
        var rows = points.entrySet().stream()
            .sorted(Map.Entry.<String,Integer>comparingByValue().reversed())
            .map(e -> Map.of("name", names.get(e.getKey()), "points", e.getValue())).toList();
        return Map.of("leaderboard", rows);
    }
    @PostMapping("/simulate") Map<String,Object> simulate(@PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String header) throws Exception {
        if (!auth.require(header).role().equals("admin"))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admins only");
        if (!id.equals("demo")) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown match");
        sim.tick();
        return Map.of("status", "ok");
    }
}
