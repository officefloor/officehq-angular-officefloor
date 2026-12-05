package net.officefloor.hq.app.locale;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each user's locale (en when never chosen). */
@Repository
public class LocaleRepository {

    private final JdbcTemplate jdbc;

    public LocaleRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The user's locale; en when never chosen. */
    public String find(String user) {
        List<String> found = jdbc.queryForList("SELECT locale FROM user_locale WHERE user_name = ?", String.class, user);
        return found.isEmpty() ? UserLocale.DEFAULT : found.get(0);
    }

    /** Saves the user's locale. */
    public void save(String user, String locale) {
        if (jdbc.update("UPDATE user_locale SET locale = ? WHERE user_name = ?", locale, user) == 0) {
            jdbc.update("INSERT INTO user_locale (user_name, locale) VALUES (?, ?)", user, locale);
        }
    }
}
