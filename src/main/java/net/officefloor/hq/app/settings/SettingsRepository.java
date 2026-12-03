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
    public static final String VIEWER = "viewer";
    /** A clerk who sees on the people list only the people of their own crews and themselves. */
    public static final String RESTRICTED = "restricted";
    /** The floor a sheet starts with. */
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");

    /** The terms a sheet starts with, in days. */
    public static final int DEFAULT_TERMS = 14;

    private final JdbcTemplate jdbc;
    private final DelegationRepository delegations;
    private final TemplateRepository templates;

    public SettingsRepository(JdbcTemplate jdbc, DelegationRepository delegations, TemplateRepository templates) {
        this.jdbc = jdbc;
        this.delegations = delegations;
        this.templates = templates;
    }

    /** Whether the sheet is archived: an archived sheet refuses every change. */
    public boolean archived(String sheetId) {
        List<Boolean> found = jdbc.queryForList("SELECT archived FROM sheet WHERE id = ?", Boolean.class, sheetId);
        return !found.isEmpty() && Boolean.TRUE.equals(found.get(0));
    }

    /** The roles assigned on the sheet, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, n) -> new RoleResponse(rs.getString("user_name"), rs.getString("role")), sheetId);
    }

    /**
     * The role the user acts in on the sheet: steward while a delegation of the steward role to the user
     * holds the sheet's today, else the role assigned (clerk unless assigned otherwise).
     */
    public String roleOf(String sheetId, String user) {
        String assigned = assignedRole(sheetId, user);
        if (!STEWARD.equals(assigned) && delegations.delegatorOf(sheetId, user).isPresent()) {
            return STEWARD;
        }
        return assigned;
    }

    /** The user's assigned role on the sheet: clerk unless assigned otherwise (a delegation is not counted). */
    public String assignedRole(String sheetId, String user) {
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

    /** The actions of the permission matrix, in the order they are shown and saved. */
    public static final List<String> ACTIONS = List.of("open", "settle", "void", "reassign", "close", "reopen", "today");

    /** The roles that may take an action when its permission entry is blank (the standing rule). */
    public static String standingRoles(String action) {
        return switch (action) {
            case "reassign", "reopen" -> STEWARD;
            default -> CLERK + "," + STEWARD;
        };
    }

    /** The permission entries set on the sheet, by action (comma separated roles); a blank one is left out. */
    public java.util.Map<String, String> permissions(String sheetId) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        jdbc.query("SELECT action, roles FROM sheet_permission WHERE sheet_id = ?",
                rs -> {
                    out.put(rs.getString("action"), rs.getString("roles"));
                }, sheetId);
        return out;
    }

    /** Set an action's permission entry (comma separated roles); null or blank: the standing rule. */
    public void setPermission(String sheetId, String action, String roles) {
        jdbc.update("DELETE FROM sheet_permission WHERE sheet_id = ? AND action = ?", sheetId, action);
        if (roles != null && !roles.isBlank()) {
            jdbc.update("INSERT INTO sheet_permission (sheet_id, action, roles) VALUES (?, ?, ?)", sheetId, action,
                    roles);
        }
    }

    /** Whether the user's role may take the action on the sheet, by its permission entry or the standing rule. */
    public boolean allowed(String sheetId, String action, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT roles FROM sheet_permission WHERE sheet_id = ? AND action = ?", String.class, sheetId, action);
        String roles = found.isEmpty() || found.get(0) == null || found.get(0).isBlank() ? standingRoles(action)
                : found.get(0);
        String role = roleOf(sheetId, user);
        // a restricted user acts as a clerk: only their view of the people list is narrowed
        if (RESTRICTED.equals(role)) {
            role = CLERK;
        }
        for (String r : roles.split(",")) {
            if (r.trim().equals(role)) {
                return true;
            }
        }
        return false;
    }

    /** The keys of the settings that are dated: each value is recorded from a from-date. */
    public static final String FLOOR = "floor";
    public static final String TERMS = "terms";
    public static final String LATE_PCT = "late-pct";
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String CAP = "cap";
    public static final String PROOF_THRESHOLD = "proof-threshold";
    public static final String NOTE_THRESHOLD = "note-threshold";
    /** Above the review threshold in force on its date, an opened claim goes to REVIEW (blank: none). */
    public static final String REVIEW_THRESHOLD = "review-threshold";
    /** The rounding mode (half-up, half-even; blank: none, the policy date decides). */
    public static final String ROUNDING = "rounding";

    /** The key of a grade's own terms. */
    public static String gradeTermsKey(String grade) {
        return "terms-" + grade;
    }

    /** The key of a grade's own clerk limit. */
    public static String gradeClerkLimitKey(String grade) {
        return "clerk-limit-" + grade;
    }

    /** The key of a grade's own proof threshold. */
    public static String gradeProofThresholdKey(String grade) {
        return "proof-threshold-" + grade;
    }

    /** The key of a grade's grace days. */
    public static String gradeGraceKey(String grade) {
        return "grace-" + grade;
    }

    /** The grace days (0: none) of each grade on each date, as recorded for the sheet. */
    public java.util.function.BiFunction<String, String, Integer> graces(String sheetId) {
        java.util.Map<String, Dated> byGrade = new java.util.HashMap<>();
        for (String g : List.of("A", "B", "C")) {
            byGrade.put(g, dated(sheetId, gradeGraceKey(g)));
        }
        return (grade, date) -> {
            Dated d = byGrade.get(grade);
            String v = d == null ? null : d.on(date);
            return v == null || v.isEmpty() ? 0 : Integer.parseInt(v);
        };
    }

    /** The grace days of each grade that has some in force on the sheet's today, by grade. */
    public java.util.Map<String, Integer> gradeGrace(String sheetId) {
        String today = today(sheetId);
        java.util.Map<String, Integer> out = new java.util.TreeMap<>();
        for (String g : List.of("A", "B", "C")) {
            String v = dated(sheetId, gradeGraceKey(g)).on(today);
            if (v != null && !v.isEmpty()) {
                out.put(g, Integer.valueOf(v));
            }
        }
        return out;
    }

    /** The sheet's starting value of a dated setting, in force before every from-date; null: none. */
    public static String startOf(String key) {
        return switch (key) {
            case FLOOR -> DEFAULT_FLOOR.toPlainString();
            case TERMS -> String.valueOf(DEFAULT_TERMS);
            case LATE_PCT -> DEFAULT_LATE_PCT.toPlainString();
            default -> null;
        };
    }

    /** The values recorded for a dated setting on the sheet, with its starting value. */
    public Dated dated(String sheetId, String key) {
        java.util.TreeMap<String, String> values = new java.util.TreeMap<>();
        jdbc.query("SELECT from_date, setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                rs -> {
                    values.put(rs.getDate("from_date").toLocalDate().toString(), rs.getString("setting_value"));
                }, sheetId, key);
        return new Dated(values, startOf(key));
    }

    /** Every value recorded for the dated settings of the sheet, by key, oldest from-date first. */
    public java.util.Map<String, List<DatedValue>> history(String sheetId) {
        java.util.Map<String, List<DatedValue>> out = new java.util.TreeMap<>();
        jdbc.query("SELECT setting_key, from_date, setting_value FROM sheet_setting WHERE sheet_id = ? "
                + "ORDER BY setting_key, from_date", rs -> {
                    out.computeIfAbsent(rs.getString("setting_key"), k -> new java.util.ArrayList<>())
                            .add(new DatedValue(rs.getDate("from_date").toLocalDate().toString(),
                                    rs.getString("setting_value")));
                }, sheetId);
        return out;
    }

    /** Record a dated setting's value (null: blank) from a date; a value already recorded from that date is replaced. */
    public void setDated(String sheetId, String key, java.time.LocalDate from, String value) {
        int updated = jdbc.update(
                "UPDATE sheet_setting SET setting_value = ? WHERE sheet_id = ? AND setting_key = ? AND from_date = ?",
                value, sheetId, key, java.sql.Date.valueOf(from));
        if (updated == 0) {
            jdbc.update("INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value) VALUES (?, ?, ?, ?)",
                    sheetId, key, java.sql.Date.valueOf(from), value);
        }
    }

    /** The sheet's today (yyyy-mm-dd); null when there is no such sheet. */
    private String today(String sheetId) {
        List<java.sql.Date> found = jdbc.query("SELECT today FROM sheet WHERE id = ?", (rs, n) -> rs.getDate("today"),
                sheetId);
        return found.isEmpty() || found.get(0) == null ? null : found.get(0).toLocalDate().toString();
    }

    private static Optional<BigDecimal> money(String text) {
        return text == null || text.isEmpty() ? Optional.empty() : Optional.of(new BigDecimal(text).setScale(2));
    }

    /** The keys of the policy settings, versioned together: every change to one of them is a new policy version. */
    public static final java.util.Set<String> POLICY = java.util.Set.of(ROUNDING, FLOOR, CAP, TERMS, LATE_PCT, CLERK_LIMIT);

    /** The from-date (yyyy-mm-dd; null: none) of each of the sheet's policy versions, in the order made. */
    public List<String> policyVersions(String sheetId) {
        return jdbc.query("SELECT from_date FROM policy_version WHERE sheet_id = ? ORDER BY version_no",
                (rs, n) -> rs.getDate("from_date") == null ? null : rs.getDate("from_date").toLocalDate().toString(),
                sheetId);
    }

    /**
     * Each of the sheet's policy versions, oldest first: its number, from-date (null: none), the setting changed and
     * its value, and the count of the sheet's claims under it (a claim is under the number of versions whose
     * from-date is on or before its date, or that have none).
     */
    public List<PolicyVersionResponse> policyVersionLines(String sheetId) {
        List<PolicyVersionResponse> versions = jdbc.query(
                "SELECT version_no, setting_key, setting_value, from_date FROM policy_version WHERE sheet_id = ? "
                        + "ORDER BY version_no",
                (rs, n) -> new PolicyVersionResponse(rs.getInt("version_no"),
                        rs.getDate("from_date") == null ? null : rs.getDate("from_date").toLocalDate().toString(),
                        rs.getString("setting_key"), rs.getString("setting_value"), 0),
                sheetId);
        int[] counts = new int[versions.size() + 1];
        for (java.sql.Date d : jdbc.queryForList("SELECT claim_date FROM claim WHERE sheet_id = ?",
                java.sql.Date.class, sheetId)) {
            String date = d == null ? null : d.toLocalDate().toString();
            int under = 0;
            for (PolicyVersionResponse v : versions) {
                if (v.from() == null || (date != null && v.from().compareTo(date) <= 0)) {
                    under++;
                }
            }
            counts[under]++;
        }
        List<PolicyVersionResponse> lines = new java.util.ArrayList<>();
        for (PolicyVersionResponse v : versions) {
            int c = v.version() < counts.length ? counts[v.version()] : 0;
            lines.add(new PolicyVersionResponse(v.version(), v.from(), v.key(), v.value(), c));
        }
        return lines;
    }

    /** Record a change to a policy setting as the sheet's next policy version (from: null for none). */
    public void addPolicyVersion(String sheetId, String key, String value, java.time.LocalDate from) {
        Integer last = jdbc.queryForObject("SELECT COALESCE(MAX(version_no), 0) FROM policy_version WHERE sheet_id = ?",
                Integer.class, sheetId);
        jdbc.update("INSERT INTO policy_version (sheet_id, version_no, setting_key, setting_value, from_date) "
                + "VALUES (?, ?, ?, ?, ?)", sheetId, (last == null ? 0 : last) + 1, key, value,
                from == null ? null : java.sql.Date.valueOf(from));
    }

    /** The sheet's cap on each date (yyyy-mm-dd; null: none on that date). */
    public java.util.function.Function<String, BigDecimal> caps(String sheetId) {
        Dated d = dated(sheetId, CAP);
        return date -> money(d.on(date)).orElse(null);
    }

    /** The sheet's cap in force on a date (yyyy-mm-dd); empty when there is none. */
    public Optional<BigDecimal> capOn(String sheetId, String date) {
        return money(dated(sheetId, CAP).on(date));
    }

    /**
     * The clerk limit in force for a claim of the given date, of a person of the grade: the grade's own limit in
     * force on that date when one is set, else the sheet's in force on it; empty when there is none.
     */
    public Optional<BigDecimal> clerkLimitOn(String sheetId, String grade, String date) {
        if (grade != null) {
            Optional<BigDecimal> own = money(dated(sheetId, gradeClerkLimitKey(grade)).on(date));
            if (own.isPresent()) {
                return own;
            }
        }
        return money(dated(sheetId, CLERK_LIMIT).on(date));
    }

    /** The sheet's clerk limit in force on its today; empty when there is none. */
    public Optional<BigDecimal> clerkLimit(String sheetId) {
        return money(dated(sheetId, CLERK_LIMIT).on(today(sheetId)));
    }

    /**
     * The clerk limit in force for a claim of a person of the grade: the grade's own limit in force on the
     * sheet's today when one is set, else the sheet's; empty when there is none.
     */
    public Optional<BigDecimal> clerkLimit(String sheetId, String grade) {
        if (grade != null) {
            Optional<BigDecimal> own = money(dated(sheetId, gradeClerkLimitKey(grade)).on(today(sheetId)));
            if (own.isPresent()) {
                return own;
            }
        }
        return clerkLimit(sheetId);
    }

    /** The sheet's floor in force on its today: a claim's live due is at least this (two decimals). */
    public BigDecimal floor(String sheetId) {
        return money(dated(sheetId, FLOOR).on(today(sheetId))).orElse(DEFAULT_FLOOR);
    }

    /** The sheet's floor on each date: a claim's live due is at least the floor in force on its date. */
    public java.util.function.Function<String, BigDecimal> floors(String sheetId) {
        Dated d = dated(sheetId, FLOOR);
        return date -> money(d.on(date)).orElse(DEFAULT_FLOOR);
    }

    /** The sheet's terms in force on its today (days). */
    public int terms(String sheetId) {
        return termsOn(sheetId, today(sheetId));
    }

    /** The sheet's terms in force on a date (days). */
    public int termsOn(String sheetId, String date) {
        String v = dated(sheetId, TERMS).on(date);
        return v == null || v.isEmpty() ? DEFAULT_TERMS : Integer.parseInt(v);
    }

    /**
     * The terms (days) that fix the due-by of a claim of the given grade and date: the grade's own terms
     * in force on the date, else the sheet's terms in force on it.
     */
    public int termsOn(String sheetId, String grade, String date) {
        if (grade != null) {
            String v = dated(sheetId, gradeTermsKey(grade)).on(date);
            if (v != null && !v.isEmpty()) {
                return Integer.parseInt(v);
            }
        }
        return termsOn(sheetId, date);
    }

    /** The terms of each grade that has its own in force on the sheet's today (days), by grade; a grade left out uses the sheet's terms. */
    public java.util.Map<String, Integer> gradeTerms(String sheetId) {
        String today = today(sheetId);
        java.util.Map<String, Integer> out = new java.util.TreeMap<>();
        for (String g : List.of("A", "B", "C")) {
            String v = dated(sheetId, gradeTermsKey(g)).on(today);
            if (v != null && !v.isEmpty()) {
                out.put(g, Integer.valueOf(v));
            }
        }
        return out;
    }

    /** The late percent a sheet starts with. */
    public static final BigDecimal DEFAULT_LATE_PCT = new BigDecimal("0.00");

    /** The sheet's late percent in force on its today (two decimals). */
    public BigDecimal latePct(String sheetId) {
        return money(dated(sheetId, LATE_PCT).on(today(sheetId))).orElse(DEFAULT_LATE_PCT);
    }

    /** The sheet's late percent on each date: each 30-day boundary of a claim's late charge is worked at the one in force on that boundary date. */
    public java.util.function.Function<String, BigDecimal> latePcts(String sheetId) {
        Dated d = dated(sheetId, LATE_PCT);
        return date -> money(d.on(date)).orElse(DEFAULT_LATE_PCT);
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

    /** The sheet's entry date, the default date of a new claim; empty when off. */
    public Optional<java.time.LocalDate> entryDate(String sheetId) {
        List<java.sql.Date> found = jdbc.query("SELECT entry_date FROM sheet WHERE id = ?",
                (rs, n) -> rs.getDate("entry_date"), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0).toLocalDate());
    }

    /** Set the sheet's entry date (null: off). */
    public void setEntryDate(String sheetId, java.time.LocalDate date) {
        jdbc.update("UPDATE sheet SET entry_date = ? WHERE id = ?", date == null ? null : java.sql.Date.valueOf(date),
                sheetId);
    }

    /** The default date of a new claim: the entry date while it is set, else the sheet's today. */
    public java.time.LocalDate newClaimDate(String sheetId, java.time.LocalDate today) {
        return entryDate(sheetId).orElse(today);
    }

    /** The sheet's grace days; empty when off. */
    public Optional<Integer> graceDays(String sheetId) {
        List<Integer> found = jdbc.query("SELECT grace_days FROM sheet WHERE id = ?",
                (rs, n) -> (Integer) rs.getObject("grace_days", Integer.class), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0));
    }

    /** The sheet's escalation gap in days; empty when off. */
    public Optional<Integer> escalateAfter(String sheetId) {
        List<Integer> found = jdbc.query("SELECT escalate_after FROM sheet WHERE id = ?",
                (rs, n) -> (Integer) rs.getObject("escalate_after", Integer.class), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0));
    }

    /** The sheet's review SLA in days; empty when none. */
    public Optional<Integer> reviewSla(String sheetId) {
        List<Integer> found = jdbc.query("SELECT review_sla FROM sheet WHERE id = ?",
                (rs, n) -> (Integer) rs.getObject("review_sla", Integer.class), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0));
    }

    /** The most OPEN or PENDING claims a person may have at once; empty when none. */
    public Optional<Integer> maxOpen(String sheetId) {
        List<Integer> found = jdbc.query("SELECT max_open FROM sheet WHERE id = ?",
                (rs, n) -> (Integer) rs.getObject("max_open", Integer.class), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0));
    }

    /** Set the most OPEN or PENDING claims a person may have at once (null: none). */
    public void setMaxOpen(String sheetId, Integer max) {
        jdbc.update("UPDATE sheet SET max_open = ? WHERE id = ?", max, sheetId);
    }

    /** The pending SLA in whole days; empty when none. */
    public Optional<Integer> pendingSla(String sheetId) {
        List<Integer> found = jdbc.query("SELECT pending_sla FROM sheet WHERE id = ?",
                (rs, n) -> (Integer) rs.getObject("pending_sla", Integer.class), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0));
    }

    /** Set the pending SLA in whole days (null: none). */
    public void setPendingSla(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET pending_sla = ? WHERE id = ?", days, sheetId);
    }

    /** The proof kinds a proof may be given as. */
    public static final List<String> PROOF_KIND_VALUES = List.of("receipt", "photo");

    /** The sheet's proof kinds, in the order listed; empty when none. */
    public List<String> proofKinds(String sheetId) {
        List<String> found = jdbc.query("SELECT proof_kinds FROM sheet WHERE id = ?",
                (rs, n) -> rs.getString("proof_kinds"), sheetId);
        if (found.isEmpty() || found.get(0) == null || found.get(0).isBlank()) {
            return List.of();
        }
        return List.of(found.get(0).split(","));
    }

    /** The sheet's default grade as stored; null when blank. */
    public String storedDefaultGrade(String sheetId) {
        List<String> found = jdbc.query("SELECT default_grade FROM sheet WHERE id = ?",
                (rs, n) -> rs.getString("default_grade"), sheetId);
        return found.isEmpty() || found.get(0) == null || found.get(0).isBlank() ? null : found.get(0);
    }

    /**
     * The grade a quick-added person or an import line with a blank grade takes: the default grade, A when blank or
     * when the default grade is retired.
     */
    public String defaultGrade(String sheetId) {
        String grade = storedDefaultGrade(sheetId);
        if (grade != null && !jdbc.queryForList("SELECT grade FROM retired_grade WHERE sheet_id = ? AND grade = ?",
                String.class, sheetId, grade).isEmpty()) {
            return "A";
        }
        return grade == null ? "A" : grade;
    }

    /** Set the sheet's default grade (null: blank, A). */
    public void setDefaultGrade(String sheetId, String grade) {
        jdbc.update("UPDATE sheet SET default_grade = ? WHERE id = ?", grade, sheetId);
    }

    /** Set the sheet's proof kinds, comma separated (null: none). */
    public void setProofKinds(String sheetId, String kinds) {
        jdbc.update("UPDATE sheet SET proof_kinds = ? WHERE id = ?", kinds, sheetId);
    }

    /** The sheet's mid score threshold; empty when unset. */
    public Optional<Integer> scoreMid(String sheetId) {
        List<Integer> found = jdbc.query("SELECT score_mid FROM sheet WHERE id = ?",
                (rs, n) -> (Integer) rs.getObject("score_mid", Integer.class), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0));
    }

    /** The sheet's high score threshold; empty when unset. */
    public Optional<Integer> scoreHigh(String sheetId) {
        List<Integer> found = jdbc.query("SELECT score_high FROM sheet WHERE id = ?",
                (rs, n) -> (Integer) rs.getObject("score_high", Integer.class), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0));
    }

    /** Whether the sheet's score log is on. */
    public boolean scoreLog(String sheetId) {
        List<Boolean> found = jdbc.query("SELECT score_log FROM sheet WHERE id = ?",
                (rs, n) -> rs.getBoolean("score_log"), sheetId);
        return !found.isEmpty() && Boolean.TRUE.equals(found.get(0));
    }

    /** Turn the sheet's score log on or off. */
    public void setScoreLog(String sheetId, boolean on) {
        jdbc.update("UPDATE sheet SET score_log = ? WHERE id = ?", on, sheetId);
    }

    /** Set the sheet's mid score threshold (null: unset). */
    public void setScoreMid(String sheetId, Integer value) {
        jdbc.update("UPDATE sheet SET score_mid = ? WHERE id = ?", value, sheetId);
    }

    /** Set the sheet's high score threshold (null: unset). */
    public void setScoreHigh(String sheetId, Integer value) {
        jdbc.update("UPDATE sheet SET score_high = ? WHERE id = ?", value, sheetId);
    }

    /** Set the sheet's review SLA (null: none). */
    public void setReviewSla(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET review_sla = ? WHERE id = ?", days, sheetId);
    }

    /** Set the sheet's escalation gap (null: off). */
    public void setEscalateAfter(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET escalate_after = ? WHERE id = ?", days, sheetId);
    }

    /** Set the sheet's grace days (null: off). */
    public void setGraceDays(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET grace_days = ? WHERE id = ?", days, sheetId);
    }

    /** What the late charge is worked from on the sheet on the given today (null: no charge). */
    public net.officefloor.hq.app.statement.Dues.Late late(String sheetId, java.time.LocalDate today) {
        java.time.LocalDate policy = policyDate(sheetId).orElse(today);
        return new net.officefloor.hq.app.statement.Dues.Late(today == null ? null : today.toString(),
                today == null ? DEFAULT_TERMS : termsOn(sheetId, today.toString()),
                today == null ? DEFAULT_LATE_PCT : latePcts(sheetId).apply(today.toString()),
                policy == null ? null : policy.toString(), latePcts(sheetId), graces(sheetId), roundings(sheetId));
    }

    /** The rounding mode in force on each date (half-up, half-even); null when none. */
    public java.util.function.Function<String, String> roundings(String sheetId) {
        Dated d = dated(sheetId, ROUNDING);
        return date -> {
            String v = d.on(date);
            return v == null || v.isEmpty() ? null : v;
        };
    }

    /** The rounding mode in force on the sheet's today; empty when none. */
    public Optional<String> rounding(String sheetId) {
        return Optional.ofNullable(roundings(sheetId).apply(today(sheetId)));
    }

    /** The sheet's cap in force on its today: a person's due-total is at most this (two decimals); empty when there is none. */
    public Optional<BigDecimal> cap(String sheetId) {
        return money(dated(sheetId, CAP).on(today(sheetId)));
    }

    /** The sheet's proof threshold in force on its today; empty when there is none. */
    public Optional<BigDecimal> proofThreshold(String sheetId) {
        return money(dated(sheetId, PROOF_THRESHOLD).on(today(sheetId)));
    }

    /** The sheet's proof threshold in force on a date (yyyy-mm-dd); empty when there is none. */
    public Optional<BigDecimal> proofThresholdOn(String sheetId, String date) {
        return money(dated(sheetId, PROOF_THRESHOLD).on(date));
    }

    /**
     * The proof threshold in force for a claim of the grade dated the date: the grade's own threshold in force on
     * the date when one is set, else the sheet's; empty when there is none.
     */
    public Optional<BigDecimal> proofThresholdOn(String sheetId, String grade, String date) {
        if (grade != null) {
            Optional<BigDecimal> own = money(dated(sheetId, gradeProofThresholdKey(grade)).on(date));
            if (own.isPresent()) {
                return own;
            }
        }
        return proofThresholdOn(sheetId, date);
    }

    /** The proof threshold of each grade that has its own in force on the sheet's today, by grade. */
    public java.util.Map<String, String> gradeProofThreshold(String sheetId) {
        String today = today(sheetId);
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        for (String g : List.of("A", "B", "C")) {
            money(dated(sheetId, gradeProofThresholdKey(g)).on(today)).ifPresent(v -> out.put(g, v.toPlainString()));
        }
        return out;
    }

    /** The sheet's note threshold in force on its today; empty when there is none. */
    public Optional<BigDecimal> noteThreshold(String sheetId) {
        return money(dated(sheetId, NOTE_THRESHOLD).on(today(sheetId)));
    }

    /** The sheet's note threshold in force on a date (yyyy-mm-dd); empty when there is none. */
    public Optional<BigDecimal> noteThresholdOn(String sheetId, String date) {
        return money(dated(sheetId, NOTE_THRESHOLD).on(date));
    }

    /** The sheet's review threshold in force on a date (yyyy-mm-dd); empty when there is none. */
    public Optional<BigDecimal> reviewThresholdOn(String sheetId, String date) {
        return money(dated(sheetId, REVIEW_THRESHOLD).on(date));
    }

    /** The sheet's pot (two decimals), not dated; empty when there is none. */
    public Optional<BigDecimal> pot(String sheetId) {
        List<BigDecimal> found = jdbc.query("SELECT pot FROM sheet WHERE id = ?",
                (rs, n) -> rs.getBigDecimal("pot"), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0).setScale(2));
    }

    /** Set the sheet's pot; null: none. */
    public void setPot(String sheetId, BigDecimal pot) {
        jdbc.update("UPDATE sheet SET pot = ? WHERE id = ?", pot, sheetId);
    }

    /** The sheet's alert threshold (two decimals), not dated; empty when off. */
    public Optional<BigDecimal> alertThreshold(String sheetId) {
        List<BigDecimal> found = jdbc.query("SELECT alert_threshold FROM sheet WHERE id = ?",
                (rs, n) -> rs.getBigDecimal("alert_threshold"), sheetId);
        return found.isEmpty() || found.get(0) == null ? Optional.empty() : Optional.of(found.get(0).setScale(2));
    }

    /** Set the sheet's alert threshold; null: off. */
    public void setAlertThreshold(String sheetId, BigDecimal threshold) {
        jdbc.update("UPDATE sheet SET alert_threshold = ? WHERE id = ?", threshold, sheetId);
    }

    /** The month (1 to 12) the sheet's fiscal year starts on, not dated; 1 unless set. */
    public int fiscalStartMonth(String sheetId) {
        List<Integer> found = jdbc.queryForList("SELECT fiscal_start_month FROM sheet WHERE id = ?", Integer.class,
                sheetId);
        return found.isEmpty() || found.get(0) == null ? 1 : found.get(0);
    }

    /** Set the month (1 to 12) the sheet's fiscal year starts on. */
    public void setFiscalStartMonth(String sheetId, int month) {
        jdbc.update("UPDATE sheet SET fiscal_start_month = ? WHERE id = ?", month, sheetId);
    }

    /** The id of the sheet's parent, not dated; empty when it has none. */
    public Optional<String> parent(String sheetId) {
        List<String> found = jdbc.queryForList("SELECT parent_id FROM sheet_parent WHERE child_id = ?", String.class,
                sheetId);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    /** The ids of the sheet's children: the sheets naming it as their parent, by id. */
    public List<String> children(String sheetId) {
        return jdbc.queryForList("SELECT child_id FROM sheet_parent WHERE parent_id = ? ORDER BY child_id",
                String.class, sheetId);
    }

    /** Name the sheet's parent; null: none. */
    public void setParent(String sheetId, String parent) {
        jdbc.update("DELETE FROM sheet_parent WHERE child_id = ?", sheetId);
        if (parent != null) {
            jdbc.update("INSERT INTO sheet_parent (child_id, parent_id) VALUES (?, ?)", sheetId, parent);
        }
    }

    /** Whether a sheet of this id exists (has been loaded). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** Whether the sheet is the other sheet or one of its ancestors (its parent, its parent's parent and so on). */
    public boolean isSelfOrAncestor(String sheetId, String other) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        String current = other;
        while (current != null && seen.add(current)) {
            if (current.equals(sheetId)) {
                return true;
            }
            current = parent(current).orElse(null);
        }
        return false;
    }

    /** The sheet's settings as the screen shows them. */
    public SettingsResponse settings(String sheetId) {
        return new SettingsResponse(roles(sheetId), clerkLimit(sheetId).map(BigDecimal::toPlainString).orElse(null),
                floor(sheetId).toPlainString(), terms(sheetId),
                latePct(sheetId).toPlainString(), policyDate(sheetId).map(Object::toString).orElse(null),
                periodNumberingFrom(sheetId).map(Object::toString).orElse(null), gradeTerms(sheetId),
                cap(sheetId).map(BigDecimal::toPlainString).orElse(null),
                proofThreshold(sheetId).map(BigDecimal::toPlainString).orElse(null),
                noteThreshold(sheetId).map(BigDecimal::toPlainString).orElse(null), history(sheetId),
                permissions(sheetId), graceDays(sheetId).orElse(null), delegations.all(sheetId),
                entryDate(sheetId).map(Object::toString).orElse(null), holidays(sheetId), gradeGrace(sheetId), voidReasons(sheetId),
                templates.all(sheetId), pot(sheetId).map(BigDecimal::toPlainString).orElse(null),
                alertThreshold(sheetId).map(BigDecimal::toPlainString).orElse(null),
                parent(sheetId).orElse(null), fiscalStartMonth(sheetId), escalateAfter(sheetId).orElse(null),
                reviewSla(sheetId).orElse(null), proofKinds(sheetId), storedDefaultGrade(sheetId),
                scoreMid(sheetId).orElse(null), scoreHigh(sheetId).orElse(null), scoreLog(sheetId),
                maxOpen(sheetId).orElse(null), pendingSla(sheetId).orElse(null), policyVersions(sheetId));
    }

    /** The sheet's void reasons, in the order added. */
    public List<String> voidReasons(String sheetId) {
        return jdbc.queryForList("SELECT reason FROM sheet_void_reason WHERE sheet_id = ? ORDER BY id", String.class,
                sheetId);
    }

    /** Add a void reason to the sheet: false (and nothing written) when it is already on the list. */
    public boolean addVoidReason(String sheetId, String reason) {
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_void_reason WHERE sheet_id = ? AND reason = ?",
                Integer.class, sheetId, reason);
        if (found != null && found > 0) {
            return false;
        }
        jdbc.update("INSERT INTO sheet_void_reason (sheet_id, reason) VALUES (?, ?)", sheetId, reason);
        return true;
    }

    /** The sheet's holidays (yyyy-mm-dd), earliest first. */
    public List<String> holidays(String sheetId) {
        return jdbc.query("SELECT holiday_date FROM sheet_holiday WHERE sheet_id = ? ORDER BY holiday_date",
                (rs, n) -> rs.getDate("holiday_date").toLocalDate().toString(), sheetId);
    }

    /** Add a holiday to the sheet: false (and nothing written) when the date is already on the list. */
    public boolean addHoliday(String sheetId, java.time.LocalDate date) {
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_holiday WHERE sheet_id = ? AND holiday_date = ?",
                Integer.class, sheetId, java.sql.Date.valueOf(date));
        if (found != null && found > 0) {
            return false;
        }
        jdbc.update("INSERT INTO sheet_holiday (sheet_id, holiday_date) VALUES (?, ?)", sheetId, java.sql.Date.valueOf(date));
        return true;
    }

    /**
     * The terms-th business day after the date: counting forward from the day after it, skipping every Saturday,
     * Sunday and holiday on the sheet now.
     */
    public java.time.LocalDate businessDaysAfter(String sheetId, java.time.LocalDate date, int terms) {
        return businessDaysAfter(new java.util.HashSet<>(holidays(sheetId)), date, terms);
    }

    /** The terms-th business day after the date, skipping weekends and the given holidays (yyyy-mm-dd). */
    public static java.time.LocalDate businessDaysAfter(java.util.Set<String> holidays, java.time.LocalDate date,
            int terms) {
        java.time.LocalDate d = date;
        int counted = 0;
        while (counted < terms) {
            d = d.plusDays(1);
            if (isBusinessDay(holidays, d)) {
                counted++;
            }
        }
        return d;
    }

    private static boolean isBusinessDay(java.util.Set<String> holidays, java.time.LocalDate d) {
        java.time.DayOfWeek w = d.getDayOfWeek();
        return w != java.time.DayOfWeek.SATURDAY && w != java.time.DayOfWeek.SUNDAY && !holidays.contains(d.toString());
    }
}
