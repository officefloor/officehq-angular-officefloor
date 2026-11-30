package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Data access for the claims on a sheet. */
@Repository
public class ClaimRepository {

    private static final String COLUMNS = "id, sheet_id, person_id, amount, claim_date, note, status, claim_number, settled_due, opened_by, stated, stated_due, corrects, due_by, deferred_until, proofs, split_from, late_entry, ext_ref, tags, held";

    private static final RowMapper<Claim> ROW = (rs, n) -> new Claim(rs.getLong("id"), rs.getString("sheet_id"),
            rs.getLong("person_id"), rs.getBigDecimal("amount"), rs.getDate("claim_date").toLocalDate(),
            rs.getString("note"), ClaimStatus.valueOf(rs.getString("status")),
            rs.getString("claim_number"), rs.getBigDecimal("settled_due"),
            rs.getString("opened_by"), rs.getBoolean("stated"), rs.getBigDecimal("stated_due"),
            rs.getString("corrects"), rs.getDate("due_by").toLocalDate(),
            rs.getDate("deferred_until") == null ? null : rs.getDate("deferred_until").toLocalDate(),
            rs.getInt("proofs"), rs.getString("split_from"), rs.getBoolean("late_entry"), rs.getString("ext_ref"), rs.getString("tags"), rs.getBoolean("held"));

    private final JdbcTemplate jdbc;
    private final net.officefloor.hq.app.setting.SettingRepository settings;

    public ClaimRepository(JdbcTemplate jdbc, net.officefloor.hq.app.setting.SettingRepository settings) {
        this.jdbc = jdbc;
        this.settings = settings;
    }

    /**
     * The cap of the period the claim belongs to (the one its due-by falls in) when the claim's person
     * already has that many OPEN or PENDING claims in it, other than the claim itself; null when the
     * claim may be opened under its period's cap (or its period has none, or it is in no period).
     */
    public Integer capReached(Claim claim) {
        List<Object[]> period = jdbc.query("SELECT from_date, to_date, claim_cap FROM period WHERE sheet_id = ?"
                + " AND claim_cap IS NOT NULL AND from_date <= ? AND to_date >= ? ORDER BY from_date, id",
                (rs, n) -> new Object[] { rs.getDate(1), rs.getDate(2), rs.getInt(3) }, claim.sheetId(),
                Date.valueOf(claim.dueBy()), Date.valueOf(claim.dueBy()));
        if (period.isEmpty()) return null;
        int cap = (Integer) period.get(0)[2];
        Integer held = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? AND id <> ?"
                + " AND status IN ('OPEN', 'PENDING') AND due_by >= ? AND due_by <= ?", Integer.class, claim.sheetId(),
                claim.personId(), claim.id(), period.get(0)[0], period.get(0)[1]);
        return held != null && held >= cap ? cap : null;
    }

    /** How many OPEN or PENDING claims the claim's person has, other than the claim itself. */
    public int openOrPendingOf(Claim claim) {
        Integer held = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? AND id <> ?"
                + " AND status IN ('OPEN', 'PENDING')", Integer.class, claim.sheetId(), claim.personId(), claim.id());
        return held == null ? 0 : held;
    }

    /** Whether the sheet has been loaded (and so exists). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    public boolean personOnSheet(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND id = ?",
                Integer.class, sheetId, personId);
        return n != null && n > 0;
    }

    /** The date the person is retired from, or null when they are not retired. */
    public LocalDate retiredFrom(String sheetId, long personId) {
        List<LocalDate> found = jdbc.query("SELECT retired_from FROM person WHERE sheet_id = ? AND id = ?",
                (rs, n) -> rs.getDate("retired_from") == null ? null : rs.getDate("retired_from").toLocalDate(),
                sheetId, personId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The person's past retirements as from-date and the day unretired, oldest first. */
    public List<LocalDate[]> pastRetirements(String sheetId, long personId) {
        return jdbc.query("SELECT from_date, to_date FROM person_retirement WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                (rs, n) -> new LocalDate[] { rs.getObject(1, LocalDate.class), rs.getObject(2, LocalDate.class) },
                sheetId, personId);
    }

    /** The users watching a person on the sheet, in the order they started watching. */
    public List<String> watchers(String sheetId, long personId) {
        return jdbc.queryForList("SELECT user_name FROM person_watch WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                String.class, sheetId, personId);
    }

    /** The name of a person on the sheet. */
    public String personName(String sheetId, long personId) {
        return jdbc.queryForObject("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, personId);
    }

    /** The sheet's today: the default date of a claim. */
    /** Whether the user is the approver of the claim's person. */
    public boolean isApprover(Claim claim, String user) {
        if (user == null || user.isBlank()) return false;
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_approver WHERE sheet_id = ? AND person_id = ? AND user_name = ?",
                Integer.class, claim.sheetId(), claim.personId(), user);
        return n != null && n > 0;
    }

    /** The reason of the person's flag while it is in force on the sheet's today (on or before its until-date); null otherwise. */
    public String flagInForce(String sheetId, long personId) {
        List<String> found = jdbc.queryForList("SELECT f.reason FROM person_flag f JOIN sheet s ON s.id = f.sheet_id"
                + " WHERE f.sheet_id = ? AND f.person_id = ? AND s.today <= f.until_date", String.class, sheetId, personId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Whether the user may open a claim of the claim's person: anyone unless the person is flagged, then only a steward. */
    public boolean flagAllowsOpen(Claim claim, String user) {
        return flagInForce(claim.sheetId(), claim.personId()) == null
                || net.officefloor.hq.app.setting.SettingRepository.STEWARD.equals(settings.roleOf(claim.sheetId(), user));
    }

    public LocalDate today(String sheetId) {
        return jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId).toLocalDate();
    }

    /** The default date of a new claim: the sheet's entry date while it is set, else the sheet's today. */
    public LocalDate entryDate(String sheetId) {
        String v = settingValue(sheetId, "entry-date");
        return v == null || v.isEmpty() ? today(sheetId) : LocalDate.parse(v);
    }

    /** The person's claims, newest first. */
    public List<Claim> listOfPerson(String sheetId, long personId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY listed DESC, id DESC",
                ROW, sheetId, personId);
    }

    /**
     * Keeps the claim as it stands now in its history, as made on the sheet's today: what a statement
     * taken as of a date reads it back from.
     */
    public void snapshot(String sheetId, long claimId) {
        jdbc.update("INSERT INTO claim_history (sheet_id, claim_id, made_on, person_id, amount, claim_date, note, status,"
                + " claim_number, settled_due, opened_by, stated, stated_due, corrects, due_by, deferred_until, proofs,"
                + " split_from, late_entry, ext_ref, tags, held) SELECT c.sheet_id, c.id, s.today, c.person_id, c.amount, c.claim_date, c.note,"
                + " c.status, c.claim_number, c.settled_due, c.opened_by, c.stated, c.stated_due, c.corrects, c.due_by,"
                + " c.deferred_until, c.proofs, c.split_from, c.late_entry, c.ext_ref, c.tags, c.held FROM claim c JOIN sheet s ON s.id = c.sheet_id"
                + " WHERE c.sheet_id = ? AND c.id = ?", sheetId, claimId);
    }

    /** Keeps the claim in its history when the change went through; whether it did. */
    private boolean kept(boolean changed, String sheetId, long claimId) {
        if (changed) snapshot(sheetId, claimId);
        return changed;
    }

    /**
     * Each claim on the sheet as it stood at the end of the last change made to it while the sheet's
     * today was on or before the date, by claim id. A claim whose history begins after the date (not
     * added yet) is absent; one with no history at all stands as it is now.
     */
    public java.util.Map<Long, Claim> asOf(String sheetId, LocalDate date) {
        java.util.Map<Long, Claim> out = new java.util.LinkedHashMap<>();
        java.util.Set<Long> logged = new java.util.HashSet<>();
        jdbc.query("SELECT claim_id AS id, sheet_id, person_id, amount, claim_date, note, status, claim_number, settled_due,"
                + " opened_by, stated, stated_due, corrects, due_by, deferred_until, proofs, split_from, late_entry, ext_ref, tags, held, made_on"
                + " FROM claim_history WHERE sheet_id = ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    long id = rs.getLong("id");
                    logged.add(id);
                    if (!rs.getDate("made_on").toLocalDate().isAfter(date)) out.put(id, ROW.mapRow(rs, 0));
                }, sheetId);
        for (Claim c : list(sheetId)) {
            if (!logged.contains(c.id())) out.put(c.id(), c);
        }
        return out;
    }

    /** Every claim on the sheet as it stood at the end of the date (see {@link #asOf}), newest first. */
    public List<Claim> listAsOf(String sheetId, LocalDate date) {
        java.util.Map<Long, Claim> then = asOf(sheetId, date);
        List<Claim> out = new java.util.ArrayList<>();
        for (Long id : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? ORDER BY listed DESC, id DESC", Long.class, sheetId)) {
            Claim c = then.get(id);
            if (c != null) out.add(c);
        }
        return out;
    }

    /** Every claim's status log lines on the sheet logged on or before the date, by claim id, oldest first. */
    public java.util.Map<Long, List<String>> logsAsOf(String sheetId, LocalDate date) {
        java.util.Map<Long, List<String>> logs = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, status, logged_by, log_date, due FROM claim_log WHERE sheet_id = ? AND log_date <= ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> logs
                        .computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>()).add(logLine(rs)),
                sheetId, Date.valueOf(date));
        return logs;
    }

    /** Binds the claim to its stated figure, or unbinds it. */
    public void updateStated(Claim claim) {
        jdbc.update("UPDATE claim SET stated = ?, stated_due = ? WHERE sheet_id = ? AND id = ?",
                claim.stated(), claim.statedDue(), claim.sheetId(), claim.id());
        snapshot(claim.sheetId(), claim.id());
    }

    /**
     * The figure the claim shows and totals now: its settled due when settled with one, else the
     * due (late charge and floor included) a statement bound it to (pending or not), else its live due; null when it has none (n/a).
     */
    public BigDecimal figure(Claim claim) {
        if (claim.settledDue() != null) return claim.settledDue();
        if (claim.bound()) return claim.statedDue();
        return currentDue(claim);
    }

    /**
     * What the claim is due now: its figure raised to the floor in force on its date, plus the late charge
     * worked out on that floored figure (the floor applied before the late charge). A settled
     * claim's settled due is frozen as it was settled; a correction takes no floor and no late charge;
     * null when it has no figure (n/a).
     */
    public BigDecimal due(Claim claim) {
        BigDecimal figure = figure(claim);
        if (figure == null || claim.settledDue() != null) return figure;
        // A bound claim's figure is its due as the statement showed it, late charge and floor included.
        if (claim.bound()) return figure;
        if (claim.isCorrection()) return figure;
        BigDecimal floored = figure.max(settings.floorOn(claim.sheetId(), claim.date()));
        return floored.add(lateCharge(claim, floored));
    }

    /**
     * The late charge on an overdue claim (open or pending, its due-by, fixed when it was created, before
     * the sheet's today): for each full 30 days it is overdue, the late percent in force on that boundary date
     * (the due-by plus 30, 60, 90 ... days) of its figure plus the charges of the boundaries before it (compounding), rounded to whole cents as {@link #rounding} says, and the
     * charges added up (a boundary whose percent is 0.00 adds nothing); zero otherwise. It follows the sheet's today, except
     * on a claim a statement binds: its bound figure already holds the charge as the statement showed it.
     */
    public BigDecimal lateCharge(Claim claim, BigDecimal figure) {
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        // A correction never takes a late charge.
        if (figure == null || !claim.status().isOpen() || claim.isCorrection()) return zero;
        // A bound claim's figure already holds the late charge its statement showed.
        if (claim.bound()) return zero;
        // A waived claim bears no late charge.
        if (waivedOn(claim.sheetId(), claim.id()) != null) return zero;
        LocalDate today = today(claim.sheetId());
        // A deferred claim is not overdue.
        if (claim.deferredOn(today)) return zero;
        LocalDate from = overdueFrom(claim);
        long days = java.time.temporal.ChronoUnit.DAYS.between(from, today);
        long periods = days > 0 ? days / 30 : 0;
        if (periods == 0) return zero;
        java.math.RoundingMode mode = rounding(claim);
        BigDecimal total = zero;
        for (long n = 1; n <= periods; n++) {
            BigDecimal pct = settings.latePctOn(claim.sheetId(), from.plusDays(30 * n));
            if (pct.signum() == 0) continue;
            total = total.add(figure.add(total).multiply(pct).movePointLeft(2).setScale(2, mode));
        }
        return total;
    }

    /**
     * The date a claim goes overdue after (it is overdue once this is before the sheet's today): its due-by plus
     * the grace days in force on its date of its person's grade in force on that date (none when that grade has none).
     * The late charge's 30-day boundaries count from it too.
     */
    public LocalDate overdueFrom(Claim claim) {
        if (claim.dueBy() == null) return null;
        String grade = gradeOn(claim);
        if (grade == null) return claim.dueBy();
        return claim.dueBy().plusDays(settings.gradeGraceOn(claim.sheetId(), grade, claim.date()));
    }

    /** The grade of the claim's person in force on the claim's date; null when it has none. */
    /** The claim's person's grade on the date; null when none is recorded then. */
    public String gradeAt(Claim claim, java.time.LocalDate date) {
        List<String> grade = jdbc.queryForList("SELECT g.grade FROM person_grade g WHERE g.sheet_id = ? AND g.person_id = ?"
                + " AND (g.from_date IS NULL OR g.from_date <= ?)"
                + " ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY", String.class, claim.sheetId(),
                claim.personId(), Date.valueOf(date));
        return grade.isEmpty() ? null : grade.get(0);
    }

    public String gradeOn(Claim claim) {
        List<String> grade = jdbc.queryForList("SELECT g.grade FROM person_grade g WHERE g.sheet_id = ? AND g.person_id = ?"
                + " AND (g.from_date IS NULL OR g.from_date <= ?)"
                + " ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY", String.class, claim.sheetId(),
                claim.personId(), Date.valueOf(claim.date()));
        return grade.isEmpty() ? null : grade.get(0);
    }

    /**
     * How the claim's live figures round: half up when the date it rounds by is before the sheet's
     * policy date (blank for the sheet's today), else half to even. A correction rounds by the date of
     * the settled claim of its person it corrects, not its own. A rounding mode in force on that date
     * (the sheet's rounding setting) decides instead, when there is one.
     */
    public java.math.RoundingMode rounding(Claim claim) {
        LocalDate by = roundingDate(claim);
        java.math.RoundingMode set = settings.roundingOn(claim.sheetId(), by);
        if (set != null) return set;
        String v = settingValue(claim.sheetId(), "policy-date");
        LocalDate policy = v == null || v.isEmpty() ? today(claim.sheetId()) : LocalDate.parse(v);
        return by.isBefore(policy) ? java.math.RoundingMode.HALF_UP
                : java.math.RoundingMode.HALF_EVEN;
    }

    /** The date the claim rounds by: the corrected claim's date for a correction, else its own. */
    private LocalDate roundingDate(Claim claim) {
        if (!claim.isCorrection() || claim.corrects() == null) return claim.date();
        List<LocalDate> found = jdbc.query("SELECT claim_date FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND claim_number = ? AND status = 'SETTLED' ORDER BY id FETCH FIRST 1 ROW ONLY",
                (rs, n) -> rs.getDate(1).toLocalDate(), claim.sheetId(), claim.personId(), claim.corrects());
        return found.isEmpty() ? claim.date() : found.get(0);
    }

    /**
     * The terms in days a claim of the person dated on the date takes: the person's own in force on that
     * date when they have them (the dated terms whose from-date is the latest on or before it, else those
     * from the beginning of time), else those of the person's grade in
     * force on that date (the setting terms-<grade> in force then), or the sheet's terms in force then when
     * that grade has none (14 before any from-date).
     */
    public int termsOn(String sheetId, long personId, LocalDate date) {
        // the person's own dated terms in force then (null there: none), else those from the beginning of time
        List<Object[]> dated = jdbc.query("SELECT terms FROM person_terms WHERE sheet_id = ? AND person_id = ?"
                + " AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY",
                (rs, n) -> new Object[] { rs.getObject(1) }, sheetId, personId, Date.valueOf(date));
        if (!dated.isEmpty()) {
            if (dated.get(0)[0] != null) return ((Number) dated.get(0)[0]).intValue();
        } else {
            List<Integer> own = jdbc.query("SELECT terms FROM person WHERE sheet_id = ? AND id = ?",
                    (rs, n) -> (Integer) rs.getObject(1), sheetId, personId);
            if (!own.isEmpty() && own.get(0) != null) return own.get(0);
        }
        List<String> grade = jdbc.queryForList("SELECT g.grade FROM person_grade g WHERE g.sheet_id = ? AND g.person_id = ?"
                + " AND (g.from_date IS NULL OR g.from_date <= ?)"
                + " ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY", String.class, sheetId, personId, date);
        return settings.gradeTermsOn(sheetId, grade.isEmpty() ? null : grade.get(0), date);
    }

    /**
     * The due-by a claim of the person dated on the date would be fixed with if created now: the terms in
     * force on the sheet's today (the day it is created), counted in business days after its date (see
     * {@link #businessDaysAfter}).
     */
    public LocalDate dueByOf(String sheetId, long personId, LocalDate date) {
        return businessDaysAfter(sheetId, date, termsOn(sheetId, personId, today(sheetId)));
    }

    /**
     * The terms-th business day after the date: counting forward from the day after it, skipping every
     * Saturday, Sunday and holiday on the sheet now. Terms of 0 leave the date itself.
     */
    private LocalDate businessDaysAfter(String sheetId, LocalDate date, int terms) {
        java.util.Set<LocalDate> holidays = java.util.Set.copyOf(jdbc.query(
                "SELECT holiday_date FROM holiday WHERE sheet_id = ? AND holiday_date > ?",
                (rs, n) -> rs.getDate(1).toLocalDate(), sheetId, Date.valueOf(date)));
        return BusinessDays.after(date, terms, holidays);
    }

    /**
     * Re-fixes the due-by of every claim on the sheet that is not SETTLED or VOID and whose due-by is on or
     * after the holiday, other than one whose due-by a steward set directly: the terms it was fixed with, counted in business days from its date over the
     * holidays on the sheet now. A claim whose due-by moves is kept in its history.
     */
    public void refixDueBys(String sheetId, LocalDate holiday) {
        record Fix(long id, long personId, LocalDate date, LocalDate dueBy, Integer terms, LocalDate createdOn) {
        }
        List<Fix> fixes = jdbc.query("SELECT id, person_id, claim_date, due_by, fixed_terms, created_on FROM claim WHERE sheet_id = ?"
                + " AND status NOT IN ('SETTLED', 'VOID', 'DELETED') AND NOT due_by_set AND due_by >= ? ORDER BY id",
                (rs, n) -> new Fix(rs.getLong(1), rs.getLong(2), rs.getDate(3).toLocalDate(), rs.getDate(4).toLocalDate(),
                        (Integer) rs.getObject(5), rs.getDate(6) == null ? rs.getDate(3).toLocalDate() : rs.getDate(6).toLocalDate()),
                sheetId, Date.valueOf(holiday));
        for (Fix fix : fixes) {
            int terms = fix.terms() != null ? fix.terms() : termsOn(sheetId, fix.personId(), fix.createdOn());
            LocalDate dueBy = businessDaysAfter(sheetId, fix.date(), terms);
            if (dueBy.equals(fix.dueBy())) continue;
            jdbc.update("UPDATE claim SET due_by = ? WHERE sheet_id = ? AND id = ?", Date.valueOf(dueBy), sheetId, fix.id());
            snapshot(sheetId, fix.id());
        }
    }

    /**
     * The due-by a claim dated on the date would be fixed with for a person not on the sheet yet, added
     * with the grade and no terms of their own: the grade's terms in force on the sheet's today (the day it
     * is created), in business days after its date.
     */
    public LocalDate dueByOfNew(String sheetId, String grade, LocalDate date) {
        return businessDaysAfter(sheetId, date, settings.gradeTermsOn(sheetId, grade, today(sheetId)));
    }

    private String settingValue(String sheetId, String key) {
        List<String> found = jdbc.queryForList(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?", String.class,
                sheetId, key);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Orders the claims in list order: people by their place in the list, then each person's
     * claims as listed, newest first (a moved claim is listed as its new person's newest).
     */
    public void sortInListOrder(String sheetId, List<Claim> claims) {
        java.util.Map<Long, Integer> position = new java.util.HashMap<>();
        for (Long id : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? ORDER BY listed DESC, id DESC", Long.class, sheetId)) {
            position.put(id, position.size());
        }
        java.util.Map<Long, Integer> people = new java.util.HashMap<>();
        for (Long id : jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY position, id", Long.class, sheetId)) {
            people.put(id, people.size());
        }
        claims.sort(java.util.Comparator.comparingInt((Claim c) -> people.getOrDefault(c.personId(), Integer.MAX_VALUE))
                .thenComparingLong(Claim::personId)
                .thenComparingInt(c -> position.getOrDefault(c.id(), Integer.MAX_VALUE)));
    }

    /** Every claim on the sheet, newest first. */
    public List<Claim> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? ORDER BY listed DESC, id DESC", ROW, sheetId);
    }

    public Optional<Claim> find(String sheetId, long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND id = ?", ROW, sheetId, id)
                .stream().findFirst();
    }

    public Claim insert(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String by,
            String corrects, String ref, String tags) {
        // the terms in force on the day the claim is created (the sheet's today), not on its date
        LocalDate createdOn = today(sheetId);
        int terms = termsOn(sheetId, personId, createdOn);
        LocalDate dueBy = businessDaysAfter(sheetId, date, terms);
        // A claim belongs to the period its due-by falls in.
        Integer soft = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND closed AND soft"
                + " AND from_date <= ? AND to_date >= ?", Integer.class, sheetId, dueBy, dueBy);
        boolean late = soft != null && soft > 0;
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, created_by, corrects, due_by, late_entry, ext_ref, tags, fixed_terms, created_on)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setDate(4, Date.valueOf(date));
            ps.setString(5, note);
            ps.setString(6, by);
            if (corrects == null) ps.setNull(7, java.sql.Types.VARCHAR);
            else ps.setString(7, corrects);
            ps.setDate(8, Date.valueOf(dueBy));
            ps.setBoolean(9, late);
            if (ref == null) ps.setNull(10, java.sql.Types.VARCHAR);
            else ps.setString(10, ref);
            if (tags == null) ps.setNull(11, java.sql.Types.VARCHAR);
            else ps.setString(11, tags);
            ps.setInt(12, terms);
            ps.setDate(13, Date.valueOf(createdOn));
            return ps;
        }, keys);
        snapshot(sheetId, keys.getKey().longValue());
        recordTags(sheetId, tags);
        return new Claim(keys.getKey().longValue(), sheetId, personId, amount, date, note, ClaimStatus.DRAFT, null, null, null, false, null,
                corrects, dueBy, null, 0, null, late, ref, tags, false);
    }

    /**
     * Inserts the draft claim split off the open claim with the number: as {@link #insert}, its due-by
     * fixed now from the terms in force on its date, naming the number it was split from and carrying the original's tags.
     */
    public Claim insertSplit(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String by,
            String splitFrom, String tags) {
        Claim added = insert(sheetId, personId, amount, date, note, by, null, null, tags);
        jdbc.update("UPDATE claim SET split_from = ? WHERE sheet_id = ? AND id = ?", splitFrom, sheetId, added.id());
        snapshot(sheetId, added.id());
        return new Claim(added.id(), sheetId, personId, amount, date, note, ClaimStatus.DRAFT, null, null, null, false,
                null, null, added.dueBy(), null, 0, splitFrom, added.lateEntry(), null, tags, false);
    }

    /**
     * Leaves the split claim its remaining amount, unbound from any statement, only while it is still open
     * with the amount it was read with: whether it was split.
     */
    public boolean split(Claim claim, BigDecimal from) {
        return kept(jdbc.update("UPDATE claim SET amount = ?, stated = FALSE, stated_due = NULL WHERE sheet_id = ? AND id = ?"
                + " AND status = 'OPEN' AND amount = ?", claim.amount(), claim.sheetId(), claim.id(), from) == 1, claim.sheetId(), claim.id());
    }

    /**
     * Moves the claim to another person, only if it is still with the person and in the status it was
     * read with: it loses any figure a statement bound it to and is listed as its new person's newest
     * claim; when it has a number, it is given the next number in its sequence (taken only once the move went through, so a refused move never
     * takes one; its old number is never given again). The moved claim, or null when it was not moved.
     */
    public Claim reassign(Claim claim, long toPersonId) {
        boolean moved = jdbc.update("UPDATE claim SET person_id = ?, stated = FALSE, stated_due = NULL,"
                + " listed = NEXT VALUE FOR claim_listed_seq WHERE sheet_id = ? AND id = ? AND person_id = ? AND status = ?",
                toPersonId, claim.sheetId(), claim.id(), claim.personId(), claim.status().name()) == 1;
        if (!moved) return null;
        Claim result = claim.withPerson(toPersonId);
        if (claim.number() != null) {
            String number = nextNumber(claim.sheetId(), claim.dueBy());
            jdbc.update("UPDATE claim SET claim_number = ? WHERE sheet_id = ? AND id = ?", number, claim.sheetId(), claim.id());
            result = result.withStatus(result.status(), number);
        }
        snapshot(claim.sheetId(), claim.id());
        return result;
    }

    /**
     * Defers the claim until its deferred-until date, keeping what a statement bound it to, only while it
     * is still open: whether it was deferred.
     */
    public boolean defer(Claim claim) {
        return kept(jdbc.update("UPDATE claim SET deferred_until = ? WHERE sheet_id = ? AND id = ?"
                + " AND status = 'OPEN'", Date.valueOf(claim.deferredUntil()), claim.sheetId(), claim.id()) == 1, claim.sheetId(), claim.id());
    }

    /** Adds a proof to the claim, only while it is still in the status it was read with: whether it was added. */
    public boolean addProof(Claim claim, ProofKind kind) {
        return kept(jdbc.update("UPDATE claim SET proofs = proofs + 1, proof_photos = proof_photos + ?"
                + " WHERE sheet_id = ? AND id = ? AND status = ? AND proofs = ?",
                kind == ProofKind.PHOTO ? 1 : 0, claim.sheetId(), claim.id(), claim.status().name(), claim.proofs()) == 1,
                claim.sheetId(), claim.id());
    }

    /** How many of each claim's proofs on the sheet are photos, by claim id (claims with none are left out). */
    public java.util.Map<Long, Integer> proofPhotosOf(String sheetId) {
        java.util.Map<Long, Integer> out = new java.util.HashMap<>();
        jdbc.query("SELECT id, proof_photos FROM claim WHERE sheet_id = ? AND proof_photos > 0",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out.put(rs.getLong("id"), rs.getInt("proof_photos")), sheetId);
        return out;
    }

    /** How many of the claim's proofs are of the kind (every proof that is not a photo is a receipt). */
    public int proofCount(String sheetId, long claimId, ProofKind kind) {
        List<Integer> found = jdbc.query("SELECT proofs, proof_photos FROM claim WHERE sheet_id = ? AND id = ?",
                (rs, n) -> kind == ProofKind.PHOTO ? rs.getInt("proof_photos") : rs.getInt("proofs") - rs.getInt("proof_photos"),
                sheetId, claimId);
        return found.isEmpty() ? 0 : found.get(0);
    }

    /**
     * Locks the claim for the user's open editor, only while it is a draft and not locked by another
     * user (the user's own lock is taken again): whether the user holds the lock now.
     */
    public boolean lock(Claim claim, String user) {
        return jdbc.update("UPDATE claim SET locked_by = ? WHERE sheet_id = ? AND id = ? AND status = 'DRAFT'"
                + " AND (locked_by IS NULL OR locked_by = ?)", user, claim.sheetId(), claim.id(), user) == 1;
    }

    /** Releases the user's lock on the claim; another user's lock stays. */
    public void unlock(Claim claim, String user) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND id = ? AND locked_by = ?",
                claim.sheetId(), claim.id(), user);
    }

    /** Releases every lock on the sheet's claims (the sheet's today changed). */
    public void unlockAll(String sheetId) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND locked_by IS NOT NULL", sheetId);
    }

    /** The user whose open editor locks the claim; null when none does. */
    /** The user who last edited the claim through its form or amount entry; null when never edited. */
    public String editedBy(String sheetId, long claimId) {
        List<String> found = jdbc.queryForList("SELECT edited_by FROM claim WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, claimId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Records the user who last edited the claim. */
    public void markEdited(String sheetId, long claimId, String user) {
        jdbc.update("UPDATE claim SET edited_by = ? WHERE sheet_id = ? AND id = ?", user, sheetId, claimId);
    }

    public String lockedBy(String sheetId, long claimId) {
        List<String> found = jdbc.queryForList("SELECT locked_by FROM claim WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, claimId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The user locking each locked claim on the sheet, by claim id. */
    public java.util.Map<Long, String> locksOf(String sheetId) {
        java.util.Map<Long, String> locks = new java.util.HashMap<>();
        jdbc.query("SELECT id, locked_by FROM claim WHERE sheet_id = ? AND locked_by IS NOT NULL",
                rs -> { locks.put(rs.getLong("id"), rs.getString("locked_by")); }, sheetId);
        return locks;
    }

    /** The number of the bulk-settle batch that settled the claim; null when none did. */
    public Integer batchOf(String sheetId, long claimId) {
        List<Integer> found = jdbc.query("SELECT settle_batch FROM claim WHERE sheet_id = ? AND id = ?",
                (rs, n) -> (Integer) rs.getObject("settle_batch", Integer.class), sheetId, claimId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The number of the bulk-settle batch that settled each such claim on the sheet, by claim id. */
    public java.util.Map<Long, Integer> batchesOf(String sheetId) {
        java.util.Map<Long, Integer> out = new java.util.HashMap<>();
        jdbc.query("SELECT id, settle_batch FROM claim WHERE sheet_id = ? AND settle_batch IS NOT NULL",
                rs -> { out.put(rs.getLong("id"), rs.getInt("settle_batch")); }, sheetId);
        return out;
    }

    /**
     * The number of the bulk-settle batch that settled each such claim on the sheet, by claim id, as it
     * stood at the end of the date: only the batches made on or before it.
     */
    public java.util.Map<Long, Integer> batchesAsOf(String sheetId, LocalDate date) {
        java.util.Map<Long, Integer> out = new java.util.HashMap<>();
        jdbc.query("SELECT id, settle_batch FROM claim WHERE sheet_id = ? AND settle_batch IS NOT NULL"
                + " AND (settle_batch_on IS NULL OR settle_batch_on <= ?)",
                rs -> { out.put(rs.getLong("id"), rs.getInt("settle_batch")); }, sheetId, java.sql.Date.valueOf(date));
        return out;
    }

    /** The number of the sheet's last bulk-settle batch; 0 when there has been none. */
    public int lastBatch(String sheetId) {
        List<Integer> found = jdbc.queryForList("SELECT last_settle_batch FROM sheet WHERE id = ?", Integer.class, sheetId);
        return found.isEmpty() || found.get(0) == null ? 0 : found.get(0);
    }

    /** Starts the sheet's next bulk-settle batch: its number (1, 2, ... per sheet). */
    public int nextBatch(String sheetId) {
        jdbc.update("UPDATE sheet SET last_settle_batch = last_settle_batch + 1 WHERE id = ?", sheetId);
        return jdbc.queryForObject("SELECT last_settle_batch FROM sheet WHERE id = ?", Integer.class, sheetId);
    }

    /** Marks the claim as settled by the batch. */
    public void setBatch(String sheetId, long claimId, int batch) {
        jdbc.update("UPDATE claim SET settle_batch = ?, settle_batch_on = (SELECT today FROM sheet WHERE id = ?)"
                + " WHERE sheet_id = ? AND id = ?", batch, sheetId, sheetId, claimId);
    }

    /** The last day the claim was reminded, or null when never reminded. */
    /**
     * Sets the claim's due-by directly, while the claim is still in the status and due-by it was loaded with; a
     * due-by set this way stays as set (see {@link #refixDueBys}). Kept in the claim's history.
     */
    public boolean setDueBy(Claim claim, LocalDate dueBy) {
        return kept(jdbc.update("UPDATE claim SET due_by = ?, due_by_set = TRUE WHERE sheet_id = ? AND id = ? AND status = ? AND due_by = ?",
                Date.valueOf(dueBy), claim.sheetId(), claim.id(), claim.status().name(), Date.valueOf(claim.dueBy())) == 1,
                claim.sheetId(), claim.id());
    }

    /** Assigns the review of the claim to the user, while the claim is still in the status it was loaded in. */
    public boolean setReviewAssigned(Claim claim, String assignee) {
        return jdbc.update("UPDATE claim SET review_assigned = ? WHERE sheet_id = ? AND id = ? AND status = ?",
                assignee, claim.sheetId(), claim.id(), claim.status().name()) == 1;
    }

    /** The user the claim is assigned to for review (null when never assigned). */
    public String reviewAssignedOf(String sheetId, long claimId) {
        List<String> found = jdbc.query("SELECT review_assigned FROM claim WHERE sheet_id = ? AND id = ?",
                (rs, n) -> rs.getString(1), sheetId, claimId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Every assigned claim's review user on the sheet, by claim id. */
    public java.util.Map<Long, String> reviewAssignedOf(String sheetId) {
        java.util.Map<Long, String> out = new java.util.HashMap<>();
        jdbc.query("SELECT id, review_assigned FROM claim WHERE sheet_id = ? AND review_assigned IS NOT NULL",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out.put(rs.getLong(1), rs.getString(2)), sheetId);
        return out;
    }

    public LocalDate remindedOn(String sheetId, long claimId) {
        List<LocalDate> found = jdbc.query("SELECT reminded_on FROM claim WHERE sheet_id = ? AND id = ?",
                (rs, n) -> rs.getDate("reminded_on") == null ? null : rs.getDate("reminded_on").toLocalDate(),
                sheetId, claimId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Every reminded claim's last reminded day on the sheet, yyyy-mm-dd, by claim id. */
    public java.util.Map<Long, String> remindersOf(String sheetId) {
        java.util.Map<Long, String> out = new java.util.HashMap<>();
        jdbc.query("SELECT id, reminded_on FROM claim WHERE sheet_id = ? AND reminded_on IS NOT NULL",
                rs -> { out.put(rs.getLong("id"), rs.getDate("reminded_on").toLocalDate().toString()); }, sheetId);
        return out;
    }

    /**
     * Reminds the claim on the day, only while it is still in the status it was read with and not yet
     * reminded on that day: whether it was reminded.
     */
    public boolean remind(Claim claim, LocalDate day) {
        return jdbc.update("UPDATE claim SET reminded_on = ? WHERE sheet_id = ? AND id = ? AND status = ?"
                + " AND (reminded_on IS NULL OR reminded_on <> ?)", Date.valueOf(day), claim.sheetId(), claim.id(),
                claim.status().name(), Date.valueOf(day)) == 1;
    }

    /** The day the claim's late charge was waived, or null when it was never waived. */
    public LocalDate waivedOn(String sheetId, long claimId) {
        List<LocalDate> found = jdbc.query("SELECT waived_on FROM claim WHERE sheet_id = ? AND id = ?",
                (rs, n) -> rs.getDate("waived_on") == null ? null : rs.getDate("waived_on").toLocalDate(),
                sheetId, claimId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The ids of every claim on the sheet whose late charge is waived (by the date, when given; null for now). */
    public java.util.Set<Long> waivedOf(String sheetId, LocalDate by) {
        return new java.util.HashSet<>(by == null
                ? jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND waived_on IS NOT NULL", Long.class, sheetId)
                : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND waived_on <= ?", Long.class, sheetId,
                        Date.valueOf(by)));
    }

    /**
     * Waives the claim's late charge on the day, only while it is still in the status it was read with and
     * not yet waived: whether it was waived.
     */
    public boolean waive(Claim claim, LocalDate day) {
        return jdbc.update("UPDATE claim SET waived_on = ? WHERE sheet_id = ? AND id = ? AND status = ? AND waived_on IS NULL",
                Date.valueOf(day), claim.sheetId(), claim.id(), claim.status().name()) == 1;
    }

    /**
     * Holds or releases the claim, only while it is still in the status and hold it was read with:
     * whether it changed. The change is kept in the claim's history.
     */
    public boolean setHeld(Claim claim, boolean held) {
        return kept(jdbc.update("UPDATE claim SET held = ? WHERE sheet_id = ? AND id = ? AND status = ? AND held = ?",
                held, claim.sheetId(), claim.id(), claim.status().name(), claim.held()) == 1, claim.sheetId(), claim.id());
    }

    /** Escalates the claim, only when it was never escalated before: whether it was escalated now. */
    public boolean escalate(Claim claim) {
        return jdbc.update("UPDATE claim SET escalated = TRUE WHERE sheet_id = ? AND id = ? AND escalated = FALSE",
                claim.sheetId(), claim.id()) == 1;
    }

    /** Whether a claim on the sheet other than the one with the id (null for none) carries the reference, compared without regard to case. */
    public boolean refUsed(String sheetId, String ref, Long exceptId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND LOWER(ext_ref) = LOWER(?) AND id <> ?",
                Integer.class, sheetId, ref, exceptId == null ? -1L : exceptId);
        return n != null && n > 0;
    }

    /** Saves the edited values of a claim, only while it is still a draft: whether it was saved. */
    public boolean update(Claim claim) {
        boolean saved = kept(jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ?, corrects = ?, ext_ref = ?, tags = ? WHERE sheet_id = ? AND id = ?"
                + " AND status = 'DRAFT'",
                claim.amount(), Date.valueOf(claim.date()), claim.note(), claim.corrects(), claim.ref(), claim.tags(), claim.sheetId(), claim.id()) == 1, claim.sheetId(), claim.id());
        if (saved) recordTags(claim.sheetId(), claim.tags());
        return saved;
    }

    /** Keeps each of the tags (comma separated, null for none) among those ever used on the sheet. */
    private void recordTags(String sheetId, String tags) {
        if (tags == null) return;
        for (String tag : tags.split(",")) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag_name) KEY (sheet_id, tag_name) VALUES (?, ?)", sheetId, tag);
        }
    }

    /** Every tag ever used on the sheet, sorted. */
    public List<String> tags(String sheetId) {
        return jdbc.queryForList("SELECT tag_name FROM sheet_tag WHERE sheet_id = ? ORDER BY tag_name", String.class, sheetId);
    }

    /**
     * Writes the claim's status log line for the status it is in now: who made the change, the sheet's
     * today, and the claim's due as computed at this moment (null for n/a).
     */
    public void log(Claim claim, String by) {
        BigDecimal due = due(claim);
        jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, logged_by, log_date, due) VALUES (?, ?, ?, ?, ?, ?)",
                claim.sheetId(), claim.id(), claim.status().name(), by, Date.valueOf(today(claim.sheetId())), due);
    }

    /** The sheet's today on which the claim was last settled, as its status log records it; null when never. */
    public LocalDate settledOn(String sheetId, long claimId) {
        List<Date> dates = jdbc.queryForList("SELECT log_date FROM claim_log WHERE sheet_id = ? AND claim_id = ?"
                + " AND status = 'SETTLED' ORDER BY id DESC", Date.class, sheetId, claimId);
        return dates.isEmpty() ? null : dates.get(0).toLocalDate();
    }

    /** The sheet's today on which the claim last moved to the status, as its status log records it; null when never. */
    public LocalDate loggedOn(String sheetId, long claimId, ClaimStatus status) {
        List<Date> dates = jdbc.queryForList("SELECT log_date FROM claim_log WHERE sheet_id = ? AND claim_id = ?"
                + " AND status = ? ORDER BY id DESC", Date.class, sheetId, claimId, status.name());
        return dates.isEmpty() ? null : dates.get(0).toLocalDate();
    }

    /** The claim's status log lines, oldest first: {@code <STATUS> by <user> on <date> due=<due>}. */
    public List<String> logOf(String sheetId, long claimId) {
        return jdbc.query("SELECT status, logged_by, log_date, due FROM claim_log WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                (rs, n) -> logLine(rs), sheetId, claimId);
    }

    /** Every claim's status log lines on the sheet, by claim id, oldest first. */
    public java.util.Map<Long, List<String>> logsOf(String sheetId) {
        java.util.Map<Long, List<String>> logs = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, status, logged_by, log_date, due FROM claim_log WHERE sheet_id = ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> logs
                        .computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>()).add(logLine(rs)),
                sheetId);
        return logs;
    }

    /**
     * Each logged claim's status at the end of the day, as its status log records it (the last line
     * dated on or before it), by claim id; null for a claim whose log begins after the day (added later).
     * Claims with no log lines (stored before the log began) are absent.
     */
    public java.util.Map<Long, ClaimStatus> statusesAsOf(String sheetId, LocalDate end) {
        java.util.Map<Long, ClaimStatus> statuses = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, status, log_date FROM claim_log WHERE sheet_id = ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    long id = rs.getLong("claim_id");
                    boolean inTime = !rs.getDate("log_date").toLocalDate().isAfter(end);
                    if (inTime) statuses.put(id, ClaimStatus.valueOf(rs.getString("status")));
                    else statuses.putIfAbsent(id, null);
                }, sheetId);
        return statuses;
    }

    private static String logLine(java.sql.ResultSet rs) throws java.sql.SQLException {
        BigDecimal due = rs.getBigDecimal("due");
        return rs.getString("status") + " by " + rs.getString("logged_by") + " on "
                + rs.getDate("log_date").toLocalDate() + " due=" + (due == null ? "n/a" : due.setScale(2).toPlainString());
    }

    /** Moves the claim to its status, only if it is still in the status it was read with. */
    public boolean updateStatus(Claim claim, ClaimStatus from) {
        return kept(jdbc.update(
                "UPDATE claim SET status = ?, claim_number = ?, settled_due = ?,"
                        + " settle_batch = CASE WHEN CAST(? AS VARCHAR(20)) IN ('DRAFT', 'OPEN', 'REVIEW') THEN NULL ELSE settle_batch END"
                        + " WHERE sheet_id = ? AND id = ? AND status = ?",
                claim.status().name(), claim.number(), claim.settledDue(), claim.status().name(), claim.sheetId(), claim.id(), from.name()) == 1, claim.sheetId(), claim.id());
    }

    /**
     * The due on the claim at the rate, in force on the claim's date, of its person's grade in force on that date (the rate whose
     * from-date is the latest on or before it; no from-date is the beginning of time; none after that rate's to-date): the amount
     * times the rate divided by 100, rounded to whole cents as {@link #rounding} says (the rate figure, with no floor: {@link #due}
     * applies the floor, before the late charge); null when no rate applies.
     */
    public BigDecimal currentDue(Claim claim) {
        List<String> grades = jdbc.queryForList("SELECT g.grade FROM person_grade g WHERE g.sheet_id = ? AND g.person_id = ?"
                + " AND (g.from_date IS NULL OR g.from_date <= ?)"
                + " ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY", String.class,
                claim.sheetId(), claim.personId(), Date.valueOf(claim.date()));
        if (grades.isEmpty() || grades.get(0) == null) return null;
        // A forward-only rate saved after the claim was added does not apply to it.
        return net.officefloor.hq.app.rate.RateRepository.inForce(jdbc, claim.sheetId(), grades.get(0), claim.date(),
                addedSeqOf(claim.sheetId(), claim.id()))
                .map(pct -> claim.amount().multiply(pct).movePointLeft(2).setScale(2, rounding(claim)))
                // The floor is applied in due(), before the late charge.
                .orElse(null);
    }

    /**
     * When the claim was added, as a value of the sequence rates are saved by (a forward-only rate saved
     * after it does not apply to the claim); null when the claim is not stored yet (every rate applies).
     */
    public Long addedSeqOf(String sheetId, long claimId) {
        List<Long> found = jdbc.query("SELECT added_seq FROM claim WHERE sheet_id = ? AND id = ?",
                (rs, n) -> rs.getObject(1) == null ? null : rs.getLong(1), sheetId, claimId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** When each claim on the sheet was added (see {@link #addedSeqOf}), by claim id. */
    public java.util.Map<Long, Long> addedSeqsOf(String sheetId) {
        java.util.Map<Long, Long> seqs = new java.util.HashMap<>();
        jdbc.query("SELECT id, added_seq FROM claim WHERE sheet_id = ?",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> seqs.put(rs.getLong(1),
                        rs.getObject(2) == null ? null : rs.getLong(2)), sheetId);
        return seqs;
    }

    /** Whether the person has a settled claim with that number on the sheet. */
    public boolean settledNumberOfPerson(String sheetId, long personId, String number) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND claim_number = ? AND status = 'SETTLED'", Integer.class, sheetId, personId, number);
        return n != null && n > 0;
    }

    /**
     * What remains of the person's settled claim of that number to be corrected: its amount less the
     * amounts of the corrections made against it, leaving out VOID and DELETED ones and the excluded claim.
     */
    public BigDecimal correctableRemainder(String sheetId, long personId, String number, Long excludedId) {
        BigDecimal target = jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND claim_number = ? AND status = 'SETTLED'", BigDecimal.class, sheetId, personId, number);
        BigDecimal corrected = jdbc.queryForObject("SELECT COALESCE(SUM(-amount), 0) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND corrects = ? AND amount < 0 AND status NOT IN ('VOID', 'DELETED') AND id <> ?", BigDecimal.class,
                sheetId, personId, number, excludedId == null ? -1L : excludedId);
        return target.subtract(corrected);
    }

    /**
     * Re-dates the claim to its date and number, only while it is still in the status, on the date and
     * with the number it was read with: whether it was re-dated.
     */
    public boolean redate(Claim claim, Claim was) {
        return kept(jdbc.update("UPDATE claim SET claim_date = ?, claim_number = ? WHERE sheet_id = ? AND id = ?"
                + " AND status = ? AND claim_date = ? AND claim_number IS NOT DISTINCT FROM ?",
                Date.valueOf(claim.date()), claim.number(), claim.sheetId(), claim.id(), was.status().name(),
                Date.valueOf(was.date()), was.number()) == 1, claim.sheetId(), claim.id());
    }

    /** Whether per-period numbering is on: the period-numbering-from setting is a date on or before the sheet's today. */
    public boolean periodNumberingOn(String sheetId) {
        String from = settingValue(sheetId, "period-numbering-from");
        return from != null && !from.isEmpty() && !today(sheetId).isBefore(LocalDate.parse(from));
    }

    public void updateNumber(Claim claim) {
        jdbc.update("UPDATE claim SET claim_number = ?, opened_by = ? WHERE sheet_id = ? AND id = ?",
                claim.number(), claim.openedBy(), claim.sheetId(), claim.id());
        snapshot(claim.sheetId(), claim.id());
    }

    /**
     * Takes the next number for a claim whose due-by is the date. While the sheet's period-numbering-from
     * setting is a date on or before the sheet's today, the number is within the claim's period
     * (<period name>-<n>), or X-<n> for a claim in no period; otherwise it is the next sheet-wide
     * number shared by every sheet of the sheet's tree (its topmost ancestor and every sheet below it):
     * one more than the last number given on any of them. The update locks the sheet rows until the
     * transaction ends, so concurrent
     * openings are numbered one after the other, and a rolled-back opening gives its number back.
     */
    public String nextNumber(String sheetId, LocalDate dueBy) {
        LocalDate date = dueBy;
        jdbc.update("UPDATE sheet SET last_claim_number = last_claim_number WHERE id = ?", sheetId);
        String from = settingValue(sheetId, "period-numbering-from");
        if (from == null || from.isEmpty() || today(sheetId).isBefore(LocalDate.parse(from))) {
            List<String> tree = treeOf(sheetId);
            // Lock every sheet of the tree, in id order, so openings across the tree are numbered in turn.
            // Numbered within the fiscal year (by the sheet's fiscal start month) of the date that places
            // the claim in a period: FY<yyyy>-<n>, from 1 in each fiscal year, the sequence shared across the tree.
            String fy = "FY" + fiscalYearOf(sheetId, date);
            String key = "fy" + fy.substring(2);
            int last = 0;
            for (String id : tree) {
                jdbc.update("UPDATE sheet SET last_claim_number = last_claim_number WHERE id = ?", id);
                List<Integer> found = jdbc.queryForList("SELECT last_number FROM claim_number_seq"
                        + " WHERE sheet_id = ? AND seq_key = ?", Integer.class, id, key);
                if (!found.isEmpty() && found.get(0) != null) last = Math.max(last, found.get(0));
            }
            int next = last + 1;
            if (jdbc.update("UPDATE claim_number_seq SET last_number = ? WHERE sheet_id = ? AND seq_key = ?",
                    next, sheetId, key) == 0) {
                jdbc.update("INSERT INTO claim_number_seq (sheet_id, seq_key, last_number) VALUES (?, ?, ?)",
                        sheetId, key, next);
            }
            return fy + "-" + next;
        }
        List<Object[]> period = jdbc.query("SELECT id, name FROM period WHERE sheet_id = ? AND from_date <= ?"
                + " AND to_date >= ? ORDER BY from_date FETCH FIRST 1 ROW ONLY",
                (rs, n) -> new Object[] { rs.getLong("id"), rs.getString("name") }, sheetId, date, date);
        String key = period.isEmpty() ? "x" : "p" + period.get(0)[0];
        String prefix = period.isEmpty() ? "X" : (String) period.get(0)[1];
        int n = jdbc.update("UPDATE claim_number_seq SET last_number = last_number + 1 WHERE sheet_id = ? AND seq_key = ?",
                sheetId, key);
        if (n == 0) {
            jdbc.update("INSERT INTO claim_number_seq (sheet_id, seq_key, last_number) VALUES (?, ?, 1)", sheetId, key);
        }
        Integer last = jdbc.queryForObject("SELECT last_number FROM claim_number_seq WHERE sheet_id = ? AND seq_key = ?",
                Integer.class, sheetId, key);
        return prefix + "-" + last;
    }

    /** The fiscal year (the calendar year it starts in) of the date, by the sheet's fiscal start month. */
    private int fiscalYearOf(String sheetId, LocalDate date) {
        int start = net.officefloor.hq.app.setting.SettingRepository.DEFAULT_FISCAL_START_MONTH;
        String v = settingValue(sheetId, net.officefloor.hq.app.setting.SettingRepository.FISCAL_START_MONTH);
        if (v != null && !v.isBlank()) {
            try {
                int m = Integer.parseInt(v.trim());
                if (m >= 1 && m <= 12) start = m;
            } catch (NumberFormatException e) {
                // keep the default
            }
        }
        return date.getMonthValue() >= start ? date.getYear() : date.getYear() - 1;
    }

    /**
     * The sheets of the sheet's tree, sorted by id: its topmost ancestor and every sheet below it
     * through the parent setting.
     */
    private List<String> treeOf(String sheetId) {
        List<String> ancestors = net.officefloor.hq.app.setting.SettingRepository.ancestorsOf(jdbc, sheetId,
                Integer.MAX_VALUE);
        String root = ancestors.isEmpty() ? sheetId : ancestors.get(ancestors.size() - 1);
        java.util.Set<String> seen = new java.util.TreeSet<>();
        seen.add(root);
        java.util.Deque<String> todo = new java.util.ArrayDeque<>();
        todo.add(root);
        while (!todo.isEmpty()) {
            String at = todo.poll();
            for (String child : jdbc.queryForList("SELECT sheet_id FROM sheet_setting WHERE setting_key = 'parent'"
                    + " AND setting_value = ?", String.class, at)) {
                if (seen.add(child)) todo.add(child);
            }
        }
        seen.add(sheetId);
        return new java.util.ArrayList<>(seen);
    }

    /** Adds a comment to the claim, written by the user on the sheet's today. */
    public void addComment(Claim claim, String user, String text) {
        jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, written_by, written_on, body) VALUES (?, ?, ?, ?, ?)",
                claim.sheetId(), claim.id(), user, Date.valueOf(today(claim.sheetId())), text);
    }

    /** The claim's comments, oldest first: <user> on <date>: <text>. */
    public List<String> commentsOf(String sheetId, long claimId) {
        return jdbc.query("SELECT written_by, written_on, body FROM claim_comment WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                (rs, n) -> commentLine(rs), sheetId, claimId);
    }

    /** Every claim's comments on the sheet, by claim id, oldest first. */
    public java.util.Map<Long, List<String>> commentsOf(String sheetId) {
        java.util.Map<Long, List<String>> out = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, written_by, written_on, body FROM claim_comment WHERE sheet_id = ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out
                        .computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>()).add(commentLine(rs)),
                sheetId);
        return out;
    }

    /** Every claim's comments written while the sheet's today was on or before the date, by claim id, oldest first. */
    public java.util.Map<Long, List<String>> commentsAsOf(String sheetId, LocalDate date) {
        java.util.Map<Long, List<String>> out = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, written_by, written_on, body FROM claim_comment WHERE sheet_id = ? AND written_on <= ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out
                        .computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>()).add(commentLine(rs)),
                sheetId, Date.valueOf(date));
        return out;
    }

    /**
     * Adds the line to the draft claim and gives the claim the amount of its lines (quantities times unit
     * amounts added up): false, writing nothing, when the claim is no longer a draft.
     */
    public boolean addLine(Claim claim, String label, int qty, BigDecimal unit) {
        Integer drafts = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND id = ? AND status = 'DRAFT'",
                Integer.class, claim.sheetId(), claim.id());
        if (drafts == null || drafts == 0) return false;
        jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit) VALUES (?, ?, ?, ?, ?)",
                claim.sheetId(), claim.id(), label, qty, unit);
        BigDecimal total = jdbc.queryForObject("SELECT COALESCE(SUM(qty * unit), 0) FROM claim_line WHERE sheet_id = ? AND claim_id = ?",
                BigDecimal.class, claim.sheetId(), claim.id());
        return kept(jdbc.update("UPDATE claim SET amount = ? WHERE sheet_id = ? AND id = ? AND status = 'DRAFT'",
                total.setScale(2), claim.sheetId(), claim.id()) == 1, claim.sheetId(), claim.id());
    }

    /** Whether the claim has lines. */
    public boolean hasLines(String sheetId, long claimId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim_line WHERE sheet_id = ? AND claim_id = ?",
                Integer.class, sheetId, claimId);
        return n != null && n > 0;
    }

    /** The claim's lines, in the order added: <label> <qty> x <unit>. */
    public List<String> linesOf(String sheetId, long claimId) {
        return jdbc.query("SELECT label, qty, unit FROM claim_line WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                (rs, n) -> lineOf(rs), sheetId, claimId);
    }

    /** Every claim's lines on the sheet, by claim id, in the order added. */
    public java.util.Map<Long, List<String>> linesOf(String sheetId) {
        java.util.Map<Long, List<String>> out = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, label, qty, unit FROM claim_line WHERE sheet_id = ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out
                        .computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>()).add(lineOf(rs)),
                sheetId);
        return out;
    }

    private static String lineOf(java.sql.ResultSet rs) throws java.sql.SQLException {
        return rs.getString("label") + " " + rs.getInt("qty") + " x " + rs.getBigDecimal("unit").setScale(2).toPlainString();
    }

    private static String commentLine(java.sql.ResultSet rs) throws java.sql.SQLException {
        return rs.getString("written_by") + " on " + rs.getDate("written_on").toLocalDate() + ": " + rs.getString("body");
    }

    /**
     * Moves every claim of one person to another, keeping their numbers, dates and any figure a
     * statement bound them to, and they are listed after the other's claims (as their newest), in the order
     * they were added.
     */
    public void moveAll(String sheetId, long fromPersonId, long toPersonId) {
        for (Long id : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                Long.class, sheetId, fromPersonId)) {
            jdbc.update("UPDATE claim SET person_id = ?, listed = NEXT VALUE FOR claim_listed_seq"
                    + " WHERE sheet_id = ? AND id = ?", toPersonId, sheetId, id);
            snapshot(sheetId, id);
        }
    }

    /** Moves the claims (in the order given) to the person, each listed as their newest in turn. */
    public void moveTo(String sheetId, List<Long> claimIds, long toPersonId) {
        for (Long id : claimIds) {
            jdbc.update("UPDATE claim SET person_id = ?, listed = NEXT VALUE FOR claim_listed_seq"
                    + " WHERE sheet_id = ? AND id = ?", toPersonId, sheetId, id);
            snapshot(sheetId, id);
        }
    }

    /**
     * Moves every claim of the person to the other sheet, with its status, dates, notes, tags, frozen
     * figures, logs and comments and any figure a statement bound it to: each loses its reference and its
     * settle batch, and each claim that had a number is given the next number of the other sheet, in the
     * order the claims were opened (by the sheet's today when each was opened, then by the order they
     * were added). Their history begins anew on the other sheet.
     */
    public void transferAll(String fromSheetId, long personId, String toSheetId) {
        // shares stay on the sheet they were made on: those of the person's claims, and those the person holds, end
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND (person_id = ?"
                + " OR claim_id IN (SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?))", fromSheetId, personId,
                fromSheetId, personId);
        List<Long> ids = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                Long.class, fromSheetId, personId);
        if (ids.isEmpty()) return;
        List<Object[]> numbered = jdbc.query("SELECT c.id, c.due_by, (SELECT MIN(l.log_date) FROM claim_log l"
                + " WHERE l.sheet_id = c.sheet_id AND l.claim_id = c.id AND l.status = 'OPEN') AS opened_on"
                + " FROM claim c WHERE c.sheet_id = ? AND c.person_id = ? AND c.claim_number IS NOT NULL"
                + " ORDER BY opened_on NULLS FIRST, c.id",
                (rs, n) -> new Object[] { rs.getLong(1), rs.getDate(2).toLocalDate() }, fromSheetId, personId);
        for (Long id : ids) {
            jdbc.update("DELETE FROM claim_history WHERE sheet_id = ? AND claim_id = ?", fromSheetId, id);
            for (String table : List.of("claim_log", "claim_comment", "claim_void", "claim_line")) {
                jdbc.update("UPDATE " + table + " SET sheet_id = ? WHERE sheet_id = ? AND claim_id = ?", toSheetId, fromSheetId, id);
            }
        }
        jdbc.update("UPDATE claim SET sheet_id = ?, ext_ref = NULL, settle_batch = NULL,"
                + " locked_by = NULL WHERE sheet_id = ? AND person_id = ?", toSheetId, fromSheetId, personId);
        for (Object[] claim : numbered) {
            String number = nextNumber(toSheetId, (LocalDate) claim[1]);
            jdbc.update("UPDATE claim SET claim_number = ? WHERE sheet_id = ? AND id = ?", number, toSheetId, claim[0]);
        }
        for (Long id : ids) {
            snapshot(toSheetId, id);
            recordTags(toSheetId, jdbc.queryForObject("SELECT tags FROM claim WHERE id = ?", String.class, id));
        }
    }

    /** The people holding a share of the claim, in the order shared. */
    public List<ClaimShare> sharesOf(String sheetId, long claimId) {
        return jdbc.query("SELECT person_id, share FROM claim_share WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                (rs, n) -> new ClaimShare(rs.getLong(1), rs.getBigDecimal(2).setScale(2).toPlainString()), sheetId, claimId);
    }

    /** Every claim's shares on the sheet, by claim id, in the order shared (those shared by the date, when given). */
    public java.util.Map<Long, List<ClaimShare>> sharesOf(String sheetId, LocalDate by) {
        java.util.Map<Long, List<ClaimShare>> out = new java.util.HashMap<>();
        org.springframework.jdbc.core.RowCallbackHandler row = rs -> out
                .computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                .add(new ClaimShare(rs.getLong(2), rs.getBigDecimal(3).setScale(2).toPlainString()));
        if (by == null) {
            jdbc.query("SELECT claim_id, person_id, share FROM claim_share WHERE sheet_id = ? ORDER BY id", row, sheetId);
        } else {
            jdbc.query("SELECT claim_id, person_id, share FROM claim_share WHERE sheet_id = ? AND shared_on <= ? ORDER BY id",
                    row, sheetId, Date.valueOf(by));
        }
        return out;
    }

    /** Shares the claim with the person, for the share percent, on the sheet's today. */
    public void share(Claim claim, long personId, BigDecimal share) {
        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share, shared_on) VALUES (?, ?, ?, ?, ?)",
                claim.sheetId(), claim.id(), personId, share, Date.valueOf(today(claim.sheetId())));
    }

    /**
     * A holder's part of a claim's due: the due times their share divided by 100, rounded half to even to
     * two decimals.
     */
    public static BigDecimal part(BigDecimal due, BigDecimal share) {
        return due.multiply(share).divide(BigDecimal.valueOf(100)).setScale(2, java.math.RoundingMode.HALF_EVEN);
    }

    /**
     * A holder's part of a shared claim: a settled claim keeps its parts as frozen (its settled due times
     * the share divided by 100, see {@link #part}); otherwise the claim's amount times the share divided by
     * 100, times the rate, in force on the claim's date, of the holder's own grade in force on that date,
     * divided by 100, rounded like the claim. Null when the holder's grade has no rate then (a part of 0.00).
     */
    public BigDecimal holderPart(Claim claim, ClaimShare share) {
        BigDecimal pct = new BigDecimal(share.share());
        if (claim.settledDue() != null) return part(claim.settledDue(), pct);
        List<String> grades = jdbc.queryForList("SELECT g.grade FROM person_grade g WHERE g.sheet_id = ? AND g.person_id = ?"
                + " AND (g.from_date IS NULL OR g.from_date <= ?)"
                + " ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY", String.class,
                claim.sheetId(), share.personId(), Date.valueOf(claim.date()));
        if (grades.isEmpty() || grades.get(0) == null) return null;
        return net.officefloor.hq.app.rate.RateRepository.inForce(jdbc, claim.sheetId(), grades.get(0), claim.date(),
                addedSeqOf(claim.sheetId(), claim.id()))
                .map(rate -> claim.amount().multiply(pct).multiply(rate).movePointLeft(4).setScale(2, rounding(claim)))
                .orElse(null);
    }

    /** The parts of the claim held by those it is shared with (see {@link #holderPart}), added up. */
    public BigDecimal heldParts(Claim claim, List<ClaimShare> shares) {
        BigDecimal sum = BigDecimal.ZERO;
        if (shares != null) for (ClaimShare share : shares) {
            BigDecimal part = holderPart(claim, share);
            if (part != null) sum = sum.add(part);
        }
        return sum;
    }
}
