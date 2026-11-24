package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's settings: the clerk limit and the roles of user names. */
@Repository
public class SettingsStore {

    private final JdbcTemplate jdbc;

    public SettingsStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Settings get(String sheetId) {
        Long limit = clerkLimit(sheetId);
        List<Role> roles = jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, i) -> new Role(rs.getString("user_name"), rs.getString("role")), sheetId);
        return new Settings(limit == null ? null : money(limit), roles, money(floor(sheetId)), terms(sheetId),
                money(latePct(sheetId)), policyDateSet(sheetId), periodNumberingFromSet(sheetId), gradeTerms(sheetId),
                cap(sheetId) == null ? null : money(cap(sheetId)));
    }

    /** The sheet's floor in cents: the least a claim's live due can be (1.00 unless set). */
    public long floor(String sheetId) {
        List<Long> found = jdbc.query("SELECT floor_cents FROM sheet WHERE id = ?",
                (rs, i) -> rs.getLong("floor_cents"), sheetId);
        return found.isEmpty() ? 100 : found.get(0);
    }

    public void setFloor(String sheetId, long cents) {
        jdbc.update("UPDATE sheet SET floor_cents = ? WHERE id = ?", cents, sheetId);
    }

    /** The sheet's terms in days: a claim's due-by is its date plus these (14 unless set). */
    public int terms(String sheetId) {
        List<Integer> found = jdbc.query("SELECT terms_days FROM sheet WHERE id = ?",
                (rs, i) -> rs.getInt("terms_days"), sheetId);
        return found.isEmpty() ? 14 : found.get(0);
    }

    public void setTerms(String sheetId, int days) {
        jdbc.update("UPDATE sheet SET terms_days = ? WHERE id = ?", days, sheetId);
    }

    /** The terms in days set for grades of the sheet, by grade; a grade not listed uses the sheet's terms. */
    public java.util.Map<String, Integer> gradeTerms(String sheetId) {
        java.util.Map<String, Integer> out = new java.util.TreeMap<>();
        jdbc.query("SELECT grade, terms_days FROM grade_terms WHERE sheet_id = ?",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out.put(rs.getString("grade"), rs.getInt("terms_days")),
                sheetId);
        return out;
    }

    /** Set a grade's own terms in days; null clears them (the grade then uses the sheet's terms). */
    public synchronized void setGradeTerms(String sheetId, String grade, Integer days) {
        if (days == null) {
            jdbc.update("DELETE FROM grade_terms WHERE sheet_id = ? AND grade = ?", sheetId, grade);
            return;
        }
        int n = jdbc.update("UPDATE grade_terms SET terms_days = ? WHERE sheet_id = ? AND grade = ?", days, sheetId, grade);
        if (n == 0)
            jdbc.update("INSERT INTO grade_terms (sheet_id, grade, terms_days) VALUES (?, ?, ?)", sheetId, grade, days);
    }

    /** The sheet's late percent in hundredths of a percent (0.00 unless set). */
    public long latePct(String sheetId) {
        List<Long> found = jdbc.query("SELECT late_bp FROM sheet WHERE id = ?",
                (rs, i) -> rs.getLong("late_bp"), sheetId);
        return found.isEmpty() ? 0 : found.get(0);
    }

    public void setLatePct(String sheetId, long bp) {
        jdbc.update("UPDATE sheet SET late_bp = ? WHERE id = ?", bp, sheetId);
    }

    /** The policy date as set (yyyy-mm-dd), blank when unset. */
    private String policyDateSet(String sheetId) {
        List<java.sql.Date> found = jdbc.query("SELECT policy_date FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate("policy_date"), sheetId);
        return found.isEmpty() || found.get(0) == null ? "" : found.get(0).toLocalDate().toString();
    }

    /** The policy date in force: the one set, else the sheet's today; null when the sheet was never loaded. */
    public LocalDate policyDate(String sheetId) {
        List<LocalDate> found = jdbc.query("SELECT COALESCE(policy_date, today) AS d FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate("d") == null ? null : rs.getDate("d").toLocalDate(), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Set the policy date; null clears it (the sheet's today then serves). */
    public void setPolicyDate(String sheetId, LocalDate date) {
        jdbc.update("UPDATE sheet SET policy_date = ? WHERE id = ?", date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** The period numbering from-date as set (yyyy-mm-dd), blank when unset (off). */
    private String periodNumberingFromSet(String sheetId) {
        List<java.sql.Date> found = jdbc.query("SELECT period_numbering_from FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate("period_numbering_from"), sheetId);
        return found.isEmpty() || found.get(0) == null ? "" : found.get(0).toLocalDate().toString();
    }

    /** True when period numbering is on: its from-date is set and the sheet's today is on or after it. */
    public boolean periodNumberingOn(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ? AND period_numbering_from IS NOT NULL"
                + " AND today IS NOT NULL AND today >= period_numbering_from", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** Set the period numbering from-date; null turns period numbering off. */
    public void setPeriodNumberingFrom(String sheetId, LocalDate date) {
        jdbc.update("UPDATE sheet SET period_numbering_from = ? WHERE id = ?",
                date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** The sheet's cap in cents: the most a person's due-total can be; null when there is no cap. */
    public Long cap(String sheetId) {
        List<Long> found = jdbc.query("SELECT cap_cents FROM sheet WHERE id = ?",
                (rs, i) -> rs.getObject("cap_cents", Long.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    public void setCap(String sheetId, Long cents) {
        jdbc.update("UPDATE sheet SET cap_cents = ? WHERE id = ?", cents, sheetId);
    }

    /** The sheet's clerk limit in cents; null when there is no limit. */
    public Long clerkLimit(String sheetId) {
        List<Long> found = jdbc.query("SELECT clerk_limit_cents FROM sheet WHERE id = ?",
                (rs, i) -> rs.getObject("clerk_limit_cents", Long.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    public void setClerkLimit(String sheetId, Long cents) {
        jdbc.update("UPDATE sheet SET clerk_limit_cents = ? WHERE id = ?", cents, sheetId);
    }

    /** The user name's role on the sheet: clerk unless set otherwise. */
    public String role(String sheetId, String user) {
        List<String> found = jdbc.queryForList("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?",
                String.class, sheetId, user);
        return found.isEmpty() ? Role.CLERK : found.get(0);
    }

    public synchronized void setRole(String sheetId, String user, String role, String by) {
        int n = jdbc.update("UPDATE sheet_role SET role = ?, set_by = ?, set_at = CURRENT_TIMESTAMP"
                + " WHERE sheet_id = ? AND user_name = ?", role, by, sheetId, user);
        if (n == 0)
            jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role, set_by) VALUES (?, ?, ?, ?)",
                    sheetId, user, role, by);
    }

    public static String money(long cents) {
        return String.format("%d.%02d", cents / 100, cents % 100);
    }
}
