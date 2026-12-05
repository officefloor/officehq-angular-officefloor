package net.officefloor.hq.app.setting;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's settings: the role assigned to each user name and the clerk limit. */
@Repository
public class SettingsRepository {

    /** The role of any name the sheet assigns none to. */
    public static final String DEFAULT_ROLE = "clerk";

    /** The floor of a sheet that sets none, in cents. */
    public static final long DEFAULT_FLOOR = 100;

    /** The terms of a sheet that sets none, in days. */
    public static final int DEFAULT_TERMS = 14;

    /** The late percent of a sheet that sets none, in hundredths of a percent. */
    public static final long DEFAULT_LATE_PCT = 0;

    private final JdbcTemplate jdbc;

    public SettingsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The roles the sheet assigns, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, i) -> new RoleResponse(rs.getString("user_name"), rs.getString("role")), sheetId);
    }

    /** The user's role on the sheet: clerk unless assigned otherwise. */
    public String role(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?", String.class, sheetId, user);
        return found.isEmpty() ? DEFAULT_ROLE : found.get(0);
    }

    /** Assigns a role to a user name on the sheet, replacing the one it had. */
    public void setRole(String sheetId, String user, String role) {
        jdbc.update("MERGE INTO sheet_role (sheet_id, user_name, role) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, role);
    }

    /** The sheet's clerk limit in cents; null when there is none. */
    public Long clerkLimit(String sheetId) {
        List<Long> found = jdbc.query("SELECT clerk_limit_cents FROM sheet WHERE id = ?",
                (rs, i) -> {
                    long v = rs.getLong(1);
                    return rs.wasNull() ? null : v;
                }, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's clerk limit in cents (null: no limit). */
    public void setClerkLimit(String sheetId, Long cents) {
        jdbc.update("UPDATE sheet SET clerk_limit_cents = ? WHERE id = ?", cents, sheetId);
    }

    /** The sheet's cap in cents: a person's due-total is at most it; null when there is none. */
    public Long cap(String sheetId) {
        List<Long> found = jdbc.query("SELECT cap_cents FROM sheet WHERE id = ?",
                (rs, i) -> {
                    long v = rs.getLong(1);
                    return rs.wasNull() ? null : v;
                }, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's cap in cents (null: none). */
    public void setCap(String sheetId, Long cents) {
        jdbc.update("UPDATE sheet SET cap_cents = ? WHERE id = ?", cents, sheetId);
    }

    /** The sheet's floor in cents: a claim's live due is at least it (1.00 when the sheet does not exist yet). */
    public long floor(String sheetId) {
        List<Long> found = jdbc.queryForList("SELECT floor_cents FROM sheet WHERE id = ?", Long.class, sheetId);
        return found.isEmpty() || found.get(0) == null ? DEFAULT_FLOOR : found.get(0);
    }

    /** Sets the sheet's floor in cents. */
    public void setFloor(String sheetId, long cents) {
        jdbc.update("UPDATE sheet SET floor_cents = ? WHERE id = ?", cents, sheetId);
    }

    /** The sheet's terms in days: a claim's due-by is its date plus them (14 when the sheet does not exist yet). */
    public int terms(String sheetId) {
        List<Integer> found = jdbc.queryForList("SELECT terms_days FROM sheet WHERE id = ?", Integer.class, sheetId);
        return found.isEmpty() || found.get(0) == null ? DEFAULT_TERMS : found.get(0);
    }

    /** Sets the sheet's terms in days. */
    public void setTerms(String sheetId, int days) {
        jdbc.update("UPDATE sheet SET terms_days = ? WHERE id = ?", days, sheetId);
    }

    /** The terms each grade of the sheet has of its own, in days, by grade (a grade with none is left out). */
    public java.util.Map<String, Integer> gradeTerms(String sheetId) {
        java.util.Map<String, Integer> found = new java.util.TreeMap<>();
        jdbc.query("SELECT grade, terms_days FROM sheet_grade_terms WHERE sheet_id = ?",
                rs -> {
                    found.put(rs.getString("grade"), rs.getInt("terms_days"));
                }, sheetId);
        return found;
    }

    /** The terms in force for a grade, in days: its own, else the sheet's. */
    public int termsFor(String sheetId, String grade) {
        List<Integer> found = jdbc.queryForList(
                "SELECT terms_days FROM sheet_grade_terms WHERE sheet_id = ? AND grade = ?", Integer.class, sheetId, grade);
        return found.isEmpty() ? terms(sheetId) : found.get(0);
    }

    /** Sets a grade's own terms in days (null: none, the grade uses the sheet's terms). */
    public void setGradeTerms(String sheetId, String grade, Integer days) {
        if (days == null) {
            jdbc.update("DELETE FROM sheet_grade_terms WHERE sheet_id = ? AND grade = ?", sheetId, grade);
        } else {
            jdbc.update("MERGE INTO sheet_grade_terms (sheet_id, grade, terms_days) KEY (sheet_id, grade) VALUES (?, ?, ?)",
                    sheetId, grade, days);
        }
    }

    /** The sheet's late percent in hundredths of a percent (0.00 when the sheet does not exist yet). */
    public long latePct(String sheetId) {
        List<Long> found = jdbc.queryForList("SELECT late_pct_bp FROM sheet WHERE id = ?", Long.class, sheetId);
        return found.isEmpty() || found.get(0) == null ? DEFAULT_LATE_PCT : found.get(0);
    }

    /** Sets the sheet's late percent in hundredths of a percent. */
    public void setLatePct(String sheetId, long basisPoints) {
        jdbc.update("UPDATE sheet SET late_pct_bp = ? WHERE id = ?", basisPoints, sheetId);
    }

    /** The sheet's policy date as set; null when blank (the policy date is then the sheet's today). */
    public java.time.LocalDate policyDateSet(String sheetId) {
        List<java.time.LocalDate> found = jdbc.query("SELECT policy_date FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate(), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * The sheet's policy date in force: the one set, else {@code today}. A claim whose rounding date is before
     * it rounds half up; on or after it, half to even.
     */
    public java.time.LocalDate policyDate(String sheetId, java.time.LocalDate today) {
        java.time.LocalDate set = policyDateSet(sheetId);
        return set == null ? today : set;
    }

    /** Sets the sheet's policy date (null: blank, the sheet's today). */
    public void setPolicyDate(String sheetId, java.time.LocalDate date) {
        jdbc.update("UPDATE sheet SET policy_date = ? WHERE id = ?",
                date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** The date the sheet's period numbering is on from; null when it is off. */
    public java.time.LocalDate periodNumberingFrom(String sheetId) {
        List<java.time.LocalDate> found = jdbc.query("SELECT period_numbering_from FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate(), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the date the sheet's period numbering is on from (null: off). */
    public void setPeriodNumberingFrom(String sheetId, java.time.LocalDate date) {
        jdbc.update("UPDATE sheet SET period_numbering_from = ? WHERE id = ?",
                date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** Cents as money with two decimals ("" for none). */
    public static String money(Long cents) {
        if (cents == null) return "";
        return (cents / 100) + "." + String.format("%02d", cents % 100);
    }
}
