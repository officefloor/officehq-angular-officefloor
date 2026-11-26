package net.officefloor.hq.app.user;

import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each user's locale, by user name ignoring case; a user never given one is en. */
@Repository
public class UserLocaleRepository {

    public static final String DEFAULT = "en";

    private final JdbcTemplate jdbc;

    public UserLocaleRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static String key(String user) {
        return user == null ? "" : user.trim().toLowerCase(Locale.ROOT);
    }

    public String find(String user) {
        List<String> l = jdbc.queryForList("SELECT locale FROM user_locale WHERE user_key = ?", String.class, key(user));
        return l.isEmpty() ? DEFAULT : l.get(0);
    }

    public void save(String user, String locale) {
        jdbc.update("MERGE INTO user_locale (user_key, locale) KEY (user_key) VALUES (?, ?)", key(user), locale);
    }
}
