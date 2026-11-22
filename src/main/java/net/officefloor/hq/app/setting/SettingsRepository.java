package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.officefloor.hq.app.claim.Dues;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for a sheet's settings (by key) and the roles assigned to user names on it. */
@Repository
public class SettingsRepository {

    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    /** The floor a sheet starts with. */
    public static final String DEFAULT_FLOOR = "1.00";
    public static final String TERMS = "terms";
    /** The terms (days) a sheet starts with. */
    public static final int DEFAULT_TERMS = 14;
    /** The grades that may have terms of their own (setting terms-<grade>). */
    public static final List<String> GRADES = List.of("A", "B", "C");

    /** The key of a grade's own terms. */
    public static String termsKey(String grade) {
        return TERMS + "-" + grade;
    }

    public static final String LATE_PCT = "late-pct";
    /** The late percent a sheet starts with. */
    public static final String DEFAULT_LATE_PCT = "0.00";

    /** The date from which claims round half to even (before it, half up); blank: the sheet's today. */
    public static final String POLICY_DATE = "policy-date";

    /** The date from which (the sheet's today on or after it) an opened claim is numbered within its period; blank: off. */
    public static final String PERIOD_NUMBERING_FROM = "period-numbering-from";

    /** The most a person's due-total can be (two decimals); blank: no cap. */
    public static final String CAP = "cap";

    private final JdbcTemplate jdbc;

    public SettingsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The setting's value (empty: blank). */
    public Optional<String> get(String sheetId, String key) {
        return jdbc.query("SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, n) -> rs.getString(1), sheetId, key).stream().findFirst();
    }

    /** Set the setting (blank removes it). */
    public void set(String sheetId, String key, String value) {
        jdbc.update("DELETE FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?", sheetId, key);
        if (value != null && !value.isEmpty()) {
            jdbc.update("INSERT INTO sheet_setting (sheet_id, setting_key, setting_value) VALUES (?, ?, ?)",
                    sheetId, key, value);
        }
    }

    /** The clerk limit (empty: no limit). */
    public Optional<BigDecimal> clerkLimit(String sheetId) {
        return get(sheetId, CLERK_LIMIT).map(BigDecimal::new);
    }

    /** The cap: the most a person's due-total can be (empty: no cap). */
    public Optional<BigDecimal> cap(String sheetId) {
        return get(sheetId, CAP).map(BigDecimal::new);
    }

    /** The floor: the least a claim's live due can be (1.00 until changed). */
    public BigDecimal floor(String sheetId) {
        return new BigDecimal(get(sheetId, FLOOR).orElse(DEFAULT_FLOOR));
    }

    /** The terms: the days after its date by which a claim is due (14 until changed). */
    public int terms(String sheetId) {
        return get(sheetId, TERMS).map(Integer::parseInt).orElse(DEFAULT_TERMS);
    }

    /** The terms of a grade: its own (terms-<grade>) when set, else the sheet's terms. */
    public int termsFor(String sheetId, String grade) {
        return get(sheetId, termsKey(grade)).map(Integer::parseInt).orElseGet(() -> terms(sheetId));
    }

    /** A claim's due-by as fixed when it is created: its date plus the terms of its person's grade on that date. */
    public LocalDate dueBy(String sheetId, String grade, LocalDate date) {
        return date.plusDays(termsFor(sheetId, grade));
    }

    /** The late percent: charged on an overdue claim's figure for every full 30 days (0.00 until changed). */
    public BigDecimal latePct(String sheetId) {
        return new BigDecimal(get(sheetId, LATE_PCT).orElse(DEFAULT_LATE_PCT));
    }

    /** The policy date as set (empty: blank, so the sheet's today). */
    public Optional<LocalDate> policyDate(String sheetId) {
        return get(sheetId, POLICY_DATE).map(LocalDate::parse);
    }

    /** The period numbering from-date as set (empty: blank, so off). */
    public Optional<LocalDate> periodNumberingFrom(String sheetId) {
        return get(sheetId, PERIOD_NUMBERING_FROM).map(LocalDate::parse);
    }

    /** What makes the late charge on the sheet as of {@code today}. */
    public Dues.Late late(String sheetId, LocalDate today) {
        return new Dues.Late(terms(sheetId), today, latePct(sheetId), policyDate(sheetId).orElse(today));
    }

    /** Every setting on the sheet, by key; one not set is absent. */
    public Map<String, String> all(String sheetId) {
        Map<String, String> m = new LinkedHashMap<>();
        jdbc.query("SELECT setting_key, setting_value FROM sheet_setting WHERE sheet_id = ? ORDER BY setting_key",
                rs -> {
                    m.put(rs.getString(1), rs.getString(2));
                }, sheetId);
        return m;
    }

    /** The user's role on the sheet: clerk when none is assigned. */
    public Role roleOf(String sheetId, String user) {
        return jdbc.query("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?",
                (rs, n) -> Role.parse(rs.getString(1)).orElse(Role.CLERK), sheetId, user)
                .stream().findFirst().orElse(Role.CLERK);
    }

    /** Assign (insert or replace) the user's role on the sheet. */
    public void setRole(String sheetId, String user, Role role) {
        jdbc.update("DELETE FROM sheet_role WHERE sheet_id = ? AND user_name = ?", sheetId, user);
        jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role) VALUES (?, ?, ?)", sheetId, user, role.label());
    }

    /** The roles assigned on the sheet, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, n) -> new RoleResponse(rs.getString(1), rs.getString(2)), sheetId);
    }
}
