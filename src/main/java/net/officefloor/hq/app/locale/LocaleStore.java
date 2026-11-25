package net.officefloor.hq.app.locale;

import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each user's display locale; a user who never chose one has the default, en. */
@Repository
public class LocaleStore {

    public static final String DEFAULT = "en";
    public static final Set<String> LOCALES = Set.of("en", "de");

    private final JdbcTemplate jdbc;

    public LocaleStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The user's locale (en unless chosen). */
    public String of(String user) {
        List<String> found = jdbc.queryForList("SELECT locale FROM user_locale WHERE user_name = ?", String.class, user);
        return found.isEmpty() ? DEFAULT : found.get(0);
    }

    /** Save the user's locale. */
    public void set(String user, String locale) {
        int n = jdbc.update("UPDATE user_locale SET locale = ? WHERE user_name = ?", locale, user);
        if (n == 0) jdbc.update("INSERT INTO user_locale (user_name, locale) VALUES (?, ?)", user, locale);
    }
}
