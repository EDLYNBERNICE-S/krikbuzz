package kb;
public record Ball(String type, long seq, int game, int innings, int over, int ball,
                   String batter, String bowler, int runs, String extra, boolean wicket) {
    boolean legal() { return extra == null; }
}
