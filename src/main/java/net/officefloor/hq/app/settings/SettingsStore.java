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
        Settings base = new Settings(null, roles, null, 0, null, policyDateSet(sheetId), periodNumberingFromSet(sheetId),
                null, null, null, permissions(sheetId), graceDaysSet(sheetId), delegations(sheetId),
                entryDateSet(sheetId), potSet(sheetId), parentSet(sheetId), fiscalStartMonth(sheetId), alertThresholdSet(sheetId),
                escalateAfterSet(sheetId), reviewSlaSet(sheetId), String.join(",", proofKinds(sheetId)), defaultGradeSet(sheetId),
                intSet(sheetId, "score_mid"), intSet(sheetId, "score_high"), scoreLog(sheetId) ? "on" : "", intSet(sheetId, "max_open"),
                intSet(sheetId, "pending_sla"), policyVersions(sheetId));
        return on(base, dated, today);
    }

    /** The settings with every figure taken as in force on {@code today}, from the dated settings. */
    public static Settings on(Settings base, DatedSettings dated, LocalDate today) {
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
            boolean days = e.getKey().equals(DatedSettings.TERMS) || e.getKey().startsWith(DatedSettings.TERMS + "-")
                    || e.getKey().startsWith(DatedSettings.GRACE + "-");
            boolean rounding = e.getKey().equals(DatedSettings.ROUNDING);
            history.put(e.getKey(), e.getValue().stream().map(v -> new Settings.Dated(v.from(),
                    v.amount() == null ? null : rounding ? DatedSettings.roundingMode(v.amount())
                            : days ? Long.toString(v.amount()) : money(v.amount()))).toList());
        }
        return new Settings(limit == null ? null : money(limit), base.roles(), money(dated.floorOn(on)), dated.termsOn(on),
                money(dated.latePctOn(on)), base.policyDate(), base.periodNumberingFrom(), gradeTerms,
                cap == null ? null : money(cap), history, base.permissions(), base.graceDays(),
                base.delegations(), base.entryDate() == null ? "" : base.entryDate(),
                base.pot() == null ? "" : base.pot(), base.parent() == null ? "" : base.parent(),
                base.fiscalStartMonth() < 1 || base.fiscalStartMonth() > 12 ? 1 : base.fiscalStartMonth(),
                base.alertThreshold() == null ? "" : base.alertThreshold(),
                base.escalateAfter() == null ? "" : base.escalateAfter(),
                base.reviewSla() == null ? "" : base.reviewSla(),
                base.proofKinds() == null ? "" : base.proofKinds(),
                base.defaultGrade() == null ? "" : base.defaultGrade(),
                base.scoreMid() == null ? "" : base.scoreMid(),
                base.scoreHigh() == null ? "" : base.scoreHigh(),
                base.scoreLog() == null ? "" : base.scoreLog(),
                base.maxOpen() == null ? "" : base.maxOpen(),
                base.pendingSla() == null ? "" : base.pendingSla(),
                base.policyVersions() == null ? List.of() : base.policyVersions());
    }

    /** The keys whose changes make a new policy version. */
    public static final java.util.Set<String> POLICY_KEYS = java.util.Set.of(DatedSettings.ROUNDING, DatedSettings.FLOOR,
            DatedSettings.CAP, DatedSettings.TERMS, DatedSettings.LATE_PCT, DatedSettings.CLERK_LIMIT);

    /** The sheet's policy versions in the order made, each by its from-date (yyyy-mm-dd; null for none). */
    public List<String> policyVersions(String sheetId) {
        return jdbc.query("SELECT from_date FROM policy_version WHERE sheet_id = ? ORDER BY version",
                (rs, i) -> rs.getDate("from_date") == null ? null : rs.getDate("from_date").toLocalDate().toString(), sheetId);
    }

    /** Record a change to a policy setting as the sheet's next policy version, in force from {@code from}. */
    public synchronized void addPolicyVersion(String sheetId, String key, String value, LocalDate from, String by) {
        Integer last = jdbc.queryForObject("SELECT COALESCE(MAX(version), 0) FROM policy_version WHERE sheet_id = ?",
                Integer.class, sheetId);
        jdbc.update("INSERT INTO policy_version (sheet_id, version, setting_key, setting_value, from_date, set_by)"
                + " VALUES (?, ?, ?, ?, ?, ?)", sheetId, (last == null ? 0 : last) + 1, key, value == null ? "" : value,
                from == null ? null : java.sql.Date.valueOf(from), by);
    }

    /** The sheet's policy versions in the order made, each with the setting it changed and the value it set. */
    public List<PolicyVersion> policyVersionDetails(String sheetId) {
        return jdbc.query("SELECT version, from_date, setting_key, setting_value FROM policy_version WHERE sheet_id = ?"
                + " ORDER BY version", (rs, i) -> new PolicyVersion(rs.getInt("version"),
                        rs.getDate("from_date") == null ? null : rs.getDate("from_date").toLocalDate().toString(),
                        rs.getString("setting_key"), rs.getString("setting_value")), sheetId);
    }

    /** The number of policy versions in force on {@code date}: those whose from-date is on or before it, and those with none. */
    public static int policyVersionOn(List<String> versions, String date) {
        int n = 0;
        if (versions != null)
            for (String from : versions) if (from == null || (date != null && from.compareTo(date) <= 0)) n++;
        return n;
    }

    /** The actions the permission matrix covers, and the roles allowed each when its entry is blank. */
    public static final java.util.Map<String, List<String>> STANDING_PERMISSIONS = java.util.Map.of(
            "open", List.of(Role.CLERK, Role.STEWARD),
            "settle", List.of(Role.CLERK, Role.STEWARD),
            "void", List.of(Role.CLERK, Role.STEWARD),
            "close", List.of(Role.CLERK, Role.STEWARD),
            "reassign", List.of(Role.STEWARD),
            "reopen", List.of(Role.STEWARD),
            "today", List.of(Role.CLERK, Role.STEWARD));

    /** The permission matrix entries set on the sheet: action to its comma separated roles; a blank entry is absent. */
    public java.util.Map<String, String> permissions(String sheetId) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        jdbc.query("SELECT action, roles FROM sheet_permission WHERE sheet_id = ?",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out.put(rs.getString("action"), rs.getString("roles")),
                sheetId);
        return out;
    }

    /** Set an action's entry in the permission matrix: its comma separated roles; blank keeps the standing rule. */
    public synchronized void setPermission(String sheetId, String action, String roles) {
        jdbc.update("DELETE FROM sheet_permission WHERE sheet_id = ? AND action = ?", sheetId, action);
        if (!roles.isEmpty())
            jdbc.update("INSERT INTO sheet_permission (sheet_id, action, roles) VALUES (?, ?, ?)", sheetId, action, roles);
    }

    /** The roles that may take the action on the sheet: its matrix entry, else the standing rule. */
    public List<String> allowedRoles(String sheetId, String action) {
        List<String> found = jdbc.queryForList("SELECT roles FROM sheet_permission WHERE sheet_id = ? AND action = ?",
                String.class, sheetId, action);
        if (found.isEmpty() || found.get(0).isBlank()) return STANDING_PERMISSIONS.getOrDefault(action, List.of());
        return java.util.Arrays.stream(found.get(0).split(",")).map(String::trim).filter(r -> !r.isEmpty()).toList();
    }

    /** Null when the user's role may take the action on the sheet; else the refusal, naming who may. */
    public String refusal(String sheetId, String user, String action, String what) {
        List<String> allowed = allowedRoles(sheetId, action);
        if (allowed.contains(role(sheetId, user))) return null;
        return "Only a " + String.join(" or ", allowed) + " can " + what + ".";
    }

    /** The grades whose terms can be set. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    private LocalDate today(String sheetId) {
        List<java.sql.Date> found = jdbc.query("SELECT today FROM sheet WHERE id = ?", (rs, i) -> rs.getDate("today"), sheetId);
        return found.isEmpty() || found.get(0) == null ? null : net.officefloor.hq.app.preview.PreviewDate.or(found.get(0).toLocalDate());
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

    /** The clerk limit in cents for a grade on the sheet's today: the grade's own when set, else the sheet's. */
    public Long clerkLimitFor(String sheetId, String grade) {
        return dated(sheetId).clerkLimitFor(grade, today(sheetId));
    }

    /** The clerk limit in cents for a grade in force on {@code date}: the grade's own when set, else the sheet's. */
    public Long clerkLimitFor(String sheetId, String grade, LocalDate date) {
        return dated(sheetId).clerkLimitFor(grade, date);
    }

    /** The proof threshold in cents in force on the date; null when there is none. */
    public Long proofThresholdOn(String sheetId, LocalDate date) {
        return dated(sheetId).proofThresholdOn(date);
    }

    /** The proof threshold in cents for a claim of the grade dated {@code date}: the grade's own
     *  threshold in force on the date when one is set, else the sheet's; null when there is none. */
    public Long proofThresholdFor(String sheetId, String grade, LocalDate date) {
        return dated(sheetId).proofThresholdFor(grade, date);
    }

    /** The note threshold in cents in force on the date; null when there is none. */
    public Long noteThresholdOn(String sheetId, LocalDate date) {
        return dated(sheetId).noteThresholdOn(date);
    }

    /** The review threshold in cents in force on the date; null when there is none. */
    public Long reviewThresholdOn(String sheetId, LocalDate date) {
        return dated(sheetId).reviewThresholdOn(date);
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
        List<LocalDate> found = jdbc.query("SELECT policy_date, today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate("policy_date") != null ? rs.getDate("policy_date").toLocalDate()
                        : rs.getDate("today") == null ? null : net.officefloor.hq.app.preview.PreviewDate.or(rs.getDate("today").toLocalDate()), sheetId);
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

    /** The parent sheet's id as set, blank when none. */
    private String parentSet(String sheetId) {
        String parent = parent(sheetId);
        return parent == null ? "" : parent;
    }

    /** The sheet's parent sheet id (not dated); null when none. */
    public String parent(String sheetId) {
        List<String> found = jdbc.queryForList("SELECT parent_id FROM sheet WHERE id = ?", String.class, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Set the sheet's parent sheet id; null for none. */
    public void setParent(String sheetId, String parent) {
        jdbc.update("UPDATE sheet SET parent_id = ? WHERE id = ?", parent, sheetId);
    }

    /** The month (1 to 12) a fiscal year starts; 1 unless set. */
    public int fiscalStartMonth(String sheetId) {
        List<Integer> found = jdbc.query("SELECT fiscal_start_month FROM sheet WHERE id = ?",
                (rs, i) -> rs.getObject("fiscal_start_month", Integer.class), sheetId);
        Integer m = found.isEmpty() ? null : found.get(0);
        return m == null || m < 1 || m > 12 ? 1 : m;
    }

    /** Set the month (1 to 12) a fiscal year starts. */
    public void setFiscalStartMonth(String sheetId, int month) {
        jdbc.update("UPDATE sheet SET fiscal_start_month = ? WHERE id = ?", month, sheetId);
    }

    /** The alert threshold as set (two decimals), blank when off. */
    private String alertThresholdSet(String sheetId) {
        Long cents = alertThreshold(sheetId);
        return cents == null ? "" : money(cents);
    }

    /** The sheet's alert threshold in cents; null when off. */
    public Long alertThreshold(String sheetId) {
        List<Long> found = jdbc.query("SELECT alert_threshold FROM sheet WHERE id = ?", (rs, i) -> {
            long v = rs.getLong("alert_threshold");
            return rs.wasNull() ? null : v;
        }, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Set the alert threshold in cents; null for off. */
    public void setAlertThreshold(String sheetId, Long cents) {
        jdbc.update("UPDATE sheet SET alert_threshold = ? WHERE id = ?", cents, sheetId);
    }

    /** The sheet's proof kinds (receipt or photo), in the order set; empty when none. */
    public List<String> proofKinds(String sheetId) {
        List<String> found = jdbc.query("SELECT proof_kinds FROM sheet WHERE id = ?", (rs, i) -> rs.getString("proof_kinds"), sheetId);
        String v = found.isEmpty() || found.get(0) == null ? "" : found.get(0);
        return v.isBlank() ? List.of() : List.of(v.split(","));
    }

    /** The default grade as set (A, B or C), blank when unset. */
    private String defaultGradeSet(String sheetId) {
        List<String> found = jdbc.query("SELECT default_grade FROM sheet WHERE id = ?", (rs, i) -> rs.getString("default_grade"), sheetId);
        return found.isEmpty() || found.get(0) == null ? "" : found.get(0);
    }

    /** The grade a new person takes when none is given: the default grade set, else A. */
    public String defaultGrade(String sheetId) {
        String g = defaultGradeSet(sheetId);
        return g.isEmpty() ? "A" : g;
    }

    /** Set the default grade; null for unset (A). */
    public void setDefaultGrade(String sheetId, String grade) {
        jdbc.update("UPDATE sheet SET default_grade = ? WHERE id = ?", grade, sheetId);
    }

    /** Set the proof kinds (comma separated); null for none. */
    public void setProofKinds(String sheetId, String kinds) {
        jdbc.update("UPDATE sheet SET proof_kinds = ? WHERE id = ?", kinds, sheetId);
    }

    /** A whole-number column of the sheet ({@code score_mid} or {@code score_high}) as set, blank when unset. */
    private String intSet(String sheetId, String column) {
        List<Integer> found = jdbc.query("SELECT " + column + " FROM sheet WHERE id = ?", (rs, i) -> {
            int v = rs.getInt(column);
            return rs.wasNull() ? null : v;
        }, sheetId);
        return found.isEmpty() || found.get(0) == null ? "" : found.get(0).toString();
    }

    /** Set the mid score threshold; null for unset. */
    public void setScoreMid(String sheetId, Integer score) {
        jdbc.update("UPDATE sheet SET score_mid = ? WHERE id = ?", score, sheetId);
    }

    /** True while the sheet's score log is on. */
    public boolean scoreLog(String sheetId) {
        List<Boolean> found = jdbc.query("SELECT score_log FROM sheet WHERE id = ?", (rs, i) -> rs.getBoolean(1), sheetId);
        return !found.isEmpty() && Boolean.TRUE.equals(found.get(0));
    }

    /** Turn the sheet's score log on or off. */
    public void setScoreLog(String sheetId, boolean on) {
        jdbc.update("UPDATE sheet SET score_log = ? WHERE id = ?", on, sheetId);
    }

    /** Set the high score threshold; null for unset. */
    public void setScoreHigh(String sheetId, Integer score) {
        jdbc.update("UPDATE sheet SET score_high = ? WHERE id = ?", score, sheetId);
    }

    /** The sheet's maximum of OPEN or PENDING claims per person; null when none. */
    public Integer maxOpen(String sheetId) {
        List<Integer> found = jdbc.query("SELECT max_open FROM sheet WHERE id = ?", (rs, i) -> {
            int v = rs.getInt("max_open");
            return rs.wasNull() ? null : v;
        }, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Set the maximum of OPEN or PENDING claims per person; null for none. */
    public void setMaxOpen(String sheetId, Integer max) {
        jdbc.update("UPDATE sheet SET max_open = ? WHERE id = ?", max, sheetId);
    }

    /** The review SLA as set (whole days), blank when none. */
    private String reviewSlaSet(String sheetId) {
        List<Integer> found = jdbc.query("SELECT review_sla FROM sheet WHERE id = ?", (rs, i) -> {
            int v = rs.getInt("review_sla");
            return rs.wasNull() ? null : v;
        }, sheetId);
        return found.isEmpty() || found.get(0) == null ? "" : found.get(0).toString();
    }

    /** Set the pending SLA in days; null for none. */
    public void setPendingSla(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET pending_sla = ? WHERE id = ?", days, sheetId);
    }

    /** Set the review SLA in days; null for none. */
    public void setReviewSla(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET review_sla = ? WHERE id = ?", days, sheetId);
    }

    /** The escalation gap as set (whole days), blank when off. */
    private String escalateAfterSet(String sheetId) {
        Integer days = escalateAfter(sheetId);
        return days == null ? "" : days.toString();
    }

    /** The sheet's escalation gap in days; null when off. */
    public Integer escalateAfter(String sheetId) {
        List<Integer> found = jdbc.query("SELECT escalate_after FROM sheet WHERE id = ?", (rs, i) -> {
            int v = rs.getInt("escalate_after");
            return rs.wasNull() ? null : v;
        }, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Set the escalation gap in days; null for off. */
    public void setEscalateAfter(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET escalate_after = ? WHERE id = ?", days, sheetId);
    }

    /** The pot as set (two decimals), blank when none. */
    private String potSet(String sheetId) {
        Long cents = pot(sheetId);
        return cents == null ? "" : money(cents);
    }

    /** The sheet's pot in cents; null when none. */
    public Long pot(String sheetId) {
        List<Long> found = jdbc.query("SELECT pot FROM sheet WHERE id = ?", (rs, i) -> {
            long v = rs.getLong("pot");
            return rs.wasNull() ? null : v;
        }, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Set the pot in cents; null for none. */
    public void setPot(String sheetId, Long cents) {
        jdbc.update("UPDATE sheet SET pot = ? WHERE id = ?", cents, sheetId);
    }

    /** The entry date as set, blank when off. */
    private String entryDateSet(String sheetId) {
        LocalDate date = entryDate(sheetId);
        return date == null ? "" : date.toString();
    }

    /** The entry date: the default date of a new claim while set; null when off. */
    public LocalDate entryDate(String sheetId) {
        List<java.sql.Date> found = jdbc.query("SELECT entry_date FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate("entry_date"), sheetId);
        return found.isEmpty() || found.get(0) == null ? null : found.get(0).toLocalDate();
    }

    /** The date a new claim with a blank date takes: the entry date while set, else {@code today}. */
    public LocalDate claimDefaultDate(String sheetId, LocalDate today) {
        LocalDate entry = entryDate(sheetId);
        return entry == null ? today : entry;
    }

    /** Set the entry date; null turns it off. */
    public void setEntryDate(String sheetId, LocalDate date) {
        jdbc.update("UPDATE sheet SET entry_date = ? WHERE id = ?",
                date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** The grace days as set, blank when off. */
    private String graceDaysSet(String sheetId) {
        Integer days = graceDays(sheetId);
        return days == null ? "" : days.toString();
    }

    /** The grace days; null when off. */
    public Integer graceDays(String sheetId) {
        List<Integer> found = jdbc.query("SELECT grace_days FROM sheet WHERE id = ?",
                (rs, i) -> rs.getObject("grace_days", Integer.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Set the grace days; null turns automatic closing off. */
    public void setGraceDays(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET grace_days = ? WHERE id = ?", days, sheetId);
    }

    /** Set the period numbering from-date; null turns period numbering off. */
    public void setPeriodNumberingFrom(String sheetId, LocalDate date) {
        jdbc.update("UPDATE sheet SET period_numbering_from = ? WHERE id = ?",
                date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** The user name's role on the sheet in every rule: steward while a delegation to the user covers
     *  the sheet's today, else the role set ({@link #setRole}), clerk unless set otherwise. */
    public String role(String sheetId, String user) {
        if (delegator(sheetId, user) != null) return Role.STEWARD;
        return roleSet(sheetId, user);
    }

    /** The role set for the user name on the sheet, ignoring delegations: clerk unless set otherwise. */
    public String roleSet(String sheetId, String user) {
        List<String> found = jdbc.queryForList("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?",
                String.class, sheetId, user);
        return found.isEmpty() ? Role.CLERK : found.get(0);
    }

    /** Whether the sheet is archived: everything stays visible and every change is refused. */
    public boolean archived(String sheetId) {
        List<Boolean> found = jdbc.queryForList("SELECT archived FROM sheet WHERE id = ?", Boolean.class, sheetId);
        return !found.isEmpty() && Boolean.TRUE.equals(found.get(0));
    }

    /** Whether the user name is a viewer on the sheet: one who sees everything and changes nothing. */
    public boolean viewer(String sheetId, String user) {
        return Role.VIEWER.equals(role(sheetId, user));
    }

    /** The steward who delegated the steward role to the user for a range covering the sheet's today
     *  (the latest such delegation); null when none does. */
    public String delegator(String sheetId, String user) {
        if (sheetId == null || user == null || user.isEmpty()) return null;
        List<String> found = jdbc.queryForList("SELECT d.delegated_by FROM sheet_delegation d JOIN sheet s ON s.id = d.sheet_id"
                + " WHERE d.sheet_id = ? AND d.user_name = ? AND s.today IS NOT NULL"
                + " AND d.from_date <= s.today AND d.to_date >= s.today ORDER BY d.id DESC",
                String.class, sheetId, user);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The sheet's delegations, in the order they were made. */
    public List<Settings.Delegation> delegations(String sheetId) {
        return jdbc.query("SELECT user_name, from_date, to_date, delegated_by FROM sheet_delegation WHERE sheet_id = ? ORDER BY id",
                (rs, i) -> new Settings.Delegation(rs.getString("user_name"), rs.getDate("from_date").toLocalDate().toString(),
                        rs.getDate("to_date").toLocalDate().toString(), rs.getString("delegated_by")),
                sheetId);
    }

    /** Record a delegation of the steward role to the user for the inclusive range, by the steward. */
    public synchronized void delegate(String sheetId, String user, LocalDate from, LocalDate to, String by) {
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, user_name, from_date, to_date, delegated_by) VALUES (?, ?, ?, ?, ?)",
                sheetId, user, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to), by);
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
