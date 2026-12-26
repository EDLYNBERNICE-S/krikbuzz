package kb;
import java.util.List;
/** Everything here is derived from stored balls, including who is on strike. */
public record Score(int runs, int wickets, int legalBalls, String overs, double runRate,
                    int striker, int nonStriker) {
    static Score of(List<Ball> balls) {
        int runs = 0, wickets = 0, legal = 0, s = 1, n = 2;
        for (Ball b : balls) {
            runs += b.runs();
            if (b.wicket()) { wickets++; s = wickets + 2; }
            else if (b.legal() && b.runs() % 2 == 1) { int t = s; s = n; n = t; }
            if (b.legal() && ++legal % 6 == 0) { int t = s; s = n; n = t; }
        }
        double rr = legal == 0 ? 0 : Math.round(runs * 600.0 / legal) / 100.0;
        return new Score(runs, wickets, legal, legal / 6 + "." + legal % 6, rr, s, n);
    }
}
