package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Stores the claims of each sheet's people. */
@Repository
public class ClaimRepository {

    private final JdbcTemplate jdbc;

    public ClaimRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Tags once carried by claims that have since left the sheet, sorted. */
    public List<String> tagsLeft(String sheetId) {
        return jdbc.queryForList("SELECT tag FROM sheet_tag_used WHERE sheet_id = ? ORDER BY tag", String.class, sheetId);
    }

    /** The sheet's claims, newest first. */
    public List<ClaimResponse> list(String sheetId) {
        return withLogs(sheetId, jdbc.query("SELECT id, person_id, amount, claim_date, note, status, number, settled_due, opened_by, stated, stated_due, corrects, due_by, deferred_until, proofs, split_from, locked_by, late_entry, reminded_on, ref, tags, tags_used, void_reason, waived, proofs_photo, held FROM claim WHERE sheet_id = ? ORDER BY list_order DESC, id DESC",
                ROW, sheetId));
    }

    /** Add a line to a claim's status log: its new status, who changed it, the sheet's today and its due then. */
    public void log(String sheetId, long claimId, String status, String by, LocalDate on, String due) {
        jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, on_date, due) VALUES (?, ?, ?, ?, ?, ?)",
                sheetId, claimId, status, by, Date.valueOf(on), due);
    }

    /** Add a comment to a claim: its text, who wrote it and the sheet's today. */
    public void comment(String sheetId, long claimId, String by, LocalDate on, String text) {
        jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, on_date, text) VALUES (?, ?, ?, ?, ?)",
                sheetId, claimId, by, Date.valueOf(on), text);
    }

    /** Share a claim with a person: their share (percent, two decimals). */
    public void addShare(String sheetId, long claimId, long personId, BigDecimal share) {
        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share) VALUES (?, ?, ?, ?)",
                sheetId, claimId, personId, share);
    }

    /** Assign a claim's review to a user. */
    public void setReviewUser(String sheetId, long claimId, String user) {
        jdbc.update("UPDATE claim SET review_user = ? WHERE id = ? AND sheet_id = ?", user, claimId, sheetId);
    }

    /** Add a line to a claim: its label, quantity and unit amount. */
    public void addLine(String sheetId, long claimId, String label, int qty, BigDecimal unit) {
        jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit) VALUES (?, ?, ?, ?, ?)",
                sheetId, claimId, label, qty, unit);
    }

    /** The sum of a claim's lines (quantity times unit amount), or null when it has no lines. */
    public BigDecimal linesTotal(String sheetId, long claimId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim_line WHERE sheet_id = ? AND claim_id = ?",
                Integer.class, sheetId, claimId);
        if (n == null || n == 0) return null;
        BigDecimal total = jdbc.queryForObject("SELECT SUM(qty * unit) FROM claim_line WHERE sheet_id = ? AND claim_id = ?",
                BigDecimal.class, sheetId, claimId);
        return (total == null ? BigDecimal.ZERO : total).setScale(2);
    }

    /** Set a DRAFT claim's amount; returns whether it was set. */
    public boolean setDraftAmount(String sheetId, long id, BigDecimal amount) {
        return jdbc.update("UPDATE claim SET amount = ? WHERE id = ? AND sheet_id = ? AND status = 'DRAFT'",
                amount, id, sheetId) > 0;
    }

    /** The sheet's today on the claim's latest status log line of the given status; null when it has none. */
    public LocalDate lastLoggedOn(String sheetId, long claimId, String status) {
        List<LocalDate> on = jdbc.query("SELECT on_date FROM claim_log WHERE sheet_id = ? AND claim_id = ? AND status = ? ORDER BY seq DESC",
                (rs, n) -> rs.getDate(1).toLocalDate(), sheetId, claimId, status);
        return on.isEmpty() ? null : on.get(0);
    }

    /** The claims with their status logs (oldest line first), read from the sheet's log in one go. */
    private List<ClaimResponse> withLogs(String sheetId, List<ClaimResponse> found) {
        if (found.isEmpty()) return found;
        java.util.Map<Long, List<String>> lines = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, status, by_user, on_date, due FROM claim_log WHERE sheet_id = ? ORDER BY seq",
                rs -> {
                    lines.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(rs.getString(2) + " by " + rs.getString(3) + " on "
                                    + rs.getDate(4).toLocalDate() + " due=" + rs.getString(5));
                }, sheetId);
        List<ClaimResponse> out = new java.util.ArrayList<>(found.size());
        java.util.Map<Long, List<String>> comments = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, by_user, on_date, text FROM claim_comment WHERE sheet_id = ? ORDER BY seq",
                rs -> {
                    comments.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(rs.getString(2) + " on " + rs.getDate(3).toLocalDate() + ": " + rs.getString(4));
                }, sheetId);
        java.util.Map<Long, Integer> batches = new java.util.HashMap<>();
        jdbc.query("SELECT id, batch FROM claim WHERE sheet_id = ? AND batch IS NOT NULL",
                rs -> {
                    batches.put(rs.getLong(1), rs.getInt(2));
                }, sheetId);
        java.util.Map<Long, List<String>> claimLines = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, label, qty, unit FROM claim_line WHERE sheet_id = ? ORDER BY seq",
                rs -> {
                    claimLines.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(rs.getString(2) + " " + rs.getInt(3) + " x " + rs.getBigDecimal(4).setScale(2).toPlainString());
                }, sheetId);
        java.util.Map<Long, List<ClaimResponse.ClaimShare>> shares = new java.util.HashMap<>();
        jdbc.query("SELECT s.claim_id, s.person_id, p.name, s.share FROM claim_share s JOIN person p ON p.id = s.person_id"
                + " WHERE s.sheet_id = ? ORDER BY s.seq",
                rs -> {
                    shares.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(new ClaimResponse.ClaimShare(rs.getLong(2), rs.getString(3),
                                    rs.getBigDecimal(4).setScale(2).toPlainString()));
                }, sheetId);
        java.util.Map<Long, String> reviewers = new java.util.HashMap<>();
        jdbc.query("SELECT id, review_user FROM claim WHERE sheet_id = ? AND review_user IS NOT NULL",
                rs -> {
                    reviewers.put(rs.getLong(1), rs.getString(2));
                }, sheetId);
        for (ClaimResponse c : found)
            out.add(c.withLog(lines.get(c.id())).withComments(comments.get(c.id())).withBatch(batches.get(c.id()))
                    .withLines(claimLines.get(c.id())).withShares(shares.get(c.id()))
                    .withReviewAssigned(reviewers.get(c.id())));
        return out;
    }

    private static final RowMapper<ClaimResponse> ROW = (rs, n) -> new ClaimResponse(rs.getLong(1), rs.getLong(2),
            rs.getBigDecimal(3).setScale(2).toPlainString(), rs.getDate(4).toLocalDate().toString(),
            rs.getString(5), rs.getString(6), rs.getString(7),
            rs.getBigDecimal(8) == null ? null : rs.getBigDecimal(8).setScale(2).toPlainString(), rs.getString(9),
            rs.getBoolean(10), rs.getBigDecimal(11) == null ? null : rs.getBigDecimal(11).setScale(2).toPlainString(),
            rs.getString(12), rs.getDate(13) == null ? null : rs.getDate(13).toLocalDate().toString(),
            java.util.List.of(), rs.getDate(14) == null ? null : rs.getDate(14).toLocalDate().toString(), rs.getInt(15),
            rs.getString(16), rs.getString(17), rs.getBoolean(18),
            rs.getDate(19) == null ? null : rs.getDate(19).toLocalDate().toString(), rs.getString(20),
            tagList(rs.getString(21)), tagList(rs.getString(22)), rs.getString(23)).withWaived(rs.getBoolean(24)).withProofsPhoto(rs.getInt(25)).withHeld(rs.getBoolean(26));

    private static List<String> tagList(String stored) {
        return stored == null || stored.isEmpty() ? List.of() : List.of(stored.split(","));
    }

    /** A person's claims on the sheet, newest first. */
    public List<ClaimResponse> ofPerson(String sheetId, long personId) {
        return withLogs(sheetId, jdbc.query("SELECT id, person_id, amount, claim_date, note, status, number, settled_due, opened_by, stated, stated_due, corrects, due_by, deferred_until, proofs, split_from, locked_by, late_entry, reminded_on, ref, tags, tags_used, void_reason, waived, proofs_photo, held"
                + " FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY list_order DESC, id DESC", ROW, sheetId, personId));
    }

    /** Unbind every claim of a person: live again. */
    public void unbindPerson(String sheetId, long personId) {
        jdbc.update("UPDATE claim SET stated = FALSE, stated_due = NULL WHERE person_id = ? AND sheet_id = ? AND stated",
                personId, sheetId);
    }

    /** Bind (stated, with its figure; null when n/a) or unbind (not stated) a claim. */
    public void setStated(String sheetId, long id, boolean stated, BigDecimal due) {
        jdbc.update("UPDATE claim SET stated = ?, stated_due = ? WHERE id = ? AND sheet_id = ?",
                stated, stated ? due : null, id, sheetId);
    }

    /** A claim on the sheet, or null when there is no such claim there. */
    public ClaimResponse find(String sheetId, long claimId) {
        List<ClaimResponse> found = jdbc.query(
                "SELECT id, person_id, amount, claim_date, note, status, number, settled_due, opened_by, stated, stated_due, corrects, due_by, deferred_until, proofs, split_from, locked_by, late_entry, reminded_on, ref, tags, tags_used, void_reason, waived, proofs_photo, held FROM claim WHERE id = ? AND sheet_id = ?",
                ROW, claimId, sheetId);
        return found.isEmpty() ? null : withLogs(sheetId, found).get(0);
    }

    /** The sheet's claim with a number, or null when no claim there has it. */
    public ClaimResponse findByNumber(String sheetId, String number) {
        List<ClaimResponse> found = jdbc.query(
                "SELECT id, person_id, amount, claim_date, note, status, number, settled_due, opened_by, stated, stated_due, corrects, due_by, deferred_until, proofs, split_from, locked_by, late_entry, reminded_on, ref, tags, tags_used, void_reason, waived, proofs_photo, held FROM claim WHERE number = ? AND sheet_id = ?",
                ROW, number, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The sheet's void reasons, in the order added. */
    public List<String> voidReasons(String sheetId) {
        return new net.officefloor.hq.app.voidreason.VoidReasonRepository(jdbc).list(sheetId);
    }

    /** Record the reason a claim was voided with (null: none). */
    public void setVoidReason(String sheetId, long id, String reason) {
        jdbc.update("UPDATE claim SET void_reason = ? WHERE id = ? AND sheet_id = ?", reason, id, sheetId);
    }

    /** Move a claim to a status if it is still in one of the given ones; returns whether it moved. */
    public boolean changeStatus(String sheetId, long id, List<String> from, String to) {
        String in = String.join(", ", java.util.Collections.nCopies(from.size(), "?"));
        Object[] args = new Object[3 + from.size()];
        args[0] = to;
        args[1] = id;
        args[2] = sheetId;
        for (int i = 0; i < from.size(); i++) args[3 + i] = from.get(i);
        return jdbc.update("UPDATE claim SET status = ? WHERE id = ? AND sheet_id = ? AND status IN (" + in + ")",
                args) > 0;
    }

    /**
     * The rate (percent) of the grade a person on the sheet has in force on a date that applies on it: the one
     * whose from-date is the latest on or before it (no from-date: from the beginning of time), or null
     * when there is none or its to-date is before the date; with none on the sheet, its parent's, up to three levels up.
     */
    public BigDecimal rateOf(String sheetId, long personId, LocalDate on) {
        return rateOf(sheetId, personId, on, null);
    }

    /**
     * As {@link #rateOf(String, long, LocalDate)}, for a claim (by id; null: any claim): a rate version saved
     * forward-only after the claim was added does not apply to it.
     */
    public BigDecimal rateOf(String sheetId, long personId, LocalDate on, Long claimId) {
        List<String> grade = jdbc.query(
                "SELECT " + net.officefloor.hq.app.person.PersonRepository.GRADE_ON + " FROM person p WHERE p.id = ? AND p.sheet_id = ?",
                (rs, n) -> rs.getString(1), Date.valueOf(on), personId, sheetId);
        if (grade.isEmpty() || grade.get(0) == null) return null;
        String pct = net.officefloor.hq.app.rate.RateResponse.rateAt(
                new net.officefloor.hq.app.rate.RateRepository(jdbc).effective(sheetId), grade.get(0), on.toString(), claimId);
        return pct == null ? null : new BigDecimal(pct);
    }

    /** Fix (or, with null, leave live) a settled claim's due. */
    public void setSettledDue(String sheetId, long id, BigDecimal due) {
        jdbc.update("UPDATE claim SET settled_due = ? WHERE id = ? AND sheet_id = ?", due, id, sheetId);
    }

    /**
     * Start the sheet's next settle batch, made by a user, and return its number (1, 2, ...); the sheet's
     * row is locked first, so two batches at once never share a number.
     */
    public int nextBatch(String sheetId, String by) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, sheetId);
        Integer n = jdbc.queryForObject("SELECT COALESCE(MAX(number), 0) + 1 FROM settle_batch WHERE sheet_id = ?",
                Integer.class, sheetId);
        jdbc.update("INSERT INTO settle_batch (sheet_id, number, by_user) VALUES (?, ?, ?)", sheetId, n, by);
        return n;
    }

    /** The number of the sheet's last settle batch; null when there has been none. */
    public Integer lastBatch(String sheetId) {
        return jdbc.queryForObject("SELECT MAX(number) FROM settle_batch WHERE sheet_id = ?", Integer.class, sheetId);
    }

    /** Mark a claim as settled by a settle batch (null: by none). */
    public void setBatch(String sheetId, long id, Integer batch) {
        jdbc.update("UPDATE claim SET batch = ? WHERE id = ? AND sheet_id = ? AND batch IS DISTINCT FROM ?",
                batch, id, sheetId, batch);
    }

    /**
     * Take the sheet's next claim number: the sheets of a tree (joined by their parent settings) share
     * one sequence, so it is the next after the last number given on any sheet of the tree. Atomic: the
     * tree's sheet rows are locked (in id order) first, so two openings at once never share one.
     */
    public long nextNumber(String sheetId) {
        java.util.List<String> tree = new java.util.ArrayList<>(treeOf(sheetId));
        java.util.Collections.sort(tree);
        long last = 0;
        boolean found = false;
        for (String s : tree) {
            List<Long> seq = jdbc.queryForList("SELECT claim_seq FROM sheet WHERE id = ? FOR UPDATE", Long.class, s);
            if (seq.isEmpty()) continue;
            if (s.equals(sheetId)) found = true;
            if (seq.get(0) != null) last = Math.max(last, seq.get(0));
        }
        if (!found) throw new IllegalStateException("No such sheet.");
        long n = last + 1;
        jdbc.update("UPDATE sheet SET claim_seq = ? WHERE id = ?", n, sheetId);
        return n;
    }

    /**
     * Take the next number in a fiscal year's sequence, shared across the sheet's tree: one past the
     * highest that fiscal year has reached on any sheet of the tree. Returns the label FY&lt;yyyy&gt;-&lt;n&gt;.
     */
    public String nextFiscalNumber(String sheetId, int fiscalYear) {
        java.util.List<String> tree = new java.util.ArrayList<>(treeOf(sheetId));
        java.util.Collections.sort(tree);
        String key = "FY:" + fiscalYear;
        long last = 0;
        boolean found = false;
        for (String s : tree) {
            List<Long> seq = jdbc.queryForList("SELECT claim_seq FROM sheet WHERE id = ? FOR UPDATE", Long.class, s);
            if (seq.isEmpty()) continue;
            if (s.equals(sheetId)) found = true;
            List<Long> fy = jdbc.queryForList("SELECT last_n FROM claim_period_seq WHERE sheet_id = ? AND seq_key = ?",
                    Long.class, s, key);
            if (!fy.isEmpty() && fy.get(0) != null) last = Math.max(last, fy.get(0));
        }
        if (!found) throw new IllegalStateException("No such sheet.");
        long n = last + 1;
        jdbc.update("MERGE INTO claim_period_seq t USING (VALUES (CAST(? AS VARCHAR(200)), CAST(? AS VARCHAR(220)), CAST(? AS BIGINT))) s(sid, k, n)"
                + " ON t.sheet_id = s.sid AND t.seq_key = s.k"
                + " WHEN MATCHED THEN UPDATE SET t.last_n = s.n"
                + " WHEN NOT MATCHED THEN INSERT (sheet_id, seq_key, last_n) VALUES (s.sid, s.k, s.n)", sheetId, key, n);
        return "FY" + fiscalYear + "-" + n;
    }

    /** The fiscal year (named by the calendar year its first day falls in) a date falls in. */
    public static int fiscalYearOf(LocalDate date, int startMonth) {
        return date.getMonthValue() >= startMonth ? date.getYear() : date.getYear() - 1;
    }

    /** The ids of every sheet in a sheet's tree: its topmost ancestor and all that ancestor's descendants. */
    private java.util.Set<String> treeOf(String sheetId) {
        java.util.Set<String> up = new java.util.HashSet<>();
        String root = sheetId;
        up.add(root);
        while (true) {
            List<String> p = jdbc.queryForList(
                    "SELECT setting_val FROM sheet_setting WHERE sheet_id = ? AND setting_key = 'parent'", String.class, root);
            String parent = p.isEmpty() ? null : p.get(0);
            if (parent == null || parent.isEmpty() || !up.add(parent)) break;
            root = parent;
        }
        java.util.Set<String> tree = new java.util.LinkedHashSet<>();
        java.util.Deque<String> todo = new java.util.ArrayDeque<>();
        tree.add(root);
        todo.add(root);
        while (!todo.isEmpty()) {
            String s = todo.poll();
            for (String child : jdbc.queryForList(
                    "SELECT sheet_id FROM sheet_setting WHERE setting_key = 'parent' AND setting_val = ?", String.class, s))
                if (tree.add(child)) todo.add(child);
        }
        tree.add(sheetId);
        return tree;
    }

    /**
     * Take the next number in a period's own sequence (null period: claims in no period, numbered X-n);
     * the sheet's row is held by the caller, so two openings never share one. Returns the label.
     */
    public String nextPeriodNumber(String sheetId, String period) {
        String key = period == null ? "X" : "P:" + period;
        jdbc.update("MERGE INTO claim_period_seq t USING (VALUES (CAST(? AS VARCHAR(200)), CAST(? AS VARCHAR(220)))) s(sid, k)"
                + " ON t.sheet_id = s.sid AND t.seq_key = s.k"
                + " WHEN MATCHED THEN UPDATE SET t.last_n = t.last_n + 1"
                + " WHEN NOT MATCHED THEN INSERT (sheet_id, seq_key, last_n) VALUES (s.sid, s.k, 1)", sheetId, key);
        Long n = jdbc.queryForObject("SELECT last_n FROM claim_period_seq WHERE sheet_id = ? AND seq_key = ?",
                Long.class, sheetId, key);
        return (period == null ? "X" : period) + "-" + n;
    }

    /** The sheet's today, or null when there is no such sheet. */
    public LocalDate today(String sheetId) {
        List<LocalDate> found = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, n) -> rs.getDate(1).toLocalDate(), sheetId);
        return net.officefloor.hq.app.preview.Preview.apply(found.isEmpty() ? null : found.get(0));
    }

    /** Record who opened a claim. */
    /** Record {@code by} as the user who last edited the claim. */
    public void setEditedBy(String sheetId, long id, String by) {
        jdbc.update("UPDATE claim SET edited_by = ? WHERE id = ? AND sheet_id = ?", by, id, sheetId);
    }

    /** The user who last edited the claim, or null when it was never edited. */
    public String editedBy(String sheetId, long id) {
        List<String> r = jdbc.queryForList("SELECT edited_by FROM claim WHERE id = ? AND sheet_id = ?", String.class, id, sheetId);
        return r.isEmpty() ? null : r.get(0);
    }

    public void setOpenedBy(String sheetId, long id, String by) {
        jdbc.update("UPDATE claim SET opened_by = ? WHERE id = ? AND sheet_id = ?", by, id, sheetId);
    }

    /** Set (or, with null, clear) a claim's number. */
    public void setNumber(String sheetId, long id, String number) {
        jdbc.update("UPDATE claim SET number = ? WHERE id = ? AND sheet_id = ?", number, id, sheetId);
    }

    /** Each person's place in the sheet's list (0 first), by person id: by position, then id. */
    public java.util.Map<Long, Integer> personPlaces(String sheetId) {
        java.util.Map<Long, Integer> out = new java.util.HashMap<>();
        for (Long pid : jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY position, id",
                Long.class, sheetId))
            out.put(pid, out.size());
        return out;
    }

    /** Whether the person is on the sheet. */
    public boolean personOnSheet(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, personId, sheetId);
        return n != null && n > 0;
    }

    /** The name of a person on the sheet, or null when there is no such person there. */
    public String personName(String sheetId, long personId) {
        List<String> found = jdbc.query("SELECT name FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getString(1), personId, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The approver of a person on the sheet (null: none). */
    public String personApprover(String sheetId, long personId) {
        List<String> found = jdbc.queryForList("SELECT approver FROM person WHERE id = ? AND sheet_id = ?",
                String.class, personId, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** How many of a person's claims on the sheet are OPEN or PENDING. */
    public int openOrPendingOf(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND status IN ('OPEN', 'PENDING')", Integer.class, sheetId, personId);
        return n == null ? 0 : n;
    }

    /** Whether a person on the sheet has a flag in force on the sheet's today: on or before its until-date. */
    public boolean personFlagged(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person p JOIN sheet s ON s.id = p.sheet_id"
                + " WHERE p.id = ? AND p.sheet_id = ? AND p.flag_reason IS NOT NULL AND p.flag_until IS NOT NULL"
                + " AND s.today IS NOT NULL AND s.today <= p.flag_until", Integer.class, personId, sheetId);
        return n != null && n > 0;
    }

    /** The person a claim on the sheet belongs to, or null when there is no such claim there. */
    public Long personOf(String sheetId, long claimId) {
        List<Long> found = jdbc.query("SELECT person_id FROM claim WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getLong(1), claimId, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    public long add(String sheetId, long personId, BigDecimal amount, LocalDate date, String note) {
        return add(sheetId, personId, amount, date, note, null);
    }

    /** Mark a claim as added while the period containing its due-by was soft-closed. */
    public void markLateEntry(String sheetId, long id) {
        jdbc.update("UPDATE claim SET late_entry = TRUE WHERE id = ? AND sheet_id = ?", id, sheetId);
    }

    /** Add a draft claim with an external reference (null: none). */
    public long add(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String corrects, String ref) {
        long id = add(sheetId, personId, amount, date, note, corrects);
        if (ref != null) jdbc.update("UPDATE claim SET ref = ? WHERE id = ? AND sheet_id = ?", ref, id, sheetId);
        return id;
    }

    /**
     * Set a claim's tags (sorted; empty: none), adding them to every tag it has ever carried. A tag never
     * holds a comma, so they are stored comma separated.
     */
    public void setTags(String sheetId, long id, List<String> tags) {
        ClaimResponse c = find(sheetId, id);
        if (c == null) return;
        java.util.TreeSet<String> used = new java.util.TreeSet<>(c.tagsUsed());
        used.addAll(tags);
        jdbc.update("UPDATE claim SET tags = ?, tags_used = ? WHERE id = ? AND sheet_id = ?",
                tags.isEmpty() ? null : String.join(",", tags), used.isEmpty() ? null : String.join(",", used), id, sheetId);
    }

    /** Whether a claim on the sheet other than {@code except} (null: none) has the reference, without regard to case. */
    public boolean refUsed(String sheetId, String ref, Long except) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND ref IS NOT NULL AND LOWER(ref) = LOWER(?)"
                + " AND (CAST(? AS BIGINT) IS NULL OR id <> ?)", Integer.class, sheetId, ref, except, except);
        return n != null && n > 0;
    }

    /** Set (or, with null, clear) a draft claim's external reference. */
    public void setRef(String sheetId, long id, String ref) {
        jdbc.update("UPDATE claim SET ref = ? WHERE id = ? AND sheet_id = ?", ref, id, sheetId);
    }

    /** Add a draft claim; {@code corrects} is the number of the claim a correction corrects (null: none). */
    public long add(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String corrects) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, corrects, list_order) VALUES (?, ?, ?, ?, ?, ?, 0)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setDate(4, Date.valueOf(date));
            ps.setString(5, note);
            ps.setString(6, corrects);
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        jdbc.update("UPDATE claim SET due_by = ? WHERE id = ? AND sheet_id = ?",
                Date.valueOf(dueByFor(sheetId, personId, date)), id, sheetId);
        takeNextPlace(sheetId, id);
        return id;
    }

    /**
     * The due-by a claim of a person on the sheet dated {@code date} would be fixed with if added now: the
     * terms in force on the day it is created (the sheet's today) counted from its date.
     */
    public LocalDate dueByFor(String sheetId, long personId, LocalDate date) {
        return businessDaysAfter(sheetId, date, termsOf(sheetId, personId, createdOn(sheetId, date)));
    }

    /** The due-by a claim dated {@code date} of a person not yet on the sheet (no own terms, of this grade) would be fixed with if added now. */
    public LocalDate dueByForGrade(String sheetId, String grade, LocalDate date) {
        return businessDaysAfter(sheetId, date, termsOfGrade(sheetId, grade, createdOn(sheetId, date)));
    }

    /** The day a claim added now is created: the sheet's today (the claim's date when the sheet has none). */
    private LocalDate createdOn(String sheetId, LocalDate date) {
        LocalDate today = today(sheetId);
        return today != null ? today : date;
    }

    /** The terms-th business day after a claim's date, skipping weekends and the sheet's holidays now. */
    private LocalDate businessDaysAfter(String sheetId, LocalDate date, int terms) {
        return new net.officefloor.hq.app.holiday.HolidayRepository(jdbc).businessDaysAfter(sheetId, date, terms);
    }

    /** Re-fix a claim's due-by. */
    public void setDueBy(String sheetId, long id, LocalDate dueBy) {
        jdbc.update("UPDATE claim SET due_by = ? WHERE id = ? AND sheet_id = ?", Date.valueOf(dueBy), id, sheetId);
    }

    /** Set a claim's due-by directly: it stays as set, a holiday added later does not move it. */
    public void overrideDueBy(String sheetId, long id, LocalDate dueBy) {
        jdbc.update("UPDATE claim SET due_by = ?, due_by_set = TRUE WHERE id = ? AND sheet_id = ?", Date.valueOf(dueBy), id, sheetId);
    }

    /** Whether a claim's due-by was set directly by a steward (and so stays as set). */
    public boolean dueBySet(String sheetId, long id) {
        Boolean set = jdbc.queryForObject("SELECT due_by_set FROM claim WHERE id = ? AND sheet_id = ?", Boolean.class, id, sheetId);
        return Boolean.TRUE.equals(set);
    }

    /** A claim's due-by as fixed at its creation (its date, for a claim with none fixed); its period is the one containing it. */
    public static LocalDate dueByOf(ClaimResponse c) {
        return LocalDate.parse(c.dueBy() != null ? c.dueBy() : c.date());
    }

    /**
     * The person's own terms (days) in force on a date, else the terms in force on a date for the grade a person on the sheet has in force on it: that
     * grade's own terms (terms-&lt;grade&gt;) in force on it, else the sheet's terms in force on it, else
     * the starting 14.
     */
    public int termsOf(String sheetId, long personId, LocalDate on) {
        List<Integer> personal = jdbc.query("SELECT " + net.officefloor.hq.app.person.PersonRepository.TERMS_ON
                + " FROM person p WHERE p.id = ? AND p.sheet_id = ?",
                (rs, n) -> rs.getObject(1) == null ? null : rs.getInt(1), Date.valueOf(on), personId, sheetId);
        if (!personal.isEmpty() && personal.get(0) != null) return personal.get(0);
        List<String> grade = jdbc.query("SELECT " + net.officefloor.hq.app.person.PersonRepository.GRADE_ON
                + " FROM person p WHERE p.id = ? AND p.sheet_id = ?", (rs, n) -> rs.getString(1),
                Date.valueOf(on), personId, sheetId);
        return termsOfGrade(sheetId, grade.isEmpty() ? null : grade.get(0), on);
    }

    /** The grade a person on the sheet has in force on a date, or null when there is no such person. */
    public String gradeOf(String sheetId, long personId, LocalDate on) {
        List<String> grade = jdbc.query("SELECT " + net.officefloor.hq.app.person.PersonRepository.GRADE_ON
                + " FROM person p WHERE p.id = ? AND p.sheet_id = ?", (rs, n) -> rs.getString(1),
                Date.valueOf(on), personId, sheetId);
        return grade.isEmpty() ? null : grade.get(0);
    }

    /** The terms in force on a date for a grade: its own terms (terms-&lt;grade&gt;), else the sheet's, else the starting 14. */
    private int termsOfGrade(String sheetId, String grade, LocalDate on) {
        String own = grade == null ? null
                : settingOn(sheetId, net.officefloor.hq.app.setting.SettingRepository.TERMS + "-" + grade, on);
        if (own != null) return Integer.parseInt(own);
        String sheet = settingOn(sheetId, net.officefloor.hq.app.setting.SettingRepository.TERMS, on);
        return sheet != null ? Integer.parseInt(sheet) : net.officefloor.hq.app.setting.SettingRepository.DEFAULT_TERMS;
    }

    /** A dated setting's value in force on a date (the latest from-date on or before it); null when blank or none. */
    private String settingOn(String sheetId, String key, LocalDate on) {
        List<String> found = jdbc.queryForList(
                "SELECT setting_val FROM sheet_setting_dated WHERE sheet_id = ? AND setting_key = ? AND from_date <= ?"
                        + " ORDER BY from_date DESC LIMIT 1", String.class, sheetId, key, Date.valueOf(on));
        return found.isEmpty() || found.get(0) == null || found.get(0).isEmpty() ? null : found.get(0);
    }

    /** Give a claim the sheet's next place in the list, so it is listed first (newest). */
    private void takeNextPlace(String sheetId, long id) {
        jdbc.update("UPDATE claim SET list_order = (SELECT COALESCE(MAX(c.list_order), 0) + 1 FROM claim c WHERE c.sheet_id = ?)"
                + " WHERE id = ? AND sheet_id = ?", sheetId, id, sheetId);
    }

    /**
     * Move a claim to another person while it is still DRAFT, OPEN or PENDING: it loses any figure a
     * statement bound it to and is listed as its new person's newest claim. Returns whether it moved.
     */
    public boolean reassign(String sheetId, long id, long fromPersonId, long toPersonId) {
        boolean moved = jdbc.update("UPDATE claim SET person_id = ?, stated = FALSE, stated_due = NULL"
                + " WHERE id = ? AND sheet_id = ? AND person_id = ? AND status IN ('DRAFT', 'OPEN', 'PENDING')",
                toPersonId, id, sheetId, fromPersonId) > 0;
        if (moved) takeNextPlace(sheetId, id);
        return moved;
    }

    /**
     * Split an amount off an OPEN claim: it keeps the rest and loses any figure a statement bound it to.
     * Returns whether it was still OPEN with that amount (and so was changed).
     */
    public boolean splitOff(String sheetId, long id, BigDecimal was, BigDecimal rest) {
        return jdbc.update("UPDATE claim SET amount = ?, stated = FALSE, stated_due = NULL"
                + " WHERE id = ? AND sheet_id = ? AND status = 'OPEN' AND amount = ?", rest, id, sheetId, was) > 0;
    }

    /** Record the number of the claim a claim was split from. */
    public void setSplitFrom(String sheetId, long id, String number) {
        jdbc.update("UPDATE claim SET split_from = ? WHERE id = ? AND sheet_id = ?", number, id, sheetId);
    }

    /** Defer a claim until a date while it is still OPEN; returns whether it was deferred. */
    public boolean defer(String sheetId, long id, LocalDate until) {
        return jdbc.update("UPDATE claim SET deferred_until = ? WHERE id = ? AND sheet_id = ? AND status = 'OPEN'",
                Date.valueOf(until), id, sheetId) > 0;
    }

    /** Raise a claim's proofs count by one (a receipt) while it is in one of the given statuses; returns whether it was raised. */
    public boolean addProof(String sheetId, long id, List<String> statuses) {
        return addProof(sheetId, id, statuses, "receipt");
    }

    /** Raise a claim's proofs count by one of a kind (receipt or photo) while it is in one of the given statuses; returns whether it was raised. */
    public boolean addProof(String sheetId, long id, List<String> statuses, String kind) {
        String in = String.join(", ", java.util.Collections.nCopies(statuses.size(), "?"));
        List<Object> args = new java.util.ArrayList<>(List.of(id, sheetId));
        args.addAll(statuses);
        return jdbc.update("UPDATE claim SET proofs = proofs + 1" + ("photo".equals(kind) ? ", proofs_photo = proofs_photo + 1" : "") + " WHERE id = ? AND sheet_id = ? AND status IN (" + in + ")",
                args.toArray()) > 0;
    }

    /** Change a claim on the sheet while it is still a draft; returns whether it was changed. */
    public boolean updateDraft(String sheetId, long id, BigDecimal amount, LocalDate date, String note, String corrects) {
        return jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ?, corrects = ? WHERE id = ? AND sheet_id = ? AND status = 'DRAFT'",
                amount, Date.valueOf(date), note, corrects, id, sheetId) > 0;
    }

    /** Re-date a claim while it is still OPEN or PENDING and dated {@code was}; returns whether it was re-dated. */
    public boolean redate(String sheetId, long id, LocalDate was, LocalDate date) {
        return jdbc.update("UPDATE claim SET claim_date = ? WHERE id = ? AND sheet_id = ? AND claim_date = ?"
                + " AND status IN ('OPEN', 'PENDING')", Date.valueOf(date), id, sheetId, Date.valueOf(was)) > 0;
    }

    /** Take a draft's editor lock for {@code by} if no one else holds it; returns whether {@code by} holds it now. */
    public boolean lock(String sheetId, long id, String by) {
        return jdbc.update("UPDATE claim SET locked_by = ? WHERE id = ? AND sheet_id = ? AND status = 'DRAFT'"
                + " AND (locked_by IS NULL OR locked_by = ?)", by, id, sheetId, by) > 0;
    }

    /** Release the editor locks {@code by} holds on the person's other claims (one editor per person). */
    public void unlockOthers(String sheetId, long personId, long keep, String by) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND person_id = ? AND id <> ? AND locked_by = ?",
                sheetId, personId, keep, by);
    }

    /** Release a claim's editor lock if {@code by} holds it. */
    public void unlock(String sheetId, long id, String by) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE id = ? AND sheet_id = ? AND locked_by = ?", id, sheetId, by);
    }

    /** Release every editor lock on the sheet (its today changed). */
    public void unlockAll(String sheetId) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND locked_by IS NOT NULL", sheetId);
    }

    /** Who holds a claim's editor lock; null when no one does or there is no such claim. */
    public String lockedBy(String sheetId, long id) {
        List<String> found = jdbc.query("SELECT locked_by FROM claim WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getString(1), id, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Mark a claim reminded on a date if it is OPEN or PENDING and not reminded on it yet; returns whether it was. */
    public boolean remind(String sheetId, long id, LocalDate on) {
        return jdbc.update("UPDATE claim SET reminded_on = ? WHERE id = ? AND sheet_id = ? AND status IN ('OPEN', 'PENDING')"
                + " AND (reminded_on IS NULL OR reminded_on <> ?)", Date.valueOf(on), id, sheetId, Date.valueOf(on)) > 0;
    }

    /** Waive an OPEN or PENDING claim's late charge if it is not waived yet; returns whether it was. */
    public boolean waive(String sheetId, long id) {
        return jdbc.update("UPDATE claim SET waived = TRUE WHERE id = ? AND sheet_id = ? AND status IN ('OPEN', 'PENDING')"
                + " AND waived = FALSE", id, sheetId) > 0;
    }

    /** Hold or release an OPEN or PENDING claim if it is not so already; returns whether it was changed. */
    public boolean setHeld(String sheetId, long id, boolean held) {
        return jdbc.update("UPDATE claim SET held = ? WHERE id = ? AND sheet_id = ? AND status IN ('OPEN', 'PENDING')"
                + " AND held = ?", held, id, sheetId, !held) > 0;
    }

    /** Mark a claim escalated if it was never escalated; returns whether it was (false: escalated before). */
    public boolean escalate(String sheetId, long id) {
        return jdbc.update("UPDATE claim SET escalated = TRUE WHERE id = ? AND sheet_id = ? AND escalated = FALSE", id, sheetId) > 0;
    }
}
