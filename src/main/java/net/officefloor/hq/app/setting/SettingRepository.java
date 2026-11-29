package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for a sheet's roles (by user name) and its settings (by key). */
@Repository
public class SettingRepository {

    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    public static final String TERMS = "terms";
    public static final String LATE_PCT = "late-pct";
    public static final String POLICY_DATE = "policy-date";
    /** The most a person's due-total may be (two decimals); blank for none. */
    public static final String CAP = "cap";
    /** From this date (on or before the sheet's today) an opened claim is numbered within its period; blank for off. */
    public static final String PERIOD_NUMBERING_FROM = "period-numbering-from";
    /** The late percent a sheet starts with. */
    public static final String DEFAULT_LATE_PCT = "0.00";
    /** The grades that may have terms of their own (setting terms-<grade>). */
    public static final List<String> GRADES = List.of("A", "B", "C");
    /** The setting key of a grade's own terms. */
    public static String gradeTermsKey(String grade) {
        return TERMS + "-" + grade;
    }
    /** The terms (days from a claim's date to its due-by) a sheet starts with. */
    public static final String DEFAULT_TERMS = "14";
    /** The floor a sheet starts with. */
    public static final String DEFAULT_FLOOR = "1.00";

    private final JdbcTemplate jdbc;

    public SettingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** The user's role on the sheet: clerk unless set otherwise. */
    public String roleOf(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT role_name FROM sheet_role WHERE sheet_id = ? AND user_name = ?", String.class, sheetId, user);
        return found.isEmpty() ? CLERK : found.get(0);
    }

    /** Every role set on the sheet, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role_name FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, n) -> new RoleResponse(rs.getString("user_name"), rs.getString("role_name")), sheetId);
    }

    public void setRole(String sheetId, String user, String role, String by) {
        int n = jdbc.update("UPDATE sheet_role SET role_name = ?, set_by = ? WHERE sheet_id = ? AND user_name = ?",
                role, by, sheetId, user);
        if (n == 0) {
            jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role_name, set_by) VALUES (?, ?, ?, ?)",
                    sheetId, user, role, by);
        }
    }

    /** The setting's value, or null when unset or blank. */
    public String setting(String sheetId, String key) {
        List<String> found = jdbc.queryForList(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?", String.class,
                sheetId, key);
        return found.isEmpty() ? null : found.get(0);
    }

    public void setSetting(String sheetId, String key, String value, String by) {
        int n = jdbc.update("UPDATE sheet_setting SET setting_value = ?, set_by = ? WHERE sheet_id = ? AND setting_key = ?",
                value, by, sheetId, key);
        if (n == 0) {
            jdbc.update("INSERT INTO sheet_setting (sheet_id, setting_key, setting_value, set_by) VALUES (?, ?, ?, ?)",
                    sheetId, key, value, by);
        }
    }

    /** The sheet's clerk limit, or null for no limit. */
    public BigDecimal clerkLimit(String sheetId) {
        String v = setting(sheetId, CLERK_LIMIT);
        return v == null || v.isEmpty() ? null : new BigDecimal(v);
    }

    /** The sheet's cap: the most a person's due-total may be, or null for none. */
    public BigDecimal cap(String sheetId) {
        String v = setting(sheetId, CAP);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    /** The due-total capped at the cap (null for none); an n/a due-total (null) stays n/a. */
    public static BigDecimal capped(BigDecimal due, BigDecimal cap) {
        return due == null || cap == null || due.compareTo(cap) <= 0 ? due : cap;
    }

    /** The sheet's floor: the least a claim's live due may be (1.00 until set). */
    public BigDecimal floor(String sheetId) {
        String v = setting(sheetId, FLOOR);
        return new BigDecimal(v == null || v.isEmpty() ? DEFAULT_FLOOR : v).setScale(2);
    }

    /** The sheet's late percent: charged on an overdue claim's figure per full 30 days (0.00 until set). */
    public BigDecimal latePct(String sheetId) {
        String v = setting(sheetId, LATE_PCT);
        return new BigDecimal(v == null || v.isEmpty() ? DEFAULT_LATE_PCT : v).setScale(2);
    }

    /** The sheet's policy date as set (yyyy-mm-dd), or blank for the sheet's today. */
    public String policyDate(String sheetId) {
        String v = setting(sheetId, POLICY_DATE);
        return v == null ? "" : v;
    }

    /** The sheet's period-numbering-from date as set (yyyy-mm-dd), or blank for off. */
    public String periodNumberingFrom(String sheetId) {
        String v = setting(sheetId, PERIOD_NUMBERING_FROM);
        return v == null ? "" : v;
    }

    /** The sheet's terms in days: a claim is due by its date plus these (14 until set). */
    public int terms(String sheetId) {
        String v = setting(sheetId, TERMS);
        return Integer.parseInt(v == null || v.isEmpty() ? DEFAULT_TERMS : v);
    }

    /** Each grade's own terms in days as set, by grade; blank for a grade that uses the sheet's terms. */
    public java.util.Map<String, String> gradeTerms(String sheetId) {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        for (String g : GRADES) {
            String v = setting(sheetId, gradeTermsKey(g));
            out.put(g, v == null ? "" : v);
        }
        return out;
    }
}
