package net.officefloor.hq.app.locale;

import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each user's locale. A user who never chose one has en. */
@Repository
public class LocaleRepository {

    /** The locales a user may choose. */
    public static final Set<String> LOCALES = Set.of("en", "de");

    /** The locale of a user who never chose one. */
    public static final String DEFAULT = "en";

    private final JdbcTemplate jdbc;

    public LocaleRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The user's locale. */
    public String locale(String user) {
        List<String> found = jdbc.queryForList("SELECT locale FROM user_locale WHERE user_name = ?", String.class, user);
        return found.isEmpty() ? DEFAULT : found.get(0);
    }

    /** Save the user's locale. */
    public void save(String user, String locale) {
        jdbc.update("MERGE INTO user_locale (user_name, locale) KEY (user_name) VALUES (?, ?)", user, locale);
    }
}
