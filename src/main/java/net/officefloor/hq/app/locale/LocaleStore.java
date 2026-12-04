package net.officefloor.hq.app.locale;

import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The locale each user sees a sheet's figures in, per sheet and per user; en unless chosen. */
@Service
public class LocaleStore {

    /** The locale a user has until they choose another. */
    public static final String DEFAULT = "en";

    /** The locales a user may choose. */
    public static final Set<String> LOCALES = Set.of("en", "de");

    private final JdbcTemplate jdbc;

    public LocaleStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The user's locale on the sheet; en when they never chose one. */
    public String localeOf(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT locale FROM user_locale WHERE sheet_id = ? AND user_name = ?", String.class, sheetId, user);
        return found.isEmpty() ? DEFAULT : found.get(0);
    }

    /** Save the user's locale on the sheet. */
    public void save(String sheetId, String user, String locale) {
        jdbc.update("MERGE INTO user_locale (sheet_id, user_name, locale) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, locale);
    }

    /** Remove every saved locale (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM user_locale");
    }
}
