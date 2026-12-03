package net.officefloor.hq.app.settings;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored roles and settings, kept per sheet. */
@Service
public class SettingsStore {

    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    /** The floor a sheet starts with. */
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");
    public static final String TERMS = "terms";
    /** The terms (days) a sheet starts with. */
    public static final int DEFAULT_TERMS = 14;
    /** The grades that can have their own terms (key terms-<grade>). */
    public static final List<String> GRADES = List.of("A", "B", "C");
    public static final String LATE_PCT = "late-pct";
    /** The late percent a sheet starts with. */
    public static final BigDecimal DEFAULT_LATE_PCT = new BigDecimal("0.00");

    public static final String POLICY_DATE = "policy-date";
    /** The date from which claims opened are numbered within their period; blank: off. */
    public static final String PERIOD_NUMBERING_FROM = "period-numbering-from";
    /** The most a person's due-total can be (two decimals); blank: no cap. */
    public static final String CAP = "cap";

    private final JdbcTemplate jdbc;

    public SettingsStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Settings load(String sheetId) {
        List<Role> roles = jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, i) -> new Role(rs.getString(1), rs.getString(2)), sheetId);
        BigDecimal limit = clerkLimit(sheetId);
        return new Settings(roles, limit == null ? null : limit.toPlainString(), floor(sheetId).toPlainString(),
                String.valueOf(terms(sheetId)), latePct(sheetId).toPlainString(),
                policyDate(sheetId) == null ? null : policyDate(sheetId).toString(),
                periodNumberingFrom(sheetId) == null ? null : periodNumberingFrom(sheetId).toString(),
                gradeTermsText(sheetId, "A"), gradeTermsText(sheetId, "B"), gradeTermsText(sheetId, "C"),
                cap(sheetId) == null ? null : cap(sheetId).toPlainString());
    }

    /** The user's role on the sheet: clerk unless assigned otherwise. */
    public String role(String sheetId, String user) {
        List<String> found = jdbc.query("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?",
                (rs, i) -> rs.getString(1), sheetId, user);
        return found.isEmpty() ? CLERK : found.get(0);
    }

    public void setRole(String sheetId, String user, String role) {
        jdbc.update("MERGE INTO sheet_role (sheet_id, user_name, role) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, role);
    }

    /** The clerk limit (two decimals); null when there is no limit. */
    public BigDecimal clerkLimit(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, CLERK_LIMIT);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    public void setClerkLimit(String sheetId, BigDecimal limit) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, CLERK_LIMIT, limit == null ? null : limit.toPlainString());
    }

    /** The floor (two decimals): the least a claim's live due can be; 1.00 until it is set. */
    public BigDecimal floor(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, FLOOR);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? DEFAULT_FLOOR : new BigDecimal(v).setScale(2);
    }

    public void setFloor(String sheetId, BigDecimal floor) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, FLOOR, floor.setScale(2).toPlainString());
    }

    /** The terms: the days after a claim's date it is due by; 14 until it is set. */
    public int terms(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, TERMS);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? DEFAULT_TERMS : Integer.parseInt(v);
    }

    public void setTerms(String sheetId, int terms) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, TERMS, String.valueOf(terms));
    }

    /** The key of a grade's own terms. */
    public static String termsKey(String grade) {
        return TERMS + "-" + grade;
    }

    /** A grade's own terms (whole days); null when the grade has none (it uses the sheet's terms). */
    public Integer gradeTerms(String sheetId, String grade) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, termsKey(grade));
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    private String gradeTermsText(String sheetId, String grade) {
        Integer t = gradeTerms(sheetId, grade);
        return t == null ? null : String.valueOf(t);
    }

    public void setGradeTerms(String sheetId, String grade, int terms) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, termsKey(grade), String.valueOf(terms));
    }

    /** The terms in force for a grade: its own, else the sheet's (a null grade takes the sheet's). */
    public int termsOf(String sheetId, String grade) {
        Integer own = grade == null ? null : gradeTerms(sheetId, grade);
        return own != null ? own : terms(sheetId);
    }

    /** The late percent (two decimals) charged per full 30 days a claim is overdue; 0.00 until it is set. */
    public BigDecimal latePct(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, LATE_PCT);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? DEFAULT_LATE_PCT : new BigDecimal(v).setScale(2);
    }

    public void setLatePct(String sheetId, BigDecimal pct) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, LATE_PCT, pct.setScale(2).toPlainString());
    }

    /** The policy date set on the sheet; null when blank (the sheet's today is the policy date). */
    public java.time.LocalDate policyDate(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, POLICY_DATE);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : java.time.LocalDate.parse(v);
    }

    public void setPolicyDate(String sheetId, java.time.LocalDate date) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, POLICY_DATE, date == null ? null : date.toString());
    }

    /** The period numbering from-date; null when blank (off). */
    public java.time.LocalDate periodNumberingFrom(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, PERIOD_NUMBERING_FROM);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : java.time.LocalDate.parse(v);
    }

    public void setPeriodNumberingFrom(String sheetId, java.time.LocalDate date) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, PERIOD_NUMBERING_FROM, date == null ? null : date.toString());
    }

    /** The cap (two decimals): the most a person's due-total can be; null when there is none. */
    public BigDecimal cap(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, CAP);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    public void setCap(String sheetId, BigDecimal cap) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, CAP, cap == null ? null : cap.setScale(2).toPlainString());
    }

    /** A due-total held to the cap: the cap when it is above it; null (n/a) or no cap leaves it as it is. */
    public static BigDecimal capped(BigDecimal dueTotal, BigDecimal cap) {
        return dueTotal == null || cap == null || dueTotal.compareTo(cap) <= 0 ? dueTotal : cap.setScale(2);
    }

    /** A live due raised to the floor; null (no rate) stays null. */
    public static BigDecimal floored(BigDecimal due, BigDecimal floor) {
        return due == null || due.compareTo(floor) >= 0 ? due : floor.setScale(2);
    }

    /** Remove every role and setting (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM sheet_role");
        jdbc.update("DELETE FROM sheet_setting");
    }
}
