package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import net.officefloor.hq.app.statement.Dues;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Stores the claims of the people on each sheet. */
@Repository
public class ClaimRepository {

    private static final RowMapper<ClaimResponse> ROW = (rs, n) -> new ClaimResponse(rs.getLong("id"),
            rs.getLong("person_id"), rs.getBigDecimal("amount").setScale(2).toPlainString(),
            rs.getDate("claim_date").toLocalDate().toString(), rs.getString("note"), rs.getString("status"),
            rs.getString("claim_number"),
            rs.getBigDecimal("settled_due") == null ? null : rs.getBigDecimal("settled_due").setScale(2).toPlainString(),
            rs.getString("opened_by"), rs.getBoolean("stated"),
            rs.getBigDecimal("stated_due") == null ? null : rs.getBigDecimal("stated_due").setScale(2).toPlainString(),
            rs.getString("corrects"), rs.getLong("listed"), rs.getDate("due_by").toLocalDate().toString(), List.of(),
            rs.getDate("defer_until") == null ? null : rs.getDate("defer_until").toLocalDate().toString(),
            rs.getBoolean("deferred"), rs.getInt("proofs"), rs.getString("split_from"), rs.getString("locked_by"),
            rs.getBoolean("late_entry"),
            rs.getDate("reminded") == null ? null : rs.getDate("reminded").toLocalDate().toString(),
            rs.getString("ref"), rs.getString("tags"), rs.getString("void_reason"), List.of(),
            (Integer) rs.getObject("settle_batch", Integer.class), List.of(), rs.getLong("added"), rs.getBoolean("waived"), rs.getInt("photo_proofs"), rs.getBoolean("held"), List.of(), rs.getString("review_assigned"));

    /**
     * Whether a claim is deferred now: OPEN (or voided, or settled while bound, which keep its deferral), with a
     * deferred-until date after its sheet's today, and not bound by a statement (a bound claim's deferral takes
     * effect only once the binding ends). Worked in
     * the query so every figure taken in the same transaction sees the sheet's today as it now stands.
     */
    private static final String DEFERRED = "(status IN ('OPEN', 'VOID', 'SETTLED') AND NOT stated AND defer_until IS NOT NULL AND defer_until > "
            + "(SELECT s.today FROM sheet s WHERE s.id = claim.sheet_id)) AS deferred";

    private final JdbcTemplate jdbc;

    private final net.officefloor.hq.app.settings.SettingsRepository settings;

    private final net.officefloor.hq.app.rate.RateRepository rates;

    public ClaimRepository(JdbcTemplate jdbc, net.officefloor.hq.app.settings.SettingsRepository settings,
            net.officefloor.hq.app.rate.RateRepository rates) {
        this.jdbc = jdbc;
        this.settings = settings;
        this.rates = rates;
    }

    /** Every claim on the sheet, newest first. */
    public List<ClaimResponse> list(String sheetId) {
        return withLogs(sheetId, jdbc.query("SELECT id, person_id, amount, claim_date, note, status, claim_number, settled_due, opened_by, stated, stated_due, corrects, listed, due_by, defer_until, proofs, split_from, locked_by, late_entry, reminded, ref, tags, void_reason, settle_batch, added, waived, photo_proofs, held, review_assigned, " + DEFERRED + " FROM claim WHERE sheet_id = ? "
                + "ORDER BY listed DESC", ROW, sheetId));
    }

    /** Give a claim tags (stored form "a,b"; null for none), and note them as used on the sheet. */
    public void setTags(String sheetId, long id, String tags) {
        jdbc.update("UPDATE claim SET tags = ? WHERE sheet_id = ? AND id = ?", tags, sheetId, id);
        useTags(sheetId, tags);
    }

    /** Note each of the tags (stored form "a,b"; null for none) as used on the sheet. */
    private void useTags(String sheetId, String tags) {
        for (String tag : ClaimTags.split(tags)) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, tag);
        }
    }

    /** Every tag ever used on the sheet, sorted. */
    public List<String> usedTags(String sheetId) {
        return jdbc.queryForList("SELECT tag FROM sheet_tag WHERE sheet_id = ? ORDER BY tag", String.class, sheetId);
    }

    /** Mark a claim a late entry (added while its period was soft-closed). */
    public void markLate(String sheetId, long id) {
        jdbc.update("UPDATE claim SET late_entry = TRUE WHERE sheet_id = ? AND id = ?", sheetId, id);
    }

    public ClaimResponse add(String sheetId, long personId, BigDecimal amount, LocalDate date, String note) {
        return add(sheetId, personId, amount, date, note, null, null);
    }

    public ClaimResponse add(String sheetId, long personId, BigDecimal amount, LocalDate date, String note,
            String corrects) {
        return add(sheetId, personId, amount, date, note, corrects, null);
    }

    public ClaimResponse add(String sheetId, long personId, BigDecimal amount, LocalDate date, String note,
            String corrects, String ref) {
        return add(sheetId, personId, amount, date, note, corrects, ref, null);
    }

    /**
     * Add a claim; corrects is the number of the claim a correction corrects, null for any other claim; ref its
     * external reference (null for none).
     */
    public ClaimResponse add(String sheetId, long personId, BigDecimal amount, LocalDate date, String note,
            String corrects, String ref, String tags) {
        int terms = termsOn(sheetId, personId, createdOn(sheetId, date));
        LocalDate dueBy = settings.businessDaysAfter(sheetId, date, terms);
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, corrects, due_by, ref, tags, due_terms) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setDate(4, Date.valueOf(date));
            ps.setString(5, note);
            ps.setString(6, corrects);
            ps.setDate(7, Date.valueOf(dueBy));
            ps.setString(8, ref);
            ps.setString(9, tags);
            ps.setInt(10, terms);
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        useTags(sheetId, tags);
        return find(sheetId, id).orElseThrow();
    }

    /** The due-by a claim of the person dated the date would be fixed with were it added now: the terms-th business day
     *  after its date (the terms in force on the sheet's today), skipping weekends and the holidays on the sheet now. */
    public LocalDate dueByFor(String sheetId, long personId, LocalDate date) {
        return settings.businessDaysAfter(sheetId, date, termsOn(sheetId, personId, createdOn(sheetId, date)));
    }

    /**
     * The day the terms that fix a new claim's due-by are looked up on: the day it is created, the sheet's today
     * (its own date when the sheet has no today).
     */
    private LocalDate createdOn(String sheetId, LocalDate date) {
        List<Date> today = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        return today.isEmpty() || today.get(0) == null ? date : today.get(0).toLocalDate();
    }

    /**
     * A holiday was added to the sheet: every claim not SETTLED or VOID whose due-by is on or after it has its due-by
     * worked out again from its date, with the terms it was fixed with (the business days from its date to its
     * due-by over the holidays before, or as recorded when it was created — its date may since have been edited),
     * over the holidays on the sheet now.
     */
    public void refixDueBy(String sheetId, LocalDate holiday) {
        java.util.Set<String> now = new java.util.HashSet<>(settings.holidays(sheetId));
        java.util.Set<String> before = new java.util.HashSet<>(now);
        before.remove(holiday.toString());
        record Due(long id, LocalDate date, LocalDate dueBy, Integer terms) {
        }
        List<Due> dues = jdbc.query("SELECT id, claim_date, due_by, due_terms FROM claim WHERE sheet_id = ? "
                + "AND status NOT IN ('SETTLED', 'VOID') AND due_by_set = FALSE AND due_by >= ?",
                (rs, n) -> new Due(rs.getLong("id"), rs.getDate("claim_date").toLocalDate(),
                        rs.getDate("due_by").toLocalDate(), (Integer) rs.getObject("due_terms")),
                sheetId, Date.valueOf(holiday));
        for (Due d : dues) {
            int terms = 0;
            if (d.terms() != null) {
                terms = d.terms();
            } else for (LocalDate x = d.date().plusDays(1); !x.isAfter(d.dueBy()); x = x.plusDays(1)) {
                java.time.DayOfWeek w = x.getDayOfWeek();
                if (w != java.time.DayOfWeek.SATURDAY && w != java.time.DayOfWeek.SUNDAY
                        && !before.contains(x.toString())) {
                    terms++;
                }
            }
            LocalDate fixed = net.officefloor.hq.app.settings.SettingsRepository.businessDaysAfter(now, d.date(), terms);
            if (!fixed.equals(d.dueBy())) {
                jdbc.update("UPDATE claim SET due_by = ? WHERE sheet_id = ? AND id = ?", Date.valueOf(fixed), sheetId,
                        d.id());
            }
        }
    }

    /** The due-by a claim dated the date would be fixed with for a person not yet on the sheet, of the grade. */
    public LocalDate dueByForNew(String sheetId, String grade, LocalDate date) {
        return settings.businessDaysAfter(sheetId, date,
                settings.termsOn(sheetId, grade, createdOn(sheetId, date).toString()));
    }

    /**
     * The terms (days) that fix a claim's due-by, looked up on the given day (the day the claim is created, the
     * sheet's today then): the person's own terms in force on that day, else those in force on it for the grade the
     * person held on that day (the grade's own terms, else the sheet's terms).
     */
    private int termsOn(String sheetId, long personId, LocalDate date) {
        // the person's own terms recorded from the latest from-date on or before the date (none: the grade's)
        List<java.util.Optional<Integer>> dated = jdbc.query("SELECT terms FROM person_terms WHERE sheet_id = ? AND person_id = ?"
                + " AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY",
                (rs, n) -> java.util.Optional.ofNullable((Integer) rs.getObject("terms")), sheetId, personId, Date.valueOf(date));
        if (!dated.isEmpty()) {
            if (dated.get(0).isPresent()) {
                return dated.get(0).get();
            }
        } else {
            List<Integer> own = jdbc.queryForList("SELECT terms FROM person WHERE sheet_id = ? AND id = ? AND terms IS NOT NULL",
                Integer.class, sheetId, personId);
            if (!own.isEmpty()) {
                return own.get(0);
            }
        }
        List<String> grades = jdbc.query("SELECT g.grade FROM person_grade g WHERE g.person_id = ? "
                + "AND (g.from_date IS NULL OR g.from_date <= ?) ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY",
                (rs, n) -> rs.getString("grade"), personId, Date.valueOf(date));
        return settings.termsOn(sheetId, grades.isEmpty() ? null : grades.get(0), date.toString());
    }

    /** The grade the person held on the date; null when none is recorded. */
    public String gradeOn(String sheetId, long personId, LocalDate date) {
        List<String> grades = jdbc.query("SELECT g.grade FROM person_grade g WHERE g.person_id = ? "
                + "AND (g.from_date IS NULL OR g.from_date <= ?) ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY",
                (rs, n) -> rs.getString("grade"), personId, Date.valueOf(date));
        return grades.isEmpty() ? null : grades.get(0);
    }

    /**
     * Whether another claim on the sheet (any but {@code except}; 0 for none) already carries the reference,
     * compared without regard to case.
     */
    public boolean refTaken(String sheetId, String ref, long except) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND ref_key = LOWER(?) AND id <> ?",
                Integer.class, sheetId, ref, except);
        return n != null && n > 0;
    }

    /**
     * Change a claim's amount, date, note, the number it corrects and its reference; empty when the sheet has no
     * such draft.
     */
    public Optional<ClaimResponse> update(String sheetId, long id, BigDecimal amount, LocalDate date, String note,
            String corrects, String ref, String tags) {
        int n = jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ?, corrects = ?, ref = ?, tags = ? WHERE sheet_id = ? AND id = ? AND status = 'DRAFT'",
                amount, Date.valueOf(date), note, corrects, ref, tags, sheetId, id);
        if (n == 0) {
            return Optional.empty();
        }
        useTags(sheetId, tags);
        return find(sheetId, id);
    }

    /**
     * Lock a draft for a user's editor: true when it is now held by that user (it was free, or theirs
     * already); false when another user holds it or it is no longer a draft.
     */
    public boolean lock(String sheetId, long id, String user) {
        return jdbc.update("UPDATE claim SET locked_by = ? WHERE sheet_id = ? AND id = ? AND status = 'DRAFT' "
                + "AND (locked_by IS NULL OR locked_by = ?)", user, sheetId, id, user) == 1;
    }

    /** Release the lock the user holds on a claim (nothing when another user, or no one, holds it). */
    public void unlock(String sheetId, long id, String user) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND id = ? AND locked_by = ?", sheetId, id,
                user);
    }

    /** Release every other lock the user holds on the sheet: one editor holds one claim. */
    public void unlockOthers(String sheetId, long keep, String user) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND id <> ? AND locked_by = ?", sheetId,
                keep, user);
    }

    /** Release every lock on the sheet (its today changed). */
    public void unlockAll(String sheetId) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND locked_by IS NOT NULL", sheetId);
    }

    /** Whether the person has a SETTLED claim of the given number on the sheet (one a correction may correct). */
    public boolean settledOf(String sheetId, long personId, String number) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? "
                + "AND claim_number = ? AND status = 'SETTLED'", Integer.class, sheetId, personId, number);
        return n != null && n > 0;
    }

    /**
     * What remains of the person's SETTLED claim of the given number: its amount less the amounts of the
     * corrections made against it (VOID or DELETED ones, and the claim {@code exclude}, left out).
     */
    public java.math.BigDecimal remainingOf(String sheetId, long personId, String number, long exclude) {
        java.math.BigDecimal target = jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM claim "
                + "WHERE sheet_id = ? AND person_id = ? AND claim_number = ? AND status = 'SETTLED'",
                java.math.BigDecimal.class, sheetId, personId, number);
        java.math.BigDecimal corrected = jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM claim "
                + "WHERE sheet_id = ? AND person_id = ? AND corrects = ? AND id <> ? "
                + "AND status NOT IN ('VOID', 'DELETED')", java.math.BigDecimal.class, sheetId, personId, number, exclude);
        return target.add(corrected);
    }

    /** A claim on the sheet; empty when there is none. */
    public Optional<ClaimResponse> find(String sheetId, long id) {
        return withLogs(sheetId, jdbc.query("SELECT id, person_id, amount, claim_date, note, status, claim_number, settled_due, opened_by, stated, stated_due, corrects, listed, due_by, defer_until, proofs, split_from, locked_by, late_entry, reminded, ref, tags, void_reason, settle_batch, added, waived, photo_proofs, held, review_assigned, " + DEFERRED + " FROM claim WHERE sheet_id = ? AND id = ?",
                ROW, sheetId, id)).stream().findFirst();
    }

    /**
     * Put a settled claim in a bulk settle batch: the one the key was given to on the sheet, else the sheet's next
     * batch. The sheet row is locked first, so batches are numbered one at a time. A null key leaves the claim in no
     * batch (settled one at a time). Answers the batch number, or null.
     */
    public Integer setBatch(String sheetId, long id, String key) {
        if (key == null) {
            jdbc.update("UPDATE claim SET settle_batch = NULL, batch_key = NULL WHERE sheet_id = ? AND id = ?", sheetId, id);
            return null;
        }
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, sheetId);
        List<Integer> same = jdbc.queryForList("SELECT settle_batch FROM claim WHERE sheet_id = ? AND batch_key = ? "
                + "AND settle_batch IS NOT NULL", Integer.class, sheetId, key);
        Integer batch = same.isEmpty()
                ? jdbc.queryForObject("SELECT GREATEST(COALESCE((SELECT MAX(settle_batch) FROM claim WHERE sheet_id = ?), 0),"
                        + " COALESCE((SELECT last_batch FROM sheet WHERE id = ?), 0)) + 1", Integer.class, sheetId, sheetId)
                : same.get(0);
        jdbc.update("UPDATE sheet SET last_batch = ? WHERE id = ? AND (last_batch IS NULL OR last_batch < ?)", batch, sheetId,
                batch);
        jdbc.update("UPDATE claim SET settle_batch = ?, batch_key = ? WHERE sheet_id = ? AND id = ?", batch, key,
                sheetId, id);
        return batch;
    }

    /** Keep the reason a claim was voided with (null: none given). */
    public void setVoidReason(String sheetId, long id, String reason) {
        jdbc.update("UPDATE claim SET void_reason = ? WHERE sheet_id = ? AND id = ?", reason, sheetId, id);
    }

    /** Move a claim to a status if it is now in one of the given statuses; false when it is not. */
    /** How many of the person's claims are OPEN or PENDING with a due-by from..to (inclusive). */
    public int openOrPendingBetween(String sheetId, long personId, LocalDate from, LocalDate to) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? "
                + "AND status IN ('OPEN', 'PENDING') AND due_by >= ? AND due_by <= ?", Integer.class, sheetId, personId,
                Date.valueOf(from), Date.valueOf(to));
        return n == null ? 0 : n;
    }

    /** How many OPEN or PENDING claims the person has. */
    public int openOrPending(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? "
                + "AND status IN ('OPEN', 'PENDING')", Integer.class, sheetId, personId);
        return n == null ? 0 : n;
    }

    public boolean changeStatus(String sheetId, long id, List<String> from, String to) {
        String in = String.join(", ", from.stream().map(f -> "?").toList());
        Object[] args = new Object[3 + from.size()];
        args[0] = to;
        args[1] = sheetId;
        args[2] = id;
        for (int i = 0; i < from.size(); i++) {
            args[3 + i] = from.get(i);
        }
        return jdbc.update("UPDATE claim SET status = ? WHERE sheet_id = ? AND id = ? AND status IN (" + in + ")",
                args) == 1;
    }

    /** Defer a claim until a date, only while it is still OPEN; false when it is not. */
    public boolean defer(String sheetId, long id, LocalDate until) {
        return jdbc.update("UPDATE claim SET defer_until = ? WHERE sheet_id = ? AND id = ? AND status = 'OPEN'",
                Date.valueOf(until), sheetId, id) == 1;
    }

    /** Lock a claim's row and read its reminded date; empty when it was never reminded (or is gone). */
    public java.util.Optional<LocalDate> lockReminded(String sheetId, long id) {
        List<Date> found = jdbc.query("SELECT reminded FROM claim WHERE sheet_id = ? AND id = ? FOR UPDATE",
                (rs, n) -> rs.getDate("reminded"), sheetId, id);
        return found.isEmpty() || found.get(0) == null ? java.util.Optional.empty()
                : java.util.Optional.of(found.get(0).toLocalDate());
    }

    /** Mark a claim escalated: true only the first time (a claim escalates once ever). */
    public boolean escalate(String sheetId, long id) {
        return jdbc.update("UPDATE claim SET escalated = TRUE WHERE sheet_id = ? AND id = ? AND escalated = FALSE",
                sheetId, id) == 1;
    }

    /**
     * Waive a claim's late charge: only while it is OPEN or PENDING and not already waived; false when refused.
     */
    public boolean waive(String sheetId, long id) {
        return jdbc.update("UPDATE claim SET waived = TRUE WHERE sheet_id = ? AND id = ? "
                + "AND status IN ('OPEN', 'PENDING') AND waived = FALSE", sheetId, id) == 1;
    }

    /** Assign a REVIEW claim to a user: only while it is in REVIEW; false when refused. */
    public boolean assignReview(String sheetId, long id, String user) {
        return jdbc.update("UPDATE claim SET review_assigned = ? WHERE sheet_id = ? AND id = ? AND status = 'REVIEW'",
                user, sheetId, id) == 1;
    }

    /** Hold or release a claim: only while it is OPEN or PENDING; false when refused. */
    public boolean setHeld(String sheetId, long id, boolean held) {
        return jdbc.update("UPDATE claim SET held = ? WHERE sheet_id = ? AND id = ? AND status IN ('OPEN', 'PENDING')",
                held, sheetId, id) == 1;
    }

    /**
     * Remind a claim on the day: only while it is OPEN or PENDING and not already reminded that day; false
     * when it is not.
     */
    public boolean remind(String sheetId, long id, LocalDate day) {
        return jdbc.update("UPDATE claim SET reminded = ? WHERE sheet_id = ? AND id = ? "
                + "AND status IN ('OPEN', 'PENDING') AND (reminded IS NULL OR reminded <> ?)",
                Date.valueOf(day), sheetId, id, Date.valueOf(day)) == 1;
    }

    /**
     * Raise a claim's proofs count by one (and its photo proofs count with it for a photo), only while it is not SETTLED or VOID; the new count, or -1 when
     * it is SETTLED or VOID (or gone).
     */
    public int addProof(String sheetId, long id, boolean photo) {
        if (jdbc.update("UPDATE claim SET proofs = proofs + 1, photo_proofs = photo_proofs + ? WHERE sheet_id = ? AND id = ? "
                + "AND status NOT IN ('SETTLED', 'VOID')", photo ? 1 : 0, sheetId, id) != 1) {
            return -1;
        }
        return jdbc.queryForObject("SELECT proofs FROM claim WHERE sheet_id = ? AND id = ?", Integer.class, sheetId, id);
    }

    /**
     * Give an OPEN or PENDING claim a new date; its due-by, number and any bound figure stay. False when it
     * is in no such status.
     */
    public boolean redate(String sheetId, long id, LocalDate date) {
        return jdbc.update("UPDATE claim SET claim_date = ? WHERE sheet_id = ? AND id = ? "
                + "AND status IN ('OPEN', 'PENDING')", Date.valueOf(date), sheetId, id) == 1;
    }

    /**
     * Set a DRAFT, OPEN or PENDING claim's due-by directly; it stays as set (a holiday added later does not move
     * it). False when it is in no such status.
     */
    public boolean setDueBy(String sheetId, long id, LocalDate dueBy) {
        return jdbc.update("UPDATE claim SET due_by = ?, due_by_set = TRUE WHERE sheet_id = ? AND id = ? "
                + "AND status IN ('DRAFT', 'OPEN', 'PENDING')", Date.valueOf(dueBy), sheetId, id) == 1;
    }

    /** Lock a claim's row for the rest of the transaction; false when the sheet has no such claim. */
    public boolean lock(String sheetId, long id) {
        return !jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND id = ? FOR UPDATE", Long.class,
                sheetId, id).isEmpty();
    }

    /** Leave a split claim with the rest of its amount, bound by no statement. */
    public void splitRest(String sheetId, long id, BigDecimal rest) {
        jdbc.update("UPDATE claim SET amount = ?, stated = FALSE, stated_due = NULL WHERE sheet_id = ? AND id = ?",
                rest, sheetId, id);
    }

    /** Record the number of the claim a claim was split from. */
    public void setSplitFrom(String sheetId, long id, String number) {
        jdbc.update("UPDATE claim SET split_from = ? WHERE sheet_id = ? AND id = ?", number, sheetId, id);
    }

    /** Record who opened a claim. */
    public void setEditedBy(String sheetId, long id, String user) {
        jdbc.update("UPDATE claim SET edited_by = ? WHERE sheet_id = ? AND id = ?", user, sheetId, id);
    }

    /** The user who last edited the claim, if any. */
    public java.util.Optional<String> editedBy(String sheetId, long id) {
        return jdbc.query("SELECT edited_by FROM claim WHERE sheet_id = ? AND id = ?",
                (rs, n) -> rs.getString("edited_by"), sheetId, id).stream()
                .filter(java.util.Objects::nonNull).findFirst();
    }

    public void setOpenedBy(String sheetId, long id, String user) {
        jdbc.update("UPDATE claim SET opened_by = ? WHERE sheet_id = ? AND id = ?", user, sheetId, id);
    }

    /**
     * Give a claim the next number of its tree's sheet-wide sequence: one after the last number given on any
     * sheet of the tree (the sheet's topmost ancestor and all that ancestor's descendants). The tree's sheet
     * rows are locked first, in id order, so two claims opened at the same moment anywhere in the tree get
     * different, consecutive numbers. Only the opening sheet's counter moves on, to the number given.
     */
    public String assignNumber(String sheetId, long id) {
        List<String> tree = tree(sheetId);
        int last = 0;
        for (String member : tree) {
            List<Integer> found = jdbc.queryForList("SELECT last_claim_number FROM sheet WHERE id = ? FOR UPDATE",
                    Integer.class, member);
            for (Integer n : found) {
                if (n != null && n > last) {
                    last = n;
                }
            }
        }
        int number = last + 1;
        jdbc.update("UPDATE sheet SET last_claim_number = ? WHERE id = ?", number, sheetId);
        String text = String.valueOf(number);
        jdbc.update("UPDATE claim SET claim_number = ? WHERE sheet_id = ? AND id = ?", text, sheetId, id);
        return text;
    }

    /**
     * Give a claim the next number of its tree's sequence for a fiscal year: "FY<yyyy>-<n>", counting from 1 within
     * that fiscal year, the counter shared by every sheet of the tree (each sheet keeps the last number it gave).
     */
    public String assignFiscalNumber(String sheetId, long id, int fiscalYear) {
        String key = "fy:" + fiscalYear;
        int last = 0;
        for (String member : tree(sheetId)) {
            jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, member);
            List<Integer> found = jdbc.queryForList(
                    "SELECT last_number FROM claim_sequence WHERE sheet_id = ? AND seq_key = ?", Integer.class, member, key);
            for (Integer n : found) {
                if (n != null && n > last) {
                    last = n;
                }
            }
        }
        int number = last + 1;
        int updated = jdbc.update("UPDATE claim_sequence SET last_number = ? WHERE sheet_id = ? AND seq_key = ?",
                number, sheetId, key);
        if (updated == 0) {
            jdbc.update("INSERT INTO claim_sequence (sheet_id, seq_key, last_number) VALUES (?, ?, ?)", sheetId, key,
                    number);
        }
        String text = "FY" + fiscalYear + "-" + number;
        jdbc.update("UPDATE claim SET claim_number = ? WHERE sheet_id = ? AND id = ?", text, sheetId, id);
        return text;
    }

    /** The ids of the sheets of the sheet's tree: its topmost ancestor and every descendant of it, sorted. */
    public List<String> tree(String sheetId) {
        java.util.Set<String> up = new java.util.HashSet<>();
        String root = sheetId;
        while (up.add(root)) {
            List<String> parent = jdbc.queryForList("SELECT parent_id FROM sheet_parent WHERE child_id = ?",
                    String.class, root);
            if (parent.isEmpty() || parent.get(0) == null) {
                break;
            }
            root = parent.get(0);
        }
        java.util.TreeSet<String> members = new java.util.TreeSet<>();
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();
        todo.add(root);
        while (!todo.isEmpty()) {
            String current = todo.poll();
            if (members.add(current)) {
                todo.addAll(jdbc.queryForList("SELECT child_id FROM sheet_parent WHERE parent_id = ?", String.class,
                        current));
            }
        }
        members.add(sheetId);
        return new java.util.ArrayList<>(members);
    }

    /**
     * Give a claim the next number of a period sequence: "<prefix>-<n>", n counting from 1 in the
     * sequence named by {@code key}. The sheet row is locked first, so numbers are given out one at a time.
     */
    public String assignPeriodNumber(String sheetId, long id, String key, String prefix) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, sheetId);
        int updated = jdbc.update("UPDATE claim_sequence SET last_number = last_number + 1 WHERE sheet_id = ? AND seq_key = ?",
                sheetId, key);
        if (updated == 0) {
            jdbc.update("INSERT INTO claim_sequence (sheet_id, seq_key, last_number) VALUES (?, ?, 1)", sheetId, key);
        }
        Integer number = jdbc.queryForObject("SELECT last_number FROM claim_sequence WHERE sheet_id = ? AND seq_key = ?",
                Integer.class, sheetId, key);
        String text = prefix + "-" + number;
        jdbc.update("UPDATE claim SET claim_number = ? WHERE sheet_id = ? AND id = ?", text, sheetId, id);
        return text;
    }

    /**
     * Fix a claim's due: its figure (the one its last statement bound it to, else its amount at the rate of the grade its person held on its date, in
     * force on its date, half to even, two decimals) with the late charge it has now added on top, raised last to the floor; left
     * empty when the figure is n/a. Called once the claim's row is locked by the settling transaction.
     */
    public void freezeDue(String sheetId, long id) {
        freezeDue(sheetId, id, false);
    }

    /**
     * Fix a claim's due as {@link #freezeDue(String, long)}, but when {@code live} (a re-settled claim,
     * bound by no statement) from its live figure, whatever its last statement bound it to.
     */
    public void freezeDue(String sheetId, long id, boolean live) {
        ClaimResponse c = find(sheetId, id).orElse(null);
        if (c == null) {
            return;
        }
        if (!live && Dues.bound(c)) {
            // a bound claim settles at the due its statement bound, late charge included
            jdbc.update("UPDATE claim SET settled_due = ? WHERE sheet_id = ? AND id = ?",
                    c.statedDue() == null ? null : new BigDecimal(c.statedDue()), sheetId, id);
            return;
        }
        BigDecimal figure = live ? liveFigure(sheetId, c) : figure(sheetId, c);
        // a correction carries no late charge
        BigDecimal base = figure == null || c.corrects() != null ? figure : Dues.floored(figure, floorOn(sheetId, c));
        BigDecimal due = figure == null || c.corrects() != null ? figure
                : base.add(c.waived() ? BigDecimal.ZERO : Dues.lateCharge(base, c.date(), graceDueBy(sheetId, c), late(sheetId)));
        jdbc.update("UPDATE claim SET settled_due = ? WHERE sheet_id = ? AND id = ?", due, sheetId, id);
    }

    /** Fix a SETTLED claim's due at the given figure (null: n/a). */
    public void setSettledDue(String sheetId, long id, BigDecimal due) {
        jdbc.update("UPDATE claim SET settled_due = ? WHERE sheet_id = ? AND id = ?", due, sheetId, id);
    }

    /** The figure under a claim's due: the one its last statement bound it to, else its live figure. */
    private BigDecimal figure(String sheetId, ClaimResponse c) {
        if (Dues.bound(c)) {
            return c.statedDue() == null ? null : new BigDecimal(c.statedDue());
        }
        return liveFigure(sheetId, c);
    }

    /** A claim's live figure: its amount at its rate (not floored: the floor is applied to the due, before the late charge); null when n/a. */
    private BigDecimal liveFigure(String sheetId, ClaimResponse c) {
        return rateDue(sheetId, c.id(), false, Dues.rounding(roundingDate(sheetId, c), late(sheetId)));
    }

    /** The date a claim rounds by: its own, or for a correction that of the claim it corrects. */
    private String roundingDate(String sheetId, ClaimResponse c) {
        if (c.corrects() != null) {
            String d = numberDates(sheetId).get(c.corrects());
            if (d != null) {
                return d;
            }
        }
        return c.date();
    }

    /** The date of each numbered (opened) claim on the sheet, by its number. */
    public java.util.Map<String, String> numberDates(String sheetId) {
        java.util.Map<String, String> out = new java.util.HashMap<>();
        jdbc.query("SELECT claim_number, claim_date FROM claim WHERE sheet_id = ? AND claim_number IS NOT NULL",
                rs -> {
                    out.put(rs.getString("claim_number"), rs.getDate("claim_date").toLocalDate().toString());
                }, sheetId);
        return out;
    }

    /** What the late charge is worked from on the sheet now. */
    private Dues.Late late(String sheetId) {
        List<Date> today = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        return today.isEmpty() ? null : settings.late(sheetId, today.get(0).toLocalDate());
    }

    /**
     * What is due on a claim as the screen shows it: the due fixed when it was settled, else the figure its person's last
     * statement bound it to, else its amount at the rate of the grade its person held on its date, in force on its date raised to the sheet's floor, with the
     * late charge of an open overdue claim on top; null when that is n/a.
     */
    public BigDecimal due(String sheetId, long id) {
        ClaimResponse c = find(sheetId, id).orElse(null);
        if (c == null) {
            return null;
        }
        if (("SETTLED".equals(c.status()) || "VOID".equals(c.status())) && c.settledDue() != null) {
            return new BigDecimal(c.settledDue());
        }
        if (Dues.bound(c)) {
            return c.statedDue() == null ? null : new BigDecimal(c.statedDue()); // bound as shown, late charge included
        }
        BigDecimal figure = figure(sheetId, c);
        if (figure == null || c.corrects() != null) {
            return figure; // a correction carries no floor and no late charge
        }
        // the floor is applied first, and the late charge is worked out on the floored figure
        BigDecimal base = Dues.floored(figure, floorOn(sheetId, c));
        return Dues.open(c) && !c.waived() ? base.add(Dues.lateCharge(base, c.date(), graceDueBy(sheetId, c), late(sheetId)))
                : base;
    }

    /** A claim's due-by plus the grace days in force on its date for the grade its person held on its date. */
    private String graceDueBy(String sheetId, ClaimResponse c) {
        List<String> grades = jdbc.query("SELECT g.grade FROM person_grade g WHERE g.person_id = ? "
                + "AND (g.from_date IS NULL OR g.from_date <= ?) ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY",
                (rs, n) -> rs.getString("grade"), c.personId(), Date.valueOf(LocalDate.parse(c.date())));
        return Dues.graceDueBy(c.dueBy(), grades.isEmpty() ? null : grades.get(0), c.date(), late(sheetId));
    }

    /** The floor in force on a claim's date. */
    private BigDecimal floorOn(String sheetId, ClaimResponse c) {
        return settings.floors(sheetId).apply(c.date());
    }

    /**
     * A claim's amount at the rate in force on its date of the grade its person held then (rounded by its date against the policy date, two decimals), raised to the sheet's
     * floor (unless {@code floored} is false: a correction has no floor); null when no rate applies.
     */
    private BigDecimal rateDue(String sheetId, long id, boolean floored, RoundingMode mode) {
        // the sheet's own rate in force on the claim's date; when it has none, its parent's, then the parent's parent,
        // up to three levels up, then the sheet it was cloned from and so on (as the screen's dues are worked)
        BigDecimal product = null;
        List<String> rateSheets = new java.util.ArrayList<>(List.of(sheetId));
        rateSheets.addAll(rates.fallbacks(sheetId));
        for (String rateSheet : rateSheets) {
            List<BigDecimal> products = jdbc.query("SELECT (SELECT CASE WHEN r.to_date IS NULL OR r.to_date >= c.claim_date THEN c.amount * r.rate END FROM person p "
                    + "JOIN rate r ON r.sheet_id = ? AND r.grade = (SELECT g.grade FROM person_grade g "
                    + "WHERE g.person_id = p.id AND (g.from_date IS NULL OR g.from_date <= c.claim_date) "
                    + "ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY) WHERE p.id = c.person_id "
                    + "AND (r.from_date IS NULL OR r.from_date <= c.claim_date) "
                    + "ORDER BY r.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY) AS product "
                    + "FROM claim c WHERE c.sheet_id = ? AND c.id = ?", (rs, n) -> rs.getBigDecimal("product"),
                    rateSheet, sheetId, id);
            product = products.isEmpty() ? null : products.get(0);
            if (product != null) {
                break;
            }
        }
        if (product == null) {
            return null;
        }
        BigDecimal rounded = product.movePointLeft(2).setScale(2, mode);
        if (!floored) {
            return rounded;
        }
        List<Date> dates = jdbc.queryForList("SELECT claim_date FROM claim WHERE sheet_id = ? AND id = ?", Date.class,
                sheetId, id);
        BigDecimal floor = dates.isEmpty() ? null : settings.floors(sheetId).apply(dates.get(0).toLocalDate().toString());
        return Dues.floored(rounded, floor);
    }

    /** A person's claims on the sheet, newest first. */
    public List<ClaimResponse> listOf(String sheetId, long personId) {
        return withLogs(sheetId, jdbc.query("SELECT id, person_id, amount, claim_date, note, status, claim_number, settled_due, opened_by, stated, stated_due, corrects, listed, due_by, defer_until, proofs, split_from, locked_by, late_entry, reminded, ref, tags, void_reason, settle_batch, added, waived, photo_proofs, held, review_assigned, " + DEFERRED + " FROM claim "
                + "WHERE sheet_id = ? AND person_id = ? ORDER BY listed DESC", ROW, sheetId, personId));
    }

    /** Bind a claim to a figure (null: n/a), or leave it unbound when {@code stated} is false. */
    public void bind(String sheetId, long id, boolean stated, BigDecimal due) {
        jdbc.update("UPDATE claim SET stated = ?, stated_due = ? WHERE sheet_id = ? AND id = ?", stated,
                stated ? due : null, sheetId, id);
    }

    /**
     * Move a DRAFT, OPEN or PENDING claim to another person: it keeps its date (the caller renumbers it), loses any figure a
     * statement bound it to, and is listed as its new person's newest claim. False when it is in no such status.
     */
    public boolean reassign(String sheetId, long id, long personId) {
        return jdbc.update("UPDATE claim SET person_id = ?, stated = FALSE, stated_due = NULL, "
                + "listed = NEXT VALUE FOR claim_listed_seq WHERE sheet_id = ? AND id = ? "
                + "AND status IN ('DRAFT', 'OPEN', 'PENDING')", personId, sheetId, id) == 1;
    }

    /**
     * Write a line to a claim's status log: its status now, the user who changed it, the sheet's today and its due as
     * computed now ("n/a" when none). Called in the transaction that made the change, after it.
     */
    public void log(String sheetId, long id, String user) {
        ClaimResponse c = find(sheetId, id).orElse(null);
        if (c == null) {
            return;
        }
        BigDecimal due = due(sheetId, id);
        jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, log_date, due) "
                + "SELECT ?, ?, ?, ?, today, ? FROM sheet WHERE id = ?", sheetId, id, c.status(), user,
                due == null ? "n/a" : due.setScale(2).toPlainString(), sheetId);
    }

    /** Share a claim with a person on the sheet: they hold the share percent of its due. */
    public void share(String sheetId, long id, long personId, BigDecimal share) {
        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share) VALUES (?, ?, ?, ?)", sheetId, id,
                personId, share);
    }

    /** Keep a comment on a claim: its user, the day (the sheet's today) and its text. */
    public void comment(String sheetId, long id, String user, LocalDate day, String text) {
        jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, comment_date, text) VALUES (?, ?, ?, ?, ?)",
                sheetId, id, user, java.sql.Date.valueOf(day), text);
    }

    /**
     * Add a line to a DRAFT claim and set its amount to its lines' quantities times unit amounts added up; false
     * when the sheet has no such draft.
     */
    public boolean addLine(String sheetId, long id, String label, int qty, BigDecimal unit) {
        Integer drafts = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND id = ? AND status = 'DRAFT'",
                Integer.class, sheetId, id);
        if (drafts == null || drafts == 0) {
            return false;
        }
        jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit) VALUES (?, ?, ?, ?, ?)", sheetId, id,
                label, qty, unit);
        jdbc.update("UPDATE claim SET amount = (SELECT COALESCE(SUM(l.qty * l.unit), 0) FROM claim_line l"
                + " WHERE l.sheet_id = ? AND l.claim_id = ?) WHERE sheet_id = ? AND id = ?", sheetId, id, sheetId, id);
        return true;
    }

    /** Whether a claim has lines (its amount is then theirs added up). */
    public boolean hasLines(String sheetId, long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim_line WHERE sheet_id = ? AND claim_id = ?",
                Integer.class, sheetId, id);
        return n != null && n > 0;
    }

    /** The claims with their status logs and comments, oldest line first. */
    private List<ClaimResponse> withLogs(String sheetId, List<ClaimResponse> found) {
        if (found.isEmpty()) {
            return found;
        }
        java.util.Map<Long, List<String>> logs = new java.util.HashMap<>();
        String sql = "SELECT claim_id, status, by_user, log_date, due FROM claim_log WHERE sheet_id = ?"
                + (found.size() == 1 ? " AND claim_id = ?" : "") + " ORDER BY id";
        Object[] args = found.size() == 1 ? new Object[] { sheetId, found.get(0).id() } : new Object[] { sheetId };
        jdbc.query(sql, rs -> {
                    logs.computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>())
                            .add(rs.getString("status") + " by " + rs.getString("by_user") + " on "
                                    + rs.getDate("log_date").toLocalDate() + " due=" + rs.getString("due"));
                }, args);
        java.util.Map<Long, List<String>> comments = new java.util.HashMap<>();
        String csql = "SELECT claim_id, by_user, comment_date, text FROM claim_comment WHERE sheet_id = ?"
                + (found.size() == 1 ? " AND claim_id = ?" : "") + " ORDER BY id";
        jdbc.query(csql, rs -> {
                    comments.computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>())
                            .add(rs.getString("by_user") + " on " + rs.getDate("comment_date").toLocalDate() + ": "
                                    + rs.getString("text"));
                }, args);
        java.util.Map<Long, List<String>> lines = new java.util.HashMap<>();
        String lsql = "SELECT claim_id, label, qty, unit FROM claim_line WHERE sheet_id = ?"
                + (found.size() == 1 ? " AND claim_id = ?" : "") + " ORDER BY id";
        jdbc.query(lsql, rs -> {
                    lines.computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>())
                            .add(rs.getString("label") + " " + rs.getInt("qty") + " x "
                                    + rs.getBigDecimal("unit").setScale(2).toPlainString());
                }, args);
        java.util.Map<Long, List<ClaimShare>> shares = new java.util.HashMap<>();
        String ssql = "SELECT s.claim_id, s.person_id, p.name, s.share FROM claim_share s JOIN person p ON p.id = s.person_id"
                + " WHERE s.sheet_id = ?" + (found.size() == 1 ? " AND s.claim_id = ?" : "") + " ORDER BY s.id";
        jdbc.query(ssql, rs -> {
                    shares.computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>())
                            .add(new ClaimShare(rs.getLong("person_id"), rs.getString("name"),
                                    rs.getBigDecimal("share").setScale(2).toPlainString()));
                }, args);
        return found.stream().map(c -> c.withLog(List.copyOf(logs.getOrDefault(c.id(), List.of())))
                        .withShares(List.copyOf(shares.getOrDefault(c.id(), List.of())))
                        .withComments(List.copyOf(comments.getOrDefault(c.id(), List.of())))
                        .withLines(List.copyOf(lines.getOrDefault(c.id(), List.of()))))
                .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
    }
    /**
     * The person's numbered claims on the sheet in the order they were opened: by the sheet's today when each was
     * opened (its first OPEN log line; its date when it has none), then by the order they were added.
     */
    public List<ClaimResponse> numberedInOpenOrder(String sheetId, long personId) {
        List<Long> ids = jdbc.queryForList("SELECT c.id FROM claim c WHERE c.sheet_id = ? AND c.person_id = ?"
                + " AND c.claim_number IS NOT NULL ORDER BY COALESCE((SELECT MIN(l.log_date) FROM claim_log l"
                + " WHERE l.claim_id = c.id AND l.status = 'OPEN'), c.claim_date), c.id", Long.class, sheetId, personId);
        return ids.stream().map(id -> find(sheetId, id).orElseThrow()).toList();
    }

    /**
     * Move the person's claims to another sheet with their status, dates, notes, tags, frozen figures, logs and
     * comments. Each loses any figure a statement bound, its reference, its settle batch, any lock and its number
     * (the caller numbers it again on the other sheet); its tags are noted as used on the other sheet.
     */
    public void transfer(String fromSheet, String toSheet, long personId) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?", Long.class,
                fromSheet, personId);
        for (Long id : ids) {
            jdbc.update("UPDATE claim_log SET sheet_id = ? WHERE sheet_id = ? AND claim_id = ?", toSheet, fromSheet, id);
            jdbc.update("UPDATE claim_comment SET sheet_id = ? WHERE sheet_id = ? AND claim_id = ?", toSheet, fromSheet, id);
            jdbc.update("UPDATE claim_line SET sheet_id = ? WHERE sheet_id = ? AND claim_id = ?", toSheet, fromSheet, id);
            jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND claim_id = ?", fromSheet, id);
        }
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND person_id = ?", fromSheet, personId);
        jdbc.update("UPDATE claim SET sheet_id = ?, ref = NULL, settle_batch = NULL,"
                + " batch_key = NULL, locked_by = NULL, claim_number = NULL WHERE sheet_id = ? AND person_id = ?",
                toSheet, fromSheet, personId);
        for (String tags : jdbc.queryForList("SELECT tags FROM claim WHERE sheet_id = ? AND person_id = ? AND tags IS NOT NULL",
                String.class, toSheet, personId)) {
            useTags(toSheet, tags);
        }
    }

    /** Point the person's claims that correct, or were split from, an old number at its new one. */
    public void renumberLinks(String sheetId, long personId, java.util.Map<String, String> numbers) {
        for (java.util.Map<String, Object> c : jdbc.queryForList("SELECT id, corrects, split_from FROM claim"
                + " WHERE sheet_id = ? AND person_id = ? AND (corrects IS NOT NULL OR split_from IS NOT NULL)", sheetId, personId)) {
            Object corrects = c.get("corrects");
            Object splitFrom = c.get("split_from");
            jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ?",
                    corrects == null ? null : numbers.getOrDefault(corrects.toString(), corrects.toString()),
                    splitFrom == null ? null : numbers.getOrDefault(splitFrom.toString(), splitFrom.toString()),
                    c.get("id"));
        }
    }
}
