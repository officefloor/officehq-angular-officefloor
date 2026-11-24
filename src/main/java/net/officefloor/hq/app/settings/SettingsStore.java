package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's settings: the dated settings (see {@link DatedSettings}), the policy date,
 *  the period numbering from-date and the roles of user names. */
@Repository
public class SettingsStore {

    private final JdbcTemplate jdbc;

    public SettingsStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Settings get(String sheetId) {
        List<Role> roles = jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, i) -> new Role(rs.getString("user_name"), rs.getString("role")), sheetId);
        DatedSettings dated = dated(sheetId);
        LocalDate today = today(sheetId);
        String on = today == null ? "" : today.toString();
        Long limit = dated.clerkLimitOn(today);
        Long cap = dated.capOn(today);
        java.util.Map<String, Integer> gradeTerms = new java.util.TreeMap<>();
        for (String grade : GRADES) {
            Integer t = today == null ? null : dated.gradeTermsOn(grade, on);
            if (t != null) gradeTerms.put(grade, t);
        }
        java.util.Map<String, List<Settings.Dated>> history = new java.util.TreeMap<>();
        for (java.util.Map.Entry<String, List<DatedSettings.DatedValue>> e : dated.values().entrySet()) {
            boolean days = e.getKey().equals(DatedSettings.TERMS) || e.getKey().startsWith(DatedSettings.TERMS + "-");
            history.put(e.getKey(), e.getValue().stream().map(v -> new Settings.Dated(v.from(),
                    v.amount() == null ? null : days ? Long.toString(v.amount()) : money(v.amount()))).toList());
        }
        return new Settings(limit == null ? null : money(limit), roles, money(dated.floorOn(on)), dated.termsOn(on),
                money(dated.latePctOn(on)), policyDateSet(sheetId), periodNumberingFromSet(sheetId), gradeTerms,
                cap == null ? null : money(cap), history);
    }

    /** The grades whose terms can be set. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    private LocalDate today(String sheetId) {
        List<java.sql.Date> found = jdbc.query("SELECT today FROM sheet WHERE id = ?", (rs, i) -> rs.getDate("today"), sheetId);
        return found.isEmpty() || found.get(0) == null ? null : found.get(0).toLocalDate();
    }

    /** The sheet's dated settings: every value recorded, by key, in from-date order. */
    public DatedSettings dated(String sheetId) {
        java.util.Map<String, List<DatedSettings.DatedValue>> out = new java.util.TreeMap<>();
        jdbc.query("SELECT setting_key, from_date, amount FROM setting_value WHERE sheet_id = ? ORDER BY setting_key, from_date",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out
                        .computeIfAbsent(rs.getString("setting_key"), k -> new java.util.ArrayList<>())
                        .add(new DatedSettings.DatedValue(rs.getDate("from_date").toLocalDate().toString(),
                                rs.getObject("amount", Long.class))),
                sheetId);
        return new DatedSettings(out);
    }

    /** Record a dated setting's value (null: none) from a date; a value already recorded from that date is replaced. */
    public synchronized void setDated(String sheetId, String key, LocalDate from, Long amount) {
        int n = jdbc.update("UPDATE setting_value SET amount = ? WHERE sheet_id = ? AND setting_key = ? AND from_date = ?",
                amount, sheetId, key, java.sql.Date.valueOf(from));
        if (n == 0)
            jdbc.update("INSERT INTO setting_value (sheet_id, setting_key, from_date, amount) VALUES (?, ?, ?, ?)",
                    sheetId, key, java.sql.Date.valueOf(from), amount);
    }

    /** The clerk limit in cents in force on the sheet's today; null when there is none. */
    public Long clerkLimit(String sheetId) {
        return dated(sheetId).clerkLimitOn(today(sheetId));
    }

    /** The proof threshold in cents in force on the date; null when there is none. */
    public Long proofThresholdOn(String sheetId, LocalDate date) {
        return dated(sheetId).proofThresholdOn(date);
    }

    /** The cap in cents in force on the sheet's today: the most a person's due-total can be; null when there is none. */
    public Long cap(String sheetId) {
        return dated(sheetId).capOn(today(sheetId));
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
