package kb;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/auth")
public class Auth {
    public record User(String id, String email, String name, String role) {}
    record Creds(String email, String password, String name) {}
    private final JdbcTemplate db;
    private final SecureRandom random = new SecureRandom();
    @Value("${ADMIN_EMAIL:}") String adminEmail;
    @Value("${ADMIN_PASSWORD:}") String adminPassword;
    Auth(JdbcTemplate db) { this.db = db; }

    @EventListener(ApplicationReadyEvent.class)
    void seedAdmin() {
        if (adminEmail.isBlank() || adminPassword.isBlank()) return;
        try { create(adminEmail.toLowerCase(), "Admin", "admin", adminPassword); }
        catch (DuplicateKeyException exists) { /* already seeded */ }
    }
    /** Signup can only ever create fans. */
    @PostMapping("/signup") Map<String,Object> signup(@RequestBody Creds c) {
        if (c.email() == null || !c.email().contains("@") || c.password() == null
                || c.password().length() < 6 || c.name() == null || c.name().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email, name and a password of 6+ characters are required");
        try { return session(create(c.email().toLowerCase(), c.name(), "fan", c.password())); }
        catch (DuplicateKeyException e) { throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered"); }
    }
    @PostMapping("/login") Map<String,Object> login(@RequestBody Creds c) {
        if (c.email() != null && c.password() != null) {
            var rows = db.queryForList("SELECT * FROM users WHERE email=?", c.email().toLowerCase());
            if (!rows.isEmpty()) {
                var r = rows.get(0);
                String[] stored = ((String) r.get("pass_hash")).split(":");
                byte[] salt = Base64.getDecoder().decode(stored[0]);
                if (hash(c.password(), salt).equals(stored[1]))
                    return session(new User((String) r.get("id"), (String) r.get("email"),
                        (String) r.get("name"), (String) r.get("role")));
            }
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password");
    }
    User require(String header) {
        if (header != null && header.startsWith("Bearer ")) {
            var users = db.query("SELECT u.* FROM users u JOIN sessions s ON s.user_id=u.id WHERE s.token=? AND s.expires>?",
                (r, i) -> new User(r.getString("id"), r.getString("email"), r.getString("name"), r.getString("role")),
                header.substring(7), System.currentTimeMillis());
            if (!users.isEmpty()) return users.get(0);
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Log in first");
    }
    private User create(String email, String name, String role, String password) {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        User u = new User(UUID.randomUUID().toString(), email, name, role);
        db.update("INSERT INTO users VALUES(?,?,?,?,?)", u.id(), email, name, role,
            Base64.getEncoder().encodeToString(salt) + ":" + hash(password, salt));
        return u;
    }
    private Map<String,Object> session(User u) {
        byte[] b = new byte[32];
        random.nextBytes(b);
        String token = HexFormat.of().formatHex(b);
        db.update("INSERT INTO sessions VALUES(?,?,?)", token, u.id(), System.currentTimeMillis() + 7L * 86_400_000);
        return Map.of("token", token, "user", u);
    }
    private static String hash(String password, byte[] salt) {
        try {
            var spec = new PBEKeySpec(password.toCharArray(), salt, 210_000, 256);
            var key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec);
            return Base64.getEncoder().encodeToString(key.getEncoded());
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
