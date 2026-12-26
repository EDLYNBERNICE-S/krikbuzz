package kb;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
@Repository
public class BallStore {
    private final JdbcTemplate db;
    private static final RowMapper<Ball> MAP = (r, i) -> new Ball("ball", r.getLong("seq"),
        r.getInt("game"), r.getInt("innings"), r.getInt("over_no"), r.getInt("ball_no"),
        r.getString("batter"), r.getString("bowler"), r.getInt("runs"),
        r.getString("extra"), r.getBoolean("wicket"));
    BallStore(JdbcTemplate db) { this.db = db; }
    void save(String m, Ball b) {
        db.update("INSERT INTO balls VALUES(?,?,?,?,?,?,?,?,?,?,?)", m, b.seq(), b.game(), b.innings(),
            b.over(), b.ball(), b.batter(), b.bowler(), b.runs(), b.extra(), b.wicket());
    }
    List<Ball> since(String m, long seq) {
        return db.query("SELECT * FROM balls WHERE match_id=? AND seq>? ORDER BY seq", MAP, m, seq);
    }
    Ball last(String m) {
        var l = db.query("SELECT * FROM balls WHERE match_id=? ORDER BY seq DESC LIMIT 1", MAP, m);
        return l.isEmpty() ? null : l.get(0);
    }
    List<Ball> innings(String m, int game, int innings) {
        return db.query("SELECT * FROM balls WHERE match_id=? AND game=? AND innings=? ORDER BY seq",
            MAP, m, game, innings);
    }
}
