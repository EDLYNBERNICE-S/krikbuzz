package kb;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component
public class Commentary {
    private final BallStore store;
    private final JdbcTemplate db;
    private final Llm llm;
    private final Hub hub;
    private final AtomicBoolean busy = new AtomicBoolean();
    private volatile long done = -1;
    Commentary(BallStore store, JdbcTemplate db, Llm llm, Hub hub) {
        this.store = store; this.db = db; this.llm = llm; this.hub = hub;
    }
    /** Runs on its own thread, so a slow model never delays a ball. */
    @Scheduled(fixedDelay = 3000)
    void tick() {
        if (!busy.compareAndSet(false, true)) return;
        Thread.ofVirtual().start(() -> { try { write(); } finally { busy.set(false); } });
    }
    private void write() {
        Ball last = store.last("demo");
        if (last == null) return;
        if (done < 0) done = last.seq();
        var balls = store.since("demo", done);
        if (balls.size() < 6) return;
        var facts = new StringBuilder();
        for (Ball b : balls) facts.append(plain(b)).append('\n');
        // Spend quota only when somebody is watching.
        String[] lines = !hub.hasViewers("demo") ? new String[0] : llm.ask(llm.fastModel,
            "Write one short lively cricket commentary line per input line, in the same order. Use only the facts given. No numbering, and no numbers except inside player names.",
            facts.toString()).map(t -> t.split("\\R+")).orElse(new String[0]);
        for (int i = 0; i < balls.size(); i++) {
            Ball b = balls.get(i);
            // A wrong line count or any digit from the model means we use our own sentence.
            boolean safe = lines.length == balls.size() && lines[i].length() <= 300 && !Pattern.compile("\\d").matcher(lines[i].replace(b.batter(), "").replace(b.bowler(), "")).find();
            String text = safe ? lines[i] : plain(b);
            db.update("INSERT INTO commentary VALUES('demo',?,?)", b.seq(), text);
            hub.send("demo", Map.of("type", "commentary", "seq", b.seq(), "text", text));
            done = b.seq();
        }
    }
    private static String plain(Ball b) {
        String what = b.wicket() ? "OUT!" : b.extra() != null ? b.extra() + ", one extra run"
            : b.runs() == 0 ? "no run" : b.runs() == 4 ? "FOUR!" : b.runs() == 6 ? "SIX!" : b.runs() + " run(s)";
        return b.bowler() + " to " + b.batter() + ": " + what;
    }
}
