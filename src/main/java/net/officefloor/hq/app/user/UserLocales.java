package net.officefloor.hq.app.user;

import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Each user's locale, by user name: en unless chosen. */
@Repository
public class UserLocales {

    /** The locales a user may choose. */
    public static final Set<String> LOCALES = Set.of("en", "de");

    /** The locale of a user who never chose one. */
    public static final String DEFAULT = "en";

    private final JdbcTemplate jdbc;

    @Autowired
    public UserLocales(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The user's locale; en when never chosen. */
    public String get(String user) {
        List<String> r = jdbc.queryForList("SELECT locale FROM user_locale WHERE user_name = ?", String.class, user);
        return r.isEmpty() ? DEFAULT : r.get(0);
    }

    /** Save the user's locale. */
    public synchronized void set(String user, String locale) {
        if (jdbc.update("UPDATE user_locale SET locale = ? WHERE user_name = ?", locale, user) == 0) {
            jdbc.update("INSERT INTO user_locale (user_name, locale) VALUES (?, ?)", user, locale);
        }
    }
}
