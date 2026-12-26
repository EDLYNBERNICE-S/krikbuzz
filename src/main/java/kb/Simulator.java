package kb;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component
public class Simulator {
    private final BallStore store;
    private final Hub hub;
    Simulator(BallStore store, Hub hub) { this.store = store; this.hub = hub; }

    @Scheduled(fixedRate = 2000)
    public synchronized void tick() throws Exception {
        Ball last = store.last("demo");
        int game = last == null ? 1 : last.game(), inn = last == null ? 1 : last.innings();
        Score sc = Score.of(store.innings("demo", game, inn));
        boolean chased = inn == 2 && sc.runs() > Score.of(store.innings("demo", game, 1)).runs();
        if (sc.legalBalls() == 120 || sc.wickets() == 10 || chased) {
            if (inn == 1) inn = 2; else { inn = 1; game++; }
            sc = Score.of(store.innings("demo", game, inn));
        }
        var rnd = ThreadLocalRandom.current();
        String extra = rnd.nextInt(100) < 5 ? (rnd.nextBoolean() ? "wide" : "noball") : null;
        boolean wicket = extra == null && rnd.nextInt(100) < 5;
        int[] outcomes = {0,0,0,1,1,1,1,2,4,6};
        int runs = extra != null ? 1 : wicket ? 0 : outcomes[rnd.nextInt(outcomes.length)];
        int over = sc.legalBalls() / 6;
        hub.publish("demo", new Ball("ball", last == null ? 1 : last.seq() + 1, game, inn,
            over + 1, sc.legalBalls() % 6 + 1, "Batter " + sc.striker(),
            "Bowler " + (over % 5 + 1), runs, extra, wicket));
    }
}
