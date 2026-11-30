package net.officefloor.hq.app.settings;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's settings: the role of each user name, the clerk limit and the floor. */
@Repository
public class SettingsRepository {

    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    /** The floor a sheet starts with. */
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");

    /** The terms a sheet starts with, in days. */
    public static final int DEFAULT_TERMS = 14;

    private final JdbcTemplate jdbc;

    public SettingsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The roles assigned on the sheet, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, n) -> new RoleResponse(rs.getString("user_name"), rs.getString("role")), sheetId);
    }

    /** The user's role on the sheet: clerk unless assigned otherwise. */
    public String roleOf(String sheetId, String user) {
        List<String> found = jdbc.queryForList("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?",
                String.class, sheetId, user);
        return found.isEmpty() ? CLERK : found.get(0);
    }

    /** Assign (or replace) a user's role on the sheet. */
    public void setRole(String sheetId, String user, String role) {
        int updated = jdbc.update("UPDATE sheet_role SET role = ? WHERE sheet_id = ? AND user_name = ?", role, sheetId,
                user);
        if (updated == 0) {
            jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role) VALUES (?, ?, ?)", sheetId, user, role);
        }
    }

    /** The sheet's clerk limit; empty when there is none. */
    public Optional<BigDecimal> clerkLimit(String sheetId) {
        List<BigDecimal> found = jdbc.query("SELECT clerk_limit FROM sheet WHERE id = ?",
                (rs, n) -> rs.getBigDecimal("clerk_limit"), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0).setScale(2));
    }

    /** Set the sheet's clerk limit (null: no limit). */
    public void setClerkLimit(String sheetId, BigDecimal limit) {
        jdbc.update("UPDATE sheet SET clerk_limit = ? WHERE id = ?", limit, sheetId);
    }

    /** The sheet's floor: a claim's live due is at least this (two decimals). */
    public BigDecimal floor(String sheetId) {
        List<BigDecimal> found = jdbc.query("SELECT floor FROM sheet WHERE id = ?",
                (rs, n) -> rs.getBigDecimal("floor"), sheetId);
        return found.isEmpty() || found.get(0) == null ? DEFAULT_FLOOR : found.get(0).setScale(2);
    }

    /** Set the sheet's floor. */
    public void setFloor(String sheetId, BigDecimal floor) {
        jdbc.update("UPDATE sheet SET floor = ? WHERE id = ?", floor, sheetId);
    }

    /** The sheet's terms: a claim's due-by is its date plus this many days. */
    public int terms(String sheetId) {
        List<Integer> found = jdbc.query("SELECT terms FROM sheet WHERE id = ?", (rs, n) -> rs.getInt("terms"),
                sheetId);
        return found.isEmpty() ? DEFAULT_TERMS : found.get(0);
    }

    /** Set the sheet's terms (days). */
    public void setTerms(String sheetId, int terms) {
        jdbc.update("UPDATE sheet SET terms = ? WHERE id = ?", terms, sheetId);
    }

    /** The terms of each grade that has its own (days), by grade; a grade left out uses the sheet's terms. */
    public java.util.Map<String, Integer> gradeTerms(String sheetId) {
        java.util.Map<String, Integer> out = new java.util.TreeMap<>();
        jdbc.query("SELECT grade, terms FROM grade_terms WHERE sheet_id = ?",
                rs -> {
                    out.put(rs.getString("grade"), rs.getInt("terms"));
                }, sheetId);
        return out;
    }

    /** Set a grade's own terms (days); null: the grade uses the sheet's terms. */
    public void setGradeTerms(String sheetId, String grade, Integer terms) {
        if (terms == null) {
            jdbc.update("DELETE FROM grade_terms WHERE sheet_id = ? AND grade = ?", sheetId, grade);
            return;
        }
        int updated = jdbc.update("UPDATE grade_terms SET terms = ? WHERE sheet_id = ? AND grade = ?", terms, sheetId,
                grade);
        if (updated == 0) {
            jdbc.update("INSERT INTO grade_terms (sheet_id, grade, terms) VALUES (?, ?, ?)", sheetId, grade, terms);
        }
    }

    /** The late percent a sheet starts with. */
    public static final BigDecimal DEFAULT_LATE_PCT = new BigDecimal("0.00");

    /** The sheet's late percent (two decimals). */
    public BigDecimal latePct(String sheetId) {
        List<BigDecimal> found = jdbc.query("SELECT late_pct FROM sheet WHERE id = ?",
                (rs, n) -> rs.getBigDecimal("late_pct"), sheetId);
        return found.isEmpty() || found.get(0) == null ? DEFAULT_LATE_PCT : found.get(0).setScale(2);
    }

    /** Set the sheet's late percent. */
    public void setLatePct(String sheetId, BigDecimal pct) {
        jdbc.update("UPDATE sheet SET late_pct = ? WHERE id = ?", pct, sheetId);
    }

    /** The sheet's policy date as set; empty when blank (the sheet's today stands in). */
    public Optional<java.time.LocalDate> policyDate(String sheetId) {
        List<java.sql.Date> found = jdbc.query("SELECT policy_date FROM sheet WHERE id = ?",
                (rs, n) -> rs.getDate("policy_date"), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0).toLocalDate());
    }

    /** Set the sheet's policy date (null: blank, the sheet's today stands in). */
    public void setPolicyDate(String sheetId, java.time.LocalDate date) {
        jdbc.update("UPDATE sheet SET policy_date = ? WHERE id = ?", date == null ? null : java.sql.Date.valueOf(date),
                sheetId);
    }

    /** The date period numbering runs from; empty when it is off. */
    public Optional<java.time.LocalDate> periodNumberingFrom(String sheetId) {
        List<java.sql.Date> found = jdbc.query("SELECT period_numbering_from FROM sheet WHERE id = ?",
                (rs, n) -> rs.getDate("period_numbering_from"), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0).toLocalDate());
    }

    /** Set the date period numbering runs from (null: off). */
    public void setPeriodNumberingFrom(String sheetId, java.time.LocalDate date) {
        jdbc.update("UPDATE sheet SET period_numbering_from = ? WHERE id = ?",
                date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** What the late charge is worked from on the sheet on the given today (null: no charge). */
    public net.officefloor.hq.app.statement.Dues.Late late(String sheetId, java.time.LocalDate today) {
        java.time.LocalDate policy = policyDate(sheetId).orElse(today);
        return new net.officefloor.hq.app.statement.Dues.Late(today == null ? null : today.toString(), terms(sheetId),
                latePct(sheetId), policy == null ? null : policy.toString());
    }

    /** The sheet's cap: a person's due-total is at most this (two decimals); empty when there is none. */
    public Optional<BigDecimal> cap(String sheetId) {
        List<BigDecimal> found = jdbc.query("SELECT cap FROM sheet WHERE id = ?", (rs, n) -> rs.getBigDecimal("cap"),
                sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0).setScale(2));
    }

    /** Set the sheet's cap (null: no cap). */
    public void setCap(String sheetId, BigDecimal cap) {
        jdbc.update("UPDATE sheet SET cap = ? WHERE id = ?", cap, sheetId);
    }

    /** The sheet's settings as the screen shows them. */
    public SettingsResponse settings(String sheetId) {
        return new SettingsResponse(roles(sheetId), clerkLimit(sheetId).map(BigDecimal::toPlainString).orElse(null),
                floor(sheetId).toPlainString(), terms(sheetId),
                latePct(sheetId).toPlainString(), policyDate(sheetId).map(Object::toString).orElse(null),
                periodNumberingFrom(sheetId).map(Object::toString).orElse(null), gradeTerms(sheetId),
                cap(sheetId).map(BigDecimal::toPlainString).orElse(null));
    }
}
