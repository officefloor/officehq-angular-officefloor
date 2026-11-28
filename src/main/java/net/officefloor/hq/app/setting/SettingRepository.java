package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's roles per user name and its settings per key. */
@Repository
public class SettingRepository {
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    public static final String TERMS = "terms";
    public static final String LATE_PCT = "late-pct";
    public static final String POLICY_DATE = "policy-date";
    public static final String CAP = "cap";
    /** The grades that may have their own terms (terms-&lt;grade&gt;). */
    public static final List<String> GRADES = List.of("A", "B", "C");
    public static final String PERIOD_NUMBERING_FROM = "period-numbering-from";
    /** The late percent of a sheet that never set one. */
    public static final BigDecimal DEFAULT_LATE_PCT = new BigDecimal("0.00");
    /** The terms (days) of a sheet that never set them. */
    public static final int DEFAULT_TERMS = 14;
    /** The floor of a sheet that never set one. */
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");

    private final JdbcTemplate jdbc;

    public SettingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's assigned roles, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, n) -> new RoleResponse(rs.getString(1), rs.getString(2)), sheetId);
    }

    /** A user's role on the sheet: clerk unless assigned otherwise. */
    public String role(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?", String.class, sheetId, user);
        return found.isEmpty() ? "clerk" : found.get(0);
    }

    public void setRole(String sheetId, String user, String role) {
        jdbc.update("MERGE INTO sheet_role (sheet_id, user_name, role) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, role);
    }

    /** A setting's value, or null when it is not set. */
    public String get(String sheetId, String key) {
        List<String> found = jdbc.queryForList(
                "SELECT setting_val FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?", String.class,
                sheetId, key);
        return found.isEmpty() ? null : found.get(0);
    }

    public void set(String sheetId, String key, String value) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_val) KEY (sheet_id, setting_key) VALUES (?, ?, ?)",
                sheetId, key, value);
    }

    /** The clerk limit, or null for no limit. */
    public BigDecimal clerkLimit(String sheetId) {
        String v = get(sheetId, CLERK_LIMIT);
        return v == null || v.isEmpty() ? null : new BigDecimal(v);
    }

    /** The floor (two decimals): a claim's live due is at least this. 1.00 until set. */
    public BigDecimal floor(String sheetId) {
        String v = get(sheetId, FLOOR);
        return v == null || v.isEmpty() ? DEFAULT_FLOOR : new BigDecimal(v).setScale(2);
    }

    /** The cap (two decimals): a person's due-total is at most this; null when blank (no cap). */
    public BigDecimal cap(String sheetId) {
        String v = get(sheetId, CAP);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    /** The late percent (two decimals): an overdue claim gains it for every full 30 days overdue. 0.00 until set. */
    public BigDecimal latePct(String sheetId) {
        String v = get(sheetId, LATE_PCT);
        return v == null || v.isEmpty() ? DEFAULT_LATE_PCT : new BigDecimal(v).setScale(2);
    }

    /** The policy date as set (yyyy-mm-dd), or null when blank (then it is the sheet's today). */
    public String policyDateSet(String sheetId) {
        String v = get(sheetId, POLICY_DATE);
        return v == null || v.isEmpty() ? null : v;
    }

    /**
     * The policy date in force: as set, else the sheet's {@code today}. A claim dated before it rounds
     * half up; one dated on or after it rounds half to even.
     */
    public java.time.LocalDate policyDate(String sheetId, java.time.LocalDate today) {
        String v = policyDateSet(sheetId);
        return v == null ? today : java.time.LocalDate.parse(v);
    }

    /** The period numbering from-date as set (yyyy-mm-dd), or null when blank (period numbering off). */
    public String periodNumberingFromSet(String sheetId) {
        String v = get(sheetId, PERIOD_NUMBERING_FROM);
        return v == null || v.isEmpty() ? null : v;
    }

    /** The period numbering from-date, or null when off. */
    public java.time.LocalDate periodNumberingFrom(String sheetId) {
        String v = periodNumberingFromSet(sheetId);
        return v == null ? null : java.time.LocalDate.parse(v);
    }

    /** The terms in days: a claim's due-by is its date plus these. 14 until set. */
    public int terms(String sheetId) {
        String v = get(sheetId, TERMS);
        return v == null || v.isEmpty() ? DEFAULT_TERMS : Integer.parseInt(v);
    }

    /** Each grade's own terms in days, by grade; a grade without its own is absent (it uses the sheet's terms). */
    public java.util.Map<String, Integer> gradeTerms(String sheetId) {
        java.util.Map<String, Integer> m = new java.util.TreeMap<>();
        for (String g : GRADES) {
            String v = get(sheetId, TERMS + "-" + g);
            if (v != null && !v.isEmpty()) m.put(g, Integer.parseInt(v));
        }
        return m;
    }
}
