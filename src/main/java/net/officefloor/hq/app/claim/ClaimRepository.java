package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import net.officefloor.hq.app.setting.SettingsRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Data access for the claims on a sheet. */
@Repository
public class ClaimRepository {

    private static final String COLUMNS = "id, sheet_id, person_id, amount, claim_date, note, status, claim_number, settled_due, opened_by, stated, stated_due, corrects, listed, due_by, "
            + "COALESCE((SELECT k.claim_date FROM claim k WHERE k.sheet_id = claim.sheet_id AND k.person_id = claim.person_id"
            + " AND k.claim_number = claim.corrects), claim_date) AS round_date, "
            + "(SELECT LISTAGG(l.status || ' by ' || l.by_user || ' on ' || CAST(l.log_date AS VARCHAR) || ' due='"
            + " || COALESCE(CAST(l.due AS VARCHAR), 'n/a'), CHAR(10)) WITHIN GROUP (ORDER BY l.id)"
            + " FROM claim_log l WHERE l.claim_id = claim.id) AS status_log, deferred_until, "
            + "CASE WHEN claim.status IN ('OPEN', 'SETTLED') AND NOT claim.stated AND claim.deferred_until IS NOT NULL AND claim.deferred_until >"
            + " (SELECT s.today FROM sheet s WHERE s.id = claim.sheet_id) THEN TRUE ELSE FALSE END AS deferred_now, proofs, split_from, locked_by, late_entry, reminded_on, ext_ref, tags, void_reason, "
            + "(SELECT LISTAGG(m.by_user || ' on ' || CAST(m.comment_date AS VARCHAR) || ': ' || m.text, CHAR(10))"
            + " WITHIN GROUP (ORDER BY m.id) FROM claim_comment m WHERE m.claim_id = claim.id) AS comments, settle_batch, "
            + "(SELECT LISTAGG(n.label || ' ' || CAST(n.qty AS VARCHAR) || ' x ' || CAST(n.unit AS VARCHAR), CHAR(10))"
            + " WITHIN GROUP (ORDER BY n.id) FROM claim_line n WHERE n.claim_id = claim.id) AS claim_lines, waived, proofs_photo, held, "
            + "(SELECT LISTAGG(CAST(h.person_id AS VARCHAR) || ':' || CAST(h.share AS VARCHAR), CHAR(10))"
            + " WITHIN GROUP (ORDER BY h.id) FROM claim_share h WHERE h.claim_id = claim.id) AS claim_shares, review_assignee";

    private final JdbcTemplate jdbc;

    public ClaimRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Claim map(ResultSet rs, int n) throws SQLException {
        return new Claim(rs.getLong("id"), rs.getString("sheet_id"), rs.getLong("person_id"),
                rs.getBigDecimal("amount").setScale(2), rs.getObject("claim_date", LocalDate.class),
                rs.getString("note"), ClaimStatus.valueOf(rs.getString("status")),
                rs.getString("claim_number"), rs.getBigDecimal("settled_due"), rs.getString("opened_by"),
                rs.getBoolean("stated"), rs.getBigDecimal("stated_due"), rs.getString("corrects"),
                rs.getObject("round_date", LocalDate.class), rs.getLong("listed"),
                rs.getObject("due_by", LocalDate.class), lines(rs.getString("status_log")),
                rs.getObject("deferred_until", LocalDate.class), rs.getBoolean("deferred_now"), rs.getInt("proofs"),
                rs.getString("split_from"), rs.getString("locked_by"),
                rs.getBoolean("late_entry"), rs.getObject("reminded_on", LocalDate.class), rs.getString("ext_ref"), rs.getString("tags"),
                rs.getString("void_reason"), lines(rs.getString("comments")),
                rs.getObject("settle_batch", Integer.class), lines(rs.getString("claim_lines")),
                rs.getBoolean("waived"), rs.getInt("proofs_photo"), rs.getBoolean("held"),
                shares(rs.getString("claim_shares")), rs.getString("review_assignee"));
    }

    private static List<ClaimShare> shares(String listed) {
        return lines(listed).stream().map(l -> {
            int at = l.indexOf(':');
            return new ClaimShare(Long.parseLong(l.substring(0, at)), new BigDecimal(l.substring(at + 1)).setScale(2));
        }).toList();
    }

    /** Give a person a share of a claim (after the shares it already has). */
    public void share(long claimId, long personId, BigDecimal share) {
        jdbc.update("INSERT INTO claim_share (claim_id, person_id, share) VALUES (?, ?, ?)", claimId, personId, share);
    }

    private static List<String> lines(String log) {
        return log == null || log.isEmpty() ? List.of() : List.of(log.split("\n"));
    }

    /** Every claim on the sheet, newest first. */
    public List<Claim> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? ORDER BY listed DESC, id DESC",
                ClaimRepository::map, sheetId);
    }

    public Optional<Claim> find(String sheetId, long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND id = ?",
                ClaimRepository::map, sheetId, id).stream().findFirst();
    }

    public Claim insert(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, LocalDate dueBy) {
        return insert(sheetId, personId, amount, date, note, null, dueBy, null, null);
    }

    public Claim insert(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String corrects,
            LocalDate dueBy) {
        return insert(sheetId, personId, amount, date, note, corrects, dueBy, null, null);
    }

    /** Whether another claim on the sheet (not {@code except}, when given) carries the reference, compared without regard to case. */
    public boolean refUsed(String sheetId, String ref, Long except) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND LOWER(ext_ref) = LOWER(?) AND id <> ?",
                Integer.class, sheetId, ref, except == null ? -1L : except);
        return n != null && n > 0;
    }

    /**
     * Add a draft claim; {@code corrects} is the number of the claim a correction corrects, else null.
     * {@code dueBy} is fixed now and never changes after. {@code ref} is its external reference, else null.
     */
    public Claim insert(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String corrects,
            LocalDate dueBy, String ref) {
        return insert(sheetId, personId, amount, date, note, corrects, dueBy, ref, null);
    }

    /** Add a draft claim as {@link #insert(String, long, BigDecimal, LocalDate, String, String, LocalDate, String)}, carrying
     *  {@code tags} (sorted, comma separated; null for none), each recorded as used on the sheet. */
    public Claim insert(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String corrects,
            LocalDate dueBy, String ref, String tags) {
        // The terms the due-by was fixed with: it was just worked out over the sheet's holidays as they stand now.
        Integer terms = date == null || dueBy == null ? null
                : SettingsRepository.businessDaysBetween(date, dueBy, holidays(sheetId));
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, corrects, due_by, ext_ref, tags, due_terms) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setObject(4, date);
            ps.setString(5, note);
            ps.setObject(6, corrects);
            ps.setObject(7, dueBy);
            ps.setString(8, ref);
            ps.setString(9, tags);
            ps.setObject(10, terms);
            return ps;
        }, keys);
        recordTags(sheetId, tags);
        return find(sheetId, keys.getKey().longValue()).orElseThrow();
    }

    /** Mark a claim as a late entry: added while the period its date falls in is soft-closed. */
    public void markLateEntry(String sheetId, long id) {
        jdbc.update("UPDATE claim SET late_entry = TRUE WHERE sheet_id = ? AND id = ?", sheetId, id);
    }

    /** Change a draft claim's amount, date, note and reference; false when there is no such draft on the sheet. */
    public boolean update(String sheetId, long id, BigDecimal amount, LocalDate date, String note, String corrects, String ref) {
        return jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ?, corrects = ?, ext_ref = ? WHERE sheet_id = ? AND id = ? AND status = ?",
                amount, date, note, corrects, ref, sheetId, id, ClaimStatus.DRAFT.name()) == 1;
    }

    /** Change a draft claim's amount, date, note, reference and tags; false when there is no such draft on the sheet. */
    public boolean update(String sheetId, long id, BigDecimal amount, LocalDate date, String note, String corrects, String ref,
            String tags) {
        boolean done = jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ?, corrects = ?, ext_ref = ?, tags = ?"
                + " WHERE sheet_id = ? AND id = ? AND status = ?",
                amount, date, note, corrects, ref, tags, sheetId, id, ClaimStatus.DRAFT.name()) == 1;
        if (done) {
            recordTags(sheetId, tags);
        }
        return done;
    }

    /** Set a claim's tags (sorted, comma separated; null for none), recording each as used on the sheet. */
    public void setTags(String sheetId, long id, String tags) {
        jdbc.update("UPDATE claim SET tags = ? WHERE sheet_id = ? AND id = ?", tags, sheetId, id);
        recordTags(sheetId, tags);
    }

    /** Record each tag (sorted, comma separated; null for none) as used on the sheet. */
    private void recordTags(String sheetId, String tags) {
        if (tags == null || tags.isEmpty()) {
            return;
        }
        for (String tag : tags.split(",")) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, tag);
        }
    }

    /** Every tag ever used on a claim of the sheet, sorted. */
    public List<String> tagsUsed(String sheetId) {
        return jdbc.queryForList("SELECT tag FROM sheet_tag WHERE sheet_id = ? ORDER BY tag", String.class, sheetId);
    }

    /** How many of the person's claims are OPEN or PENDING with a due-by (their date when none) from..to inclusive. */
    public int countOpenOrPendingIn(String sheetId, long personId, LocalDate from, LocalDate to) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND status IN ('OPEN', 'PENDING') AND COALESCE(due_by, claim_date) BETWEEN ? AND ?",
                Integer.class, sheetId, personId, from, to);
        return n == null ? 0 : n;
    }

    /** How many of a person's claims are OPEN or PENDING. */
    public int countOpenOrPending(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND status IN ('OPEN', 'PENDING')", Integer.class, sheetId, personId);
        return n == null ? 0 : n;
    }

    /** Set a claim's status only while it is one of {@code from}; false when it is not (nothing changes). */
    public boolean updateStatus(String sheetId, long id, Collection<ClaimStatus> from, ClaimStatus to) {
        String in = String.join(", ", from.stream().map(s -> "'" + s.name() + "'").toList());
        return jdbc.update("UPDATE claim SET status = ? WHERE sheet_id = ? AND id = ? AND status IN (" + in + ")",
                to.name(), sheetId, id) == 1;
    }

    /** Record the reason a claim was voided with (null: none). */
    public void setVoidReason(String sheetId, long id, String reason) {
        jdbc.update("UPDATE claim SET void_reason = ? WHERE sheet_id = ? AND id = ?", reason, sheetId, id);
    }

    /** Take the sheet's next settle batch number, atomically so two batches never share one. */
    public int nextSettleBatch(String sheetId) {
        Integer next = jdbc.queryForObject("SELECT last_settle_batch FROM FINAL TABLE ("
                + "UPDATE sheet SET last_settle_batch = last_settle_batch + 1 WHERE id = ?)", Integer.class, sheetId);
        return next;
    }

    /** Record the settle batch a claim was settled in (null: settled one at a time). */
    public void setSettleBatch(String sheetId, long id, Integer batch) {
        jdbc.update("UPDATE claim SET settle_batch = ? WHERE sheet_id = ? AND id = ?", batch, sheetId, id);
    }

    /**
     * Give the claim the next number in its tree's sheet-wide sequence for the fiscal year {@code fy}:
     * {@code FY<fy>-<n>}, one after the last number given in that fiscal year on any sheet of the tree (the sheet's
     * root up the parent chain and every sheet below it). The tree's sheet rows are held while the number is taken,
     * so two claims of a tree never share one. Numbers given before (plain 1, 2, ...) are left as they are.
     */
    public void assignNextNumber(String sheetId, long id, int fy) {
        List<String> tree = treeOf(sheetId);
        String in = String.join(", ", java.util.Collections.nCopies(tree.size(), "?"));
        jdbc.query("SELECT id FROM sheet WHERE id IN (" + in + ") ORDER BY id FOR UPDATE",
                (rs, i) -> rs.getString(1), tree.toArray());
        String key = "FY:" + fy;
        List<Object> args = new java.util.ArrayList<>(tree);
        args.add(key);
        long last = 0;
        for (Long n : jdbc.query("SELECT last_number FROM claim_sequence WHERE sheet_id IN (" + in + ") AND seq_key = ?",
                (rs, i) -> rs.getLong(1), args.toArray())) {
            last = Math.max(last, n);
        }
        long next = last + 1;
        if (jdbc.update("UPDATE claim_sequence SET last_number = ? WHERE sheet_id = ? AND seq_key = ?", next, sheetId, key) == 0) {
            jdbc.update("INSERT INTO claim_sequence (sheet_id, seq_key, last_number) VALUES (?, ?, ?)", sheetId, key, next);
        }
        jdbc.update("UPDATE claim SET claim_number = ? WHERE sheet_id = ? AND id = ?", "FY" + fy + "-" + next, sheetId, id);
    }

    /** The sheets of the sheet's tree: its root (up the parent chain) and every sheet below the root, the sheet included. */
    private List<String> treeOf(String sheetId) {
        java.util.Set<String> up = new java.util.LinkedHashSet<>();
        String root = sheetId;
        up.add(root);
        for (String p = parentOf(root); p != null && !p.isEmpty() && up.add(p); p = parentOf(p)) {
            root = p;
        }
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        java.util.Deque<String> queue = new java.util.ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            String s = queue.poll();
            if (seen.add(s)) {
                queue.addAll(jdbc.query("SELECT sheet_id FROM sheet_setting WHERE setting_key = 'parent' AND setting_value = ?",
                        (rs, i) -> rs.getString(1), s));
            }
        }
        seen.add(sheetId);
        return new java.util.ArrayList<>(seen);
    }

    private String parentOf(String sheetId) {
        return jdbc.query("SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = 'parent'",
                (rs, i) -> rs.getString(1), sheetId).stream().findFirst().map(String::trim).orElse(null);
    }

    /**
     * Give the claim the next number in its period's own sequence: {@code <period>-<n>}, or {@code X-<n>}
     * when {@code period} is null (a claim in no period). Called with the sheet's row held, so two claims never share one.
     */
    public void assignNextPeriodNumber(String sheetId, long id, String period) {
        String key = period == null ? "X" : "P:" + period;
        if (jdbc.update("UPDATE claim_sequence SET last_number = last_number + 1 WHERE sheet_id = ? AND seq_key = ?",
                sheetId, key) == 0) {
            jdbc.update("INSERT INTO claim_sequence (sheet_id, seq_key, last_number) VALUES (?, ?, 1)", sheetId, key);
        }
        Long next = jdbc.queryForObject("SELECT last_number FROM claim_sequence WHERE sheet_id = ? AND seq_key = ?",
                Long.class, sheetId, key);
        jdbc.update("UPDATE claim SET claim_number = ? WHERE sheet_id = ? AND id = ?",
                (period == null ? "X" : period) + "-" + next, sheetId, id);
    }

    /** Record who opened the claim. */
    public void setOpenedBy(String sheetId, long id, String user) {
        jdbc.update("UPDATE claim SET opened_by = ? WHERE sheet_id = ? AND id = ?", user, sheetId, id);
    }

    /** Record who last edited the claim. */
    public void setEditedBy(String sheetId, long id, String user) {
        jdbc.update("UPDATE claim SET edited_by = ? WHERE sheet_id = ? AND id = ?", user, sheetId, id);
    }

    /** The user who last edited the claim, else null. */
    public String editedBy(String sheetId, long id) {
        return jdbc.queryForList("SELECT edited_by FROM claim WHERE sheet_id = ? AND id = ?", String.class, sheetId, id)
                .stream().filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    /** Fix the claim's due as it was when settled. */
    public void setSettledDue(String sheetId, long id, BigDecimal due) {
        jdbc.update("UPDATE claim SET settled_due = ? WHERE sheet_id = ? AND id = ?", due, sheetId, id);
    }

    /** Fix a SETTLED claim's due again (null: n/a); false when it is not SETTLED (nothing changes). */
    public boolean resettle(String sheetId, long id, BigDecimal due) {
        return jdbc.update("UPDATE claim SET settled_due = ? WHERE sheet_id = ? AND id = ? AND status = ?",
                due, sheetId, id, ClaimStatus.SETTLED.name()) == 1;
    }

    /** The person's claim with the given number on the sheet, if any. */
    public Optional<Claim> findByNumber(String sheetId, long personId, String number) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND person_id = ? AND claim_number = ?",
                ClaimRepository::map, sheetId, personId, number).stream().findFirst();
    }

    /** Every claim of the person on the sheet, newest first. */
    public List<Claim> listForPerson(String sheetId, long personId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY listed DESC, id DESC",
                ClaimRepository::map, sheetId, personId);
    }

    /**
     * Move a DRAFT, OPEN or PENDING claim to another person: it keeps its date (the caller renumbers it), is released
     * from any statement binding and is listed as the newest claim. False when its status does not allow it (nothing changes).
     */
    public boolean reassign(String sheetId, long id, long personId) {
        return jdbc.update("UPDATE claim SET person_id = ?, stated = FALSE, stated_due = NULL,"
                + " listed = NEXT VALUE FOR claim_listed_seq WHERE sheet_id = ? AND id = ? AND status IN (?, ?, ?)",
                personId, sheetId, id, ClaimStatus.DRAFT.name(), ClaimStatus.OPEN.name(), ClaimStatus.PENDING.name()) == 1;
    }

    /** Defer an OPEN claim until a date; false when it is not OPEN (nothing changes). */
    public boolean defer(String sheetId, long id, LocalDate until) {
        return jdbc.update("UPDATE claim SET deferred_until = ? WHERE sheet_id = ? AND id = ? AND status = ?",
                until, sheetId, id, ClaimStatus.OPEN.name()) == 1;
    }

    private java.util.Set<LocalDate> holidays(String sheetId) {
        return new java.util.HashSet<>(jdbc.query("SELECT holiday_date FROM sheet_holiday WHERE sheet_id = ?",
                (rs, n) -> rs.getObject(1, LocalDate.class), sheetId));
    }

    /**
     * Fix again the due-by of every claim on the sheet that is not SETTLED or VOID and whose due-by is on or after
     * {@code from}: the terms-th business day after its date, by the terms it was fixed with, over the sheet's
     * holidays now. Returns how many due-bys moved.
     */
    public int refixDueBy(String sheetId, LocalDate from) {
        java.util.Set<LocalDate> off = holidays(sheetId);
        record Row(long id, LocalDate date, LocalDate dueBy, int terms) {
        }
        List<Row> rows = jdbc.query("SELECT id, claim_date, due_by, due_terms FROM claim WHERE sheet_id = ?"
                + " AND status NOT IN (?, ?) AND due_by >= ? AND claim_date IS NOT NULL AND due_terms IS NOT NULL",
                (rs, n) -> new Row(rs.getLong(1), rs.getObject(2, LocalDate.class), rs.getObject(3, LocalDate.class),
                        rs.getInt(4)),
                sheetId, ClaimStatus.SETTLED.name(), ClaimStatus.VOID.name(), from);
        int moved = 0;
        for (Row r : rows) {
            LocalDate due = SettingsRepository.businessDaysAfter(r.date(), r.terms(), off);
            if (!due.equals(r.dueBy())) {
                jdbc.update("UPDATE claim SET due_by = ? WHERE id = ?", due, r.id());
                moved++;
            }
        }
        return moved;
    }

    /**
     * Set a DRAFT, OPEN or PENDING claim's due-by directly; it then stays as set (no terms, so a holiday added later
     * does not move it). False when it is none of those (nothing changes).
     */
    public boolean setDueBy(String sheetId, long id, LocalDate dueBy) {
        return jdbc.update("UPDATE claim SET due_by = ?, due_terms = NULL WHERE sheet_id = ? AND id = ? AND status IN (?, ?, ?)",
                dueBy, sheetId, id, ClaimStatus.DRAFT.name(), ClaimStatus.OPEN.name(), ClaimStatus.PENDING.name()) == 1;
    }

    /** Change an OPEN or PENDING claim's date (its due-by and statement binding stay); false when it is neither (nothing changes). */
    public boolean redate(String sheetId, long id, LocalDate date) {
        return jdbc.update("UPDATE claim SET claim_date = ? WHERE sheet_id = ? AND id = ? AND status IN (?, ?)",
                date, sheetId, id, ClaimStatus.OPEN.name(), ClaimStatus.PENDING.name()) == 1;
    }

    /**
     * Remind an OPEN or PENDING claim on {@code today}; false when it is neither or was already reminded on
     * {@code today} (nothing changes).
     */
    public boolean remind(String sheetId, long id, LocalDate today) {
        return jdbc.update("UPDATE claim SET reminded_on = ? WHERE sheet_id = ? AND id = ? AND status IN (?, ?)"
                + " AND (reminded_on IS NULL OR reminded_on <> ?)",
                today, sheetId, id, ClaimStatus.OPEN.name(), ClaimStatus.PENDING.name(), today) == 1;
    }

    /** Assign a REVIEW claim to a user for review; false when it is not in REVIEW (nothing changes). */
    public boolean assignReview(String sheetId, long id, String assignee) {
        return jdbc.update("UPDATE claim SET review_assignee = ? WHERE sheet_id = ? AND id = ? AND status = ?",
                assignee, sheetId, id, ClaimStatus.REVIEW.name()) == 1;
    }

    /** Waive the late charge of an OPEN or PENDING claim; false when it is neither or already waived (nothing changes). */
    public boolean waive(String sheetId, long id) {
        return jdbc.update("UPDATE claim SET waived = TRUE WHERE sheet_id = ? AND id = ? AND status IN (?, ?) AND waived = FALSE",
                sheetId, id, ClaimStatus.OPEN.name(), ClaimStatus.PENDING.name()) == 1;
    }

    /** Hold (or release) an OPEN or PENDING claim; false when it is neither or already so (nothing changes). */
    public boolean hold(String sheetId, long id, boolean held) {
        return jdbc.update("UPDATE claim SET held = ? WHERE sheet_id = ? AND id = ? AND status IN (?, ?) AND held <> ?",
                held, sheetId, id, ClaimStatus.OPEN.name(), ClaimStatus.PENDING.name(), held) == 1;
    }

    /** Mark the claim escalated; false when it already was (a claim escalates once, ever). */
    public boolean escalate(String sheetId, long id) {
        return jdbc.update("UPDATE claim SET escalated = TRUE WHERE sheet_id = ? AND id = ? AND escalated = FALSE",
                sheetId, id) == 1;
    }

    /** Raise the claim's proofs count by one, a receipt, while it is DRAFT, OPEN or PENDING; false when it is not (nothing changes). */
    public boolean addProof(String sheetId, long id) {
        return addProof(sheetId, id, "receipt");
    }

    /** Raise the claim's proofs count by one of the kind (receipt or photo) while it is DRAFT, OPEN or PENDING; false when it is not (nothing changes). */
    public boolean addProof(String sheetId, long id, String kind) {
        int photo = "photo".equals(kind) ? 1 : 0;
        return jdbc.update("UPDATE claim SET proofs = proofs + 1, proofs_photo = proofs_photo + ? WHERE sheet_id = ? AND id = ? AND status IN (?, ?, ?)",
                photo, sheetId, id, ClaimStatus.DRAFT.name(), ClaimStatus.OPEN.name(), ClaimStatus.PENDING.name()) == 1;
    }

    /** Append a line to the claim's status log: its status now, by whom, on the sheet's today, and its due then (null: n/a). */
    public void log(long id, ClaimStatus status, String user, LocalDate date, BigDecimal due) {
        jdbc.update("INSERT INTO claim_log (claim_id, status, by_user, log_date, due) VALUES (?, ?, ?, ?, ?)",
                id, status.name(), user, date, due == null ? null : due.setScale(2));
    }

    /** Append a comment to the claim: by whom, on the sheet's today, and its text. */
    public void comment(long id, String user, LocalDate date, String text) {
        jdbc.update("INSERT INTO claim_comment (claim_id, by_user, comment_date, text) VALUES (?, ?, ?, ?)",
                id, user, date, text);
    }

    /** Append a line to the claim: its label, quantity and unit amount. */
    public void addLine(long id, String label, int qty, BigDecimal unit) {
        jdbc.update("INSERT INTO claim_line (claim_id, label, qty, unit) VALUES (?, ?, ?, ?)", id, label, qty, unit.setScale(2));
    }

    /** Whether the claim has lines. */
    public boolean hasLines(long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim_line WHERE claim_id = ?", Integer.class, id);
        return n != null && n > 0;
    }

    /** The claim's lines added up: the quantities times the unit amounts (0.00 when it has none). */
    public BigDecimal linesTotal(long id) {
        BigDecimal t = jdbc.queryForObject("SELECT COALESCE(SUM(qty * unit), 0) FROM claim_line WHERE claim_id = ?",
                BigDecimal.class, id);
        return (t == null ? BigDecimal.ZERO : t).setScale(2);
    }

    /** Set a draft claim's amount; false when there is no such draft on the sheet. */
    public boolean setDraftAmount(String sheetId, long id, BigDecimal amount) {
        return jdbc.update("UPDATE claim SET amount = ? WHERE sheet_id = ? AND id = ? AND status = ?",
                amount, sheetId, id, ClaimStatus.DRAFT.name()) == 1;
    }

    /**
     * Split an OPEN claim: its amount becomes {@code remaining} and it is released from any statement binding.
     * False when it is not OPEN (nothing changes).
     */
    public boolean splitOff(String sheetId, long id, BigDecimal remaining) {
        return jdbc.update("UPDATE claim SET amount = ?, stated = FALSE, stated_due = NULL WHERE sheet_id = ? AND id = ? AND status = ?",
                remaining, sheetId, id, ClaimStatus.OPEN.name()) == 1;
    }

    /** Record the number of the claim this claim was split from. */
    public void setSplitFrom(String sheetId, long id, String number) {
        jdbc.update("UPDATE claim SET split_from = ? WHERE sheet_id = ? AND id = ?", number, sheetId, id);
    }

    /** Bind the claim to a due figure (null: n/a) as of a statement. */
    public void bind(String sheetId, long id, BigDecimal due) {
        jdbc.update("UPDATE claim SET stated = TRUE, stated_due = ? WHERE sheet_id = ? AND id = ?", due, sheetId, id);
    }

    /** Release the claim from any statement binding: its figure is live again. */
    public void unbind(String sheetId, long id) {
        jdbc.update("UPDATE claim SET stated = FALSE, stated_due = NULL WHERE sheet_id = ? AND id = ?", sheetId, id);
    }

    /**
     * Lock the claim's editor for {@code user}: false when another user holds the lock (nothing changes).
     * Taking a lock the user already holds succeeds.
     */
    public boolean lock(String sheetId, long id, String user) {
        return jdbc.update("UPDATE claim SET locked_by = ? WHERE sheet_id = ? AND id = ? AND (locked_by IS NULL OR locked_by = ?)",
                user, sheetId, id, user) == 1;
    }

    /** Release the claim's editor lock when {@code user} holds it. */
    public void unlock(String sheetId, long id, String user) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND id = ? AND locked_by = ?", sheetId, id, user);
    }

    /** Release every editor lock on the sheet (its today changed). */
    public void unlockAll(String sheetId) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND locked_by IS NOT NULL", sheetId);
    }
}
