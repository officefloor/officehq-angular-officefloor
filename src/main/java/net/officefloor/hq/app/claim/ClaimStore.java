package net.officefloor.hq.app.claim;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Persists the claims of each person on a sheet, listed newest first. */
@Repository
public class ClaimStore {

    private final JdbcTemplate jdbc;

    public ClaimStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String COLUMNS = "c.id, c.person_id, c.amount_cents, c.claim_date, c.note, c.status, c.number, c.due_cents, c.opened_by, c.stated, c.stated_cents, c.corrects_number, c.due_by, c.deferred_until, c.proofs, c.split_from, c.locked_by, c.late_entry, c.reminded_on, c.ref, c.tags, c.settle_batch, COALESCE(c.added_seq, c.id) AS added, c.waived, c.stated_whole, c.photo_proofs, c.held, c.review_user,"
            // the date the claim rounds by: a correction's is the date of the claim it corrects
            + " COALESCE((SELECT o.claim_date FROM claim o WHERE o.sheet_id = c.sheet_id AND o.person_id = c.person_id"
            + " AND o.number = c.corrects_number FETCH FIRST 1 ROW ONLY), c.claim_date) AS round_on";

    private static final RowMapper<Claim> ROW = (rs, i) -> new Claim(rs.getLong("id"), rs.getLong("person_id"),
            Claim.money(rs.getLong("amount_cents")), rs.getDate("claim_date").toLocalDate().toString(),
            rs.getString("note"), rs.getString("status"), rs.getString("number"), due(rs.getObject("due_cents", Long.class)),
            rs.getString("opened_by"), rs.getBoolean("stated"), due(rs.getObject("stated_cents", Long.class)),
            rs.getString("corrects_number"), rs.getDate("round_on").toLocalDate().toString(),
            rs.getDate("due_by").toLocalDate().toString(), List.of(),
            rs.getDate("deferred_until") == null ? null : rs.getDate("deferred_until").toLocalDate().toString(), rs.getInt("proofs"),
            rs.getString("split_from"), rs.getString("locked_by"), rs.getBoolean("late_entry"),
            rs.getDate("reminded_on") == null ? null : rs.getDate("reminded_on").toLocalDate().toString(),
            rs.getString("ref"), Claim.tagList(rs.getString("tags")), List.of(), rs.getObject("settle_batch", Integer.class), List.of(), rs.getLong("added"), rs.getBoolean("waived"), rs.getBoolean("stated_whole"), rs.getInt("photo_proofs"), rs.getBoolean("held"), List.of(), rs.getString("review_user"));

    private static String due(Long cents) {
        return cents == null ? null : Claim.money(cents);
    }

    public List<Claim> list(String sheetId) {
        return withLogs(sheetId, jdbc.query("SELECT " + COLUMNS + " FROM claim c WHERE c.sheet_id = ? ORDER BY c.list_seq DESC, c.id DESC", ROW, sheetId));
    }

    /** The claims, each with its status log (oldest first). */
    private List<Claim> withLogs(String sheetId, List<Claim> claims) {
        if (claims.isEmpty()) return claims;
        java.util.Map<Long, List<ClaimLogEntry>> logs = new java.util.HashMap<>();
        boolean one = claims.size() == 1;
        String sql = "SELECT claim_id, status, by_user, on_date, due FROM claim_log WHERE sheet_id = ?"
                + (one ? " AND claim_id = ?" : "") + " ORDER BY id";
        Object[] args = one ? new Object[] {sheetId, claims.get(0).id()} : new Object[] {sheetId};
        jdbc.query(sql, rs -> {
                    logs.computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>())
                            .add(new ClaimLogEntry(rs.getString("status"), rs.getString("by_user"),
                                    rs.getDate("on_date").toLocalDate().toString(), rs.getString("due")));
                }, args);
        List<Claim> out = new java.util.ArrayList<>(claims.size());
        java.util.Map<Long, List<ClaimComment>> comments = new java.util.HashMap<>();
        String csql = "SELECT claim_id, by_user, on_date, body FROM claim_comment WHERE sheet_id = ?"
                + (one ? " AND claim_id = ?" : "") + " ORDER BY id";
        jdbc.query(csql, rs -> {
                    comments.computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>())
                            .add(new ClaimComment(rs.getString("by_user"),
                                    rs.getDate("on_date").toLocalDate().toString(), rs.getString("body")));
                }, args);
        java.util.Map<Long, List<ClaimLine>> lines = new java.util.HashMap<>();
        String lsql = "SELECT claim_id, label, qty, unit_cents FROM claim_line WHERE sheet_id = ?"
                + (one ? " AND claim_id = ?" : "") + " ORDER BY id";
        jdbc.query(lsql, rs -> {
                    lines.computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>())
                            .add(new ClaimLine(rs.getString("label"), rs.getInt("qty"), Claim.money(rs.getLong("unit_cents"))));
                }, args);
        java.util.Map<Long, List<ClaimShare>> shares = new java.util.HashMap<>();
        String ssql = "SELECT s.claim_id, s.person_id, p.name, s.share_bp FROM claim_share s JOIN person p ON p.id = s.person_id"
                + " WHERE s.sheet_id = ?" + (one ? " AND s.claim_id = ?" : "") + " ORDER BY s.id";
        jdbc.query(ssql, rs -> {
                    shares.computeIfAbsent(rs.getLong("claim_id"), k -> new java.util.ArrayList<>())
                            .add(new ClaimShare(rs.getLong("person_id"), rs.getString("name"), Claim.money(rs.getLong("share_bp"))));
                }, args);
        for (Claim c : claims)
            out.add(c.withLog(logs.getOrDefault(c.id(), List.of())).withComments(comments.getOrDefault(c.id(), List.of()))
                    .withLines(lines.getOrDefault(c.id(), List.of())).withShares(shares.getOrDefault(c.id(), List.of())));
        return out;
    }

    /** Add a share of a claim held by another person, in hundredths of a percent. */
    public void share(String sheetId, long id, long personId, long bp) {
        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share_bp) VALUES (?, ?, ?, ?)",
                sheetId, id, personId, bp);
    }

    /** Add a comment to a claim, kept with who wrote it and the sheet's today. */
    public void comment(String sheetId, long id, String user, java.time.LocalDate on, String text) {
        jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, on_date, body) VALUES (?, ?, ?, ?, ?)",
                sheetId, id, user, Date.valueOf(on), text);
    }

    /** True when the claim has lines (its amount is then their total). */
    public boolean hasLines(String sheetId, long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim_line WHERE sheet_id = ? AND claim_id = ?",
                Integer.class, sheetId, id);
        return n != null && n > 0;
    }

    /**
     * Add a line to a DRAFT claim not locked by another user, setting its amount to the total of its
     * lines and recording {@code user} as its last editor; false when it is no longer such a draft.
     */
    public synchronized boolean addLine(String sheetId, long id, String user, String label, int qty, long unitCents) {
        Long total = jdbc.queryForObject("SELECT COALESCE(SUM(qty * unit_cents), 0) FROM claim_line WHERE sheet_id = ? AND claim_id = ?",
                Long.class, sheetId, id);
        long cents = (total == null ? 0 : total) + qty * unitCents;
        int n = jdbc.update("UPDATE claim SET amount_cents = ?, edited_by = ? WHERE id = ? AND sheet_id = ? AND status = 'DRAFT'"
                + " AND (locked_by IS NULL OR locked_by = ?)", cents, user, id, sheetId, user);
        if (n != 1) return false;
        jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit_cents) VALUES (?, ?, ?, ?, ?)",
                sheetId, id, label, qty, unitCents);
        return true;
    }

    /** Append a line to a claim's status log. */
    public void log(String sheetId, long id, String status, String user, java.time.LocalDate on, String due) {
        jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, on_date, due) VALUES (?, ?, ?, ?, ?, ?)",
                sheetId, id, status, user, Date.valueOf(on), due);
    }

    /** The sheet's today. */
    public java.time.LocalDate today(String sheetId) {
        List<Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        return found.isEmpty() ? null : net.officefloor.hq.app.preview.PreviewDate.or(found.get(0).toLocalDate());
    }

    /** The user name of the person's approver; null when they have none. */
    public String approver(String sheetId, long personId) {
        List<String> found = jdbc.queryForList("SELECT approver FROM person WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, personId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The until-date of the person's flag (the reason set) when it is in force on {@code on}: on or
     *  before that date; null otherwise. */
    public java.time.LocalDate flaggedUntil(String sheetId, long personId, java.time.LocalDate on) {
        List<Date> found = jdbc.queryForList("SELECT flag_until FROM person WHERE sheet_id = ? AND id = ?"
                + " AND flag_reason IS NOT NULL AND flag_until IS NOT NULL", Date.class, sheetId, personId);
        if (found.isEmpty() || found.get(0) == null || on == null) return null;
        java.time.LocalDate until = found.get(0).toLocalDate();
        return on.isAfter(until) ? null : until;
    }

    /** The claim on the sheet; null when no such claim is on it. */
    public Claim find(String sheetId, long id) {
        List<Claim> found = withLogs(sheetId, jdbc.query("SELECT " + COLUMNS + " FROM claim c WHERE c.id = ? AND c.sheet_id = ?", ROW,
                id, sheetId));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Move a claim from status {@code from} to {@code to}; false when it is no longer at {@code from}. */
    public boolean changeStatus(String sheetId, long id, String from, String to) {
        return jdbc.update("UPDATE claim SET status = ? WHERE id = ? AND sheet_id = ? AND status = ?",
                to, id, sheetId, from) == 1;
    }

    /** The sheet's void reasons, in the order added. */
    public List<String> voidReasons(String sheetId) {
        return jdbc.queryForList("SELECT reason FROM sheet_void_reason WHERE sheet_id = ? ORDER BY id", String.class,
                sheetId);
    }

    /** Record the reason a claim was voided with (null for none). */
    public void setVoidReason(String sheetId, long id, String reason) {
        jdbc.update("UPDATE claim SET void_reason = ? WHERE id = ? AND sheet_id = ?", reason, id, sheetId);
    }

    /** Add one proof of the kind (receipt or photo) to a claim still at {@code status}; false when it has moved on. */
    public boolean addProof(String sheetId, long id, String status, String kind) {
        return jdbc.update("UPDATE claim SET proofs = proofs + 1, photo_proofs = photo_proofs + ? WHERE id = ? AND sheet_id = ? AND status = ?",
                "photo".equals(kind) ? 1 : 0, id, sheetId, status) == 1;
    }

    /** Defer an OPEN claim until {@code until}; false when it is no longer OPEN. */
    public boolean defer(String sheetId, long id, java.time.LocalDate until) {
        return jdbc.update("UPDATE claim SET deferred_until = ? WHERE id = ? AND sheet_id = ? AND status = 'OPEN'",
                Date.valueOf(until), id, sheetId) == 1;
    }

    /** Set a claim still at {@code status} with due-by {@code old} to due-by {@code dueBy}, marking it as set
     *  directly so a holiday added later leaves it; false when it has moved on. */
    public boolean setDueBy(String sheetId, long id, String status, java.time.LocalDate old, java.time.LocalDate dueBy) {
        return jdbc.update("UPDATE claim SET due_by = ?, due_by_set = TRUE WHERE id = ? AND sheet_id = ? AND status = ? AND due_by = ?",
                Date.valueOf(dueBy), id, sheetId, status, Date.valueOf(old)) == 1;
    }

    /** Record {@code today} as an OPEN or PENDING claim's reminded date; false when it is in another
     *  status or was already reminded on that day. */
    public boolean remind(String sheetId, long id, java.time.LocalDate today) {
        return jdbc.update("UPDATE claim SET reminded_on = ? WHERE id = ? AND sheet_id = ? AND status IN ('OPEN', 'PENDING')"
                + " AND (reminded_on IS NULL OR reminded_on <> ?)", Date.valueOf(today), id, sheetId, Date.valueOf(today)) == 1;
    }

    /** Hold (true) or release (false) an OPEN or PENDING claim; false when it is in another status or
     *  already in that state. */
    public boolean hold(String sheetId, long id, boolean held) {
        return jdbc.update("UPDATE claim SET held = ? WHERE id = ? AND sheet_id = ? AND status IN ('OPEN', 'PENDING')"
                + " AND held = ?", held, id, sheetId, !held) == 1;
    }

    /** Assign a REVIEW claim's review to the user; false when it is not in REVIEW. */
    public boolean assignReview(String sheetId, long id, String user) {
        return jdbc.update("UPDATE claim SET review_user = ? WHERE id = ? AND sheet_id = ? AND status = 'REVIEW'",
                user, id, sheetId) == 1;
    }

    /** Waive an OPEN or PENDING claim's late charge; false when it is in another status or already waived. */
    public boolean waive(String sheetId, long id) {
        return jdbc.update("UPDATE claim SET waived = TRUE WHERE id = ? AND sheet_id = ? AND status IN ('OPEN', 'PENDING')"
                + " AND waived = FALSE", id, sheetId) == 1;
    }

    /** Mark a claim escalated; false when it already was (a claim is escalated once ever). */
    public boolean escalate(String sheetId, long id) {
        return jdbc.update("UPDATE claim SET escalated = TRUE WHERE id = ? AND sheet_id = ? AND escalated = FALSE",
                id, sheetId) == 1;
    }

    /** Re-date a claim still at {@code status} and dated {@code from}; its due-by and any bound figure stay. */
    public boolean redate(String sheetId, long id, String status, java.time.LocalDate from, java.time.LocalDate to) {
        return jdbc.update("UPDATE claim SET claim_date = ? WHERE id = ? AND sheet_id = ? AND status = ? AND claim_date = ?",
                Date.valueOf(to), id, sheetId, status, Date.valueOf(from)) == 1;
    }

    /** How many OPEN or PENDING claims the person has whose due-by falls between the dates (inclusive). */
    public int openOrPendingBetween(String sheetId, long personId, java.time.LocalDate from, java.time.LocalDate to) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND status IN ('OPEN', 'PENDING') AND due_by >= ? AND due_by <= ?", Integer.class, sheetId, personId,
                Date.valueOf(from), Date.valueOf(to));
        return n == null ? 0 : n;
    }

    /** How many OPEN or PENDING claims the person has on the sheet. */
    public int openOrPending(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND status IN ('OPEN', 'PENDING')", Integer.class, sheetId, personId);
        return n == null ? 0 : n;
    }

    /** Open a DRAFT claim, recording who opened it; false when it is no longer a draft. */
    public boolean open(String sheetId, long id, String user) {
        return open(sheetId, id, user, "OPEN");
    }

    /** Open a DRAFT claim to {@code to} (OPEN, or REVIEW above the review threshold), recording who opened it;
     *  false when it is no longer a draft. */
    public boolean open(String sheetId, long id, String user, String to) {
        return jdbc.update("UPDATE claim SET status = ?, opened_by = ? WHERE id = ? AND sheet_id = ? AND status = 'DRAFT'",
                to, user, id, sheetId) == 1;
    }

    /**
     * Settle an OPEN or PENDING claim, fixing {@code dueCents} as its due (null when no figure applies).
     * False when it is no longer at {@code from}, or when {@code user} is the one who opened or last edited it.
     */
    public boolean settle(String sheetId, long id, String from, String user, Long dueCents) {
        return jdbc.update("UPDATE claim c SET status = 'SETTLED', due_cents = ?"
                + " WHERE c.id = ? AND c.sheet_id = ? AND c.status = ?"
                + " AND (c.opened_by IS NULL OR c.opened_by <> ?)"
                + " AND (c.edited_by IS NULL OR c.edited_by <> ?)", dueCents, id, sheetId, from, user, user) == 1;
    }

    /**
     * Settle the OPEN claim a part-settle just split off, fixing {@code dueCents} as its due: the four-eyes rules were
     * judged on the original claim, so its opener (the user) may settle it. False when it is no longer OPEN.
     */
    public boolean settleSplit(String sheetId, long id, Long dueCents) {
        return jdbc.update("UPDATE claim SET status = 'SETTLED', due_cents = ? WHERE id = ? AND sheet_id = ? AND status = 'OPEN'",
                dueCents, id, sheetId) == 1;
    }

    /** The number of the sheet's last settle batch; null when there has been none. It stays when the
     *  claims it settled leave the sheet. */
    public Integer lastBatch(String sheetId) {
        List<Integer> found = jdbc.queryForList("SELECT settle_batches FROM sheet WHERE id = ?", Integer.class, sheetId);
        return found.isEmpty() || found.get(0) == null || found.get(0) == 0 ? null : found.get(0);
    }

    /** Start the sheet's next settle batch: its number (1, 2, ... in the order the batches happen). */
    public synchronized int nextBatch(String sheetId) {
        jdbc.update("UPDATE sheet SET settle_batches = settle_batches + 1 WHERE id = ?", sheetId);
        return jdbc.queryForObject("SELECT settle_batches FROM sheet WHERE id = ?", Integer.class, sheetId);
    }

    /** Mark the claim as settled by the given settle batch; null when it was settled one at a time. */
    public void setBatch(String sheetId, long id, Integer batch) {
        jdbc.update("UPDATE claim SET settle_batch = ? WHERE id = ? AND sheet_id = ?", batch, id, sheetId);
    }

    /** The user who last edited a claim (claim form or row amount entry); null when never edited. */
    public String editedBy(String sheetId, long id) {
        java.util.List<String> by = jdbc.queryForList("SELECT edited_by FROM claim WHERE id = ? AND sheet_id = ?",
                String.class, id, sheetId);
        return by.isEmpty() ? null : by.get(0);
    }

    /** Fix a SETTLED claim's due again ({@code dueCents}, null when no figure applies); false when it is no longer SETTLED. */
    public boolean resettle(String sheetId, long id, Long dueCents) {
        return jdbc.update("UPDATE claim SET due_cents = ? WHERE id = ? AND sheet_id = ? AND status = 'SETTLED'",
                dueCents, id, sheetId) == 1;
    }

    /**
     * Give an opened claim its number and return it. With {@code period} null it is the next
     * sheet-wide number of the claim's fiscal year, "FY<yyyy>-<n>"; otherwise the next in that period's own sequence, "<period>-<n>" (pass "" for
     * a claim in no period: "X-<n>", in a sequence of its own). The counter row is updated first, so concurrent openings on one
     * sheet queue on its lock and each gets its own.
     */
    public synchronized String number(String sheetId, long id, String period) {
        String number;
        if (period == null) {
            // Sheet-wide numbers restart each fiscal year: "FY<yyyy>-<n>", the fiscal year being the one
            // (by this sheet's fiscal start month) holding the date that places the claim in a period.
            // The sheets of a tree share each fiscal year's sequence: each sheet's counter ("FY:<yyyy>")
            // holds the last number it gave, so the next is one past the highest anywhere in the tree.
            java.time.LocalDate placed = jdbc.queryForObject("SELECT due_by FROM claim WHERE id = ? AND sheet_id = ?",
                    java.sql.Date.class, id, sheetId).toLocalDate();
            List<Integer> months = jdbc.queryForList("SELECT fiscal_start_month FROM sheet WHERE id = ?",
                    Integer.class, sheetId);
            int startMonth = months.isEmpty() || months.get(0) == null || months.get(0) < 1 || months.get(0) > 12
                    ? 1 : months.get(0);
            int fiscalYear = placed.getMonthValue() >= startMonth ? placed.getYear() : placed.getYear() - 1;
            String key = "FY:" + fiscalYear;
            long last = 0;
            for (String s : treeOf(sheetId)) {
                List<Long> found = jdbc.queryForList("SELECT last_n FROM claim_number_seq WHERE sheet_id = ? AND seq_key = ?",
                        Long.class, s, key);
                if (!found.isEmpty() && found.get(0) != null) last = Math.max(last, found.get(0));
            }
            long n = last + 1;
            if (jdbc.update("UPDATE claim_number_seq SET last_n = ? WHERE sheet_id = ? AND seq_key = ?", n, sheetId, key) == 0)
                jdbc.update("INSERT INTO claim_number_seq (sheet_id, seq_key, last_n) VALUES (?, ?, ?)", sheetId, key, n);
            number = "FY" + fiscalYear + "-" + n;
        } else {
            String key = period.isEmpty() ? "" : "P:" + period;
            String prefix = period.isEmpty() ? "X" : period;
            int updated = jdbc.update("UPDATE claim_number_seq SET last_n = last_n + 1 WHERE sheet_id = ? AND seq_key = ?",
                    sheetId, key);
            if (updated == 0)
                jdbc.update("INSERT INTO claim_number_seq (sheet_id, seq_key, last_n) VALUES (?, ?, 1)", sheetId, key);
            Long n = jdbc.queryForObject("SELECT last_n FROM claim_number_seq WHERE sheet_id = ? AND seq_key = ?",
                    Long.class, sheetId, key);
            number = prefix + "-" + Objects.requireNonNull(n);
        }
        jdbc.update("UPDATE claim SET number = ? WHERE id = ? AND sheet_id = ?", number, id, sheetId);
        return number;
    }

    /** Every sheet of the sheet's tree, the sheet included: up the parent links to the root, then
     *  the root and all its descendants. */
    private java.util.Set<String> treeOf(String sheetId) {
        java.util.Set<String> up = new java.util.HashSet<>();
        String root = sheetId;
        up.add(root);
        while (true) {
            List<String> found = jdbc.queryForList("SELECT parent_id FROM sheet WHERE id = ?", String.class, root);
            String parent = found.isEmpty() ? null : found.get(0);
            if (parent == null || !up.add(parent)) break;
            root = parent;
        }
        java.util.Set<String> tree = new java.util.LinkedHashSet<>();
        tree.add(root);
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            String at = queue.poll();
            for (String child : jdbc.queryForList("SELECT id FROM sheet WHERE parent_id = ?", String.class, at))
                if (tree.add(child)) queue.add(child);
        }
        tree.add(sheetId);
        return tree;
    }

    /** The person's claims, newest first. */
    public List<Claim> listOf(String sheetId, long personId) {
        return withLogs(sheetId, jdbc.query("SELECT " + COLUMNS + " FROM claim c WHERE c.sheet_id = ? AND c.person_id = ? ORDER BY c.list_seq DESC, c.id DESC",
                ROW, sheetId, personId));
    }

    /** Bind a claim to a figure (null: no rate applied), or unbind it when {@code stated} is false. */
    public void bind(String sheetId, long id, boolean stated, Long cents) {
        jdbc.update("UPDATE claim SET stated = ?, stated_cents = ?, stated_whole = ? WHERE id = ? AND sheet_id = ?",
                stated, stated ? cents : null, stated, id, sheetId);
    }

    /** True when the person has a SETTLED claim numbered {@code number} on the sheet. */
    public boolean settledOf(String sheetId, long personId, String number) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND number = ? AND status = 'SETTLED'", Integer.class, sheetId, personId, number);
        return n != null && n > 0;
    }

    /** What remains of the person's settled claim {@code number} in cents: its amount plus the (negative) amounts of the
     *  corrections made against it, VOID and DELETED ones and {@code exceptId} left out. */
    public long remainingOf(String sheetId, long personId, String number, Long exceptId) {
        Long target = jdbc.queryForObject("SELECT COALESCE(SUM(amount_cents), 0) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND number = ? AND status = 'SETTLED'", Long.class, sheetId, personId, number);
        Long made = jdbc.queryForObject("SELECT COALESCE(SUM(amount_cents), 0) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND corrects_number = ? AND status NOT IN ('VOID', 'DELETED') AND (CAST(? AS BIGINT) IS NULL OR id <> ?)",
                Long.class, sheetId, personId, number, exceptId, exceptId);
        return (target == null ? 0 : target) + (made == null ? 0 : made);
    }

    /** True when another claim on the sheet (not {@code exceptId}) carries {@code ref}, without regard to case. */
    public boolean refTaken(String sheetId, String ref, Long exceptId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND LOWER(ref) = LOWER(?)"
                + " AND (? IS NULL OR id <> ?)", Integer.class, sheetId, ref, exceptId, exceptId);
        return n != null && n > 0;
    }

    public boolean personOnSheet(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND id = ?",
                Integer.class, sheetId, personId);
        return n != null && n > 0;
    }

    /** The users watching the person on the sheet, in the order they started watching. */
    public List<String> watchers(String sheetId, long personId) {
        return jdbc.queryForList("SELECT user_name FROM person_watch WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                String.class, sheetId, personId);
    }

    /** The name of a person on the sheet. */
    public String personName(String sheetId, long personId) {
        return jdbc.queryForObject("SELECT name FROM person WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, personId);
    }

    /**
     * The terms in days for the person's claim dated {@code date}: the person's own terms in force
     * on that date (the latest recorded from a date on or before it, else those from the beginning of
     * time) when they have them, else the terms of their grade in force on that date: the grade's own terms in
     * force on that date when recorded, else the sheet's terms in force on it (14 before any).
     */
    public int termsFor(String sheetId, long personId, java.time.LocalDate date) {
        List<java.util.Map<String, Object>> dated = jdbc.queryForList("SELECT terms_days FROM person_terms_from"
                + " WHERE sheet_id = ? AND person_id = ? AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY",
                sheetId, personId, Date.valueOf(date));
        if (!dated.isEmpty()) {
            Object t = dated.get(0).get("TERMS_DAYS");
            if (t != null) return ((Number) t).intValue();
            return termsForGrade(sheetId, gradeOn(sheetId, personId, date), date);
        }
        List<Integer> mine = jdbc.queryForList("SELECT terms_days FROM person WHERE sheet_id = ? AND id = ?",
                Integer.class, sheetId, personId);
        if (!mine.isEmpty() && mine.get(0) != null) return mine.get(0);
        return termsForGrade(sheetId, gradeOn(sheetId, personId, date), date);
    }

    /** The person's grade in force on the date: the latest recorded on or before it, else their current grade. */
    public String gradeOn(String sheetId, long personId, java.time.LocalDate date) {
        List<String> grades = jdbc.queryForList("SELECT grade FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " AND (from_date IS NULL OR from_date <= ?) ORDER BY from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY",
                String.class, sheetId, personId, Date.valueOf(date));
        if (!grades.isEmpty()) return grades.get(0);
        List<String> current = jdbc.queryForList("SELECT grade FROM person WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, personId);
        return current.isEmpty() ? null : current.get(0);
    }

    /** The due-by a claim of the person dated {@code date} created now would be fixed with: the terms-th
     *  business day after its date, the terms being those in force on the sheet's today (see {@link #businessDaysAfter}). */
    public java.time.LocalDate dueByFor(String sheetId, long personId, java.time.LocalDate date) {
        return businessDaysAfter(sheetId, date, termsNow(sheetId, personId));
    }

    /** The day whose terms fix the due-by of a claim created now: the sheet's today. */
    public java.time.LocalDate termsDay(String sheetId) {
        java.time.LocalDate today = today(sheetId);
        return today == null ? java.time.LocalDate.now() : today;
    }

    /** The terms in days fixing the due-by of the person's claim created now: those in force on the
     *  sheet's today (the person's own, else those of the grade they have that day, else the sheet's). */
    public int termsNow(String sheetId, long personId) {
        return termsFor(sheetId, personId, termsDay(sheetId));
    }

    /** The {@code terms}-th business day after {@code date}: counting forward from the day after it,
     *  skipping every Saturday, Sunday and holiday on the sheet as its list now stands. Terms of 0
     *  leave the date itself. */
    public java.time.LocalDate businessDaysAfter(String sheetId, java.time.LocalDate date, int terms) {
        java.util.Set<java.time.LocalDate> holidays = new java.util.HashSet<>();
        jdbc.query("SELECT holiday_date FROM sheet_holiday WHERE sheet_id = ? AND holiday_date > ?",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> holidays.add(rs.getDate(1).toLocalDate()),
                sheetId, Date.valueOf(date));
        return BusinessDays.after(date, terms, holidays);
    }

    /** The terms in days of the grade in force on {@code date}: its own terms when recorded, else the
     *  sheet's terms in force on it (14 before any). */
    public int termsForGrade(String sheetId, String grade, java.time.LocalDate date) {
        List<Long> own = jdbc.queryForList("SELECT amount FROM setting_value WHERE sheet_id = ? AND setting_key = ?"
                + " AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY",
                Long.class, sheetId, "terms-" + grade, Date.valueOf(date));
        if (!own.isEmpty() && own.get(0) != null) return own.get(0).intValue();
        List<Long> sheet = jdbc.queryForList("SELECT amount FROM setting_value WHERE sheet_id = ? AND setting_key = 'terms'"
                + " AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY", Long.class, sheetId, Date.valueOf(date));
        return sheet.isEmpty() || sheet.get(0) == null ? 14 : sheet.get(0).intValue();
    }

    /**
     * A holiday was added on {@code holiday}: every claim on the sheet that is not SETTLED or VOID and
     * whose due-by is on or after it has its due-by worked out again from its date, with the terms it
     * was fixed with, over the sheet's holidays as they now stand (a due-by a steward set directly stays
     * as set). Returns how many due-bys moved.
     */
    public int refixDueBys(String sheetId, java.time.LocalDate holiday) {
        record Row(long id, java.time.LocalDate date, int terms, java.time.LocalDate dueBy) {
        }
        List<Row> rows = jdbc.query("SELECT id, claim_date, terms_days, due_by FROM claim WHERE sheet_id = ?"
                + " AND status NOT IN ('SETTLED', 'VOID') AND due_by_set = FALSE AND due_by >= ?",
                (rs, i) -> new Row(rs.getLong(1), rs.getDate(2).toLocalDate(), rs.getInt(3), rs.getDate(4).toLocalDate()),
                sheetId, Date.valueOf(holiday));
        int moved = 0;
        for (Row r : rows) {
            java.time.LocalDate due = businessDaysAfter(sheetId, r.date(), r.terms());
            if (due.equals(r.dueBy())) continue;
            moved += jdbc.update("UPDATE claim SET due_by = ? WHERE id = ? AND sheet_id = ?", Date.valueOf(due), r.id(), sheetId);
        }
        return moved;
    }

    /** Mark a claim as a late entry: added while its period was soft-closed. */
    public void markLateEntry(String sheetId, long id) {
        jdbc.update("UPDATE claim SET late_entry = TRUE WHERE sheet_id = ? AND id = ?", sheetId, id);
    }

    /** Add a claim, fixing its due-by: its date plus the terms for its person in force on the sheet's today. */
    public synchronized Claim add(String sheetId, long personId, ClaimInput in) {
        int terms = termsNow(sheetId, personId);
        java.time.LocalDate dueBy = businessDaysAfter(sheetId, in.date(), terms);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount_cents, claim_date, note, created_by, corrects_number, due_by, ref, tags, terms_days, list_seq)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, (SELECT COALESCE(MAX(o.list_seq), 0) + 1 FROM claim o WHERE o.sheet_id = ?))",
                    new String[] {"ID"});
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setLong(3, in.cents());
            ps.setDate(4, Date.valueOf(in.date()));
            ps.setString(5, in.note());
            ps.setString(6, in.user());
            ps.setObject(7, in.corrects());
            ps.setDate(8, Date.valueOf(dueBy));
            ps.setString(9, in.ref());
            ps.setString(10, in.tags());
            ps.setInt(11, terms);
            ps.setString(12, sheetId);
            return ps;
        }, keys);
        long id = Objects.requireNonNull(keys.getKey()).longValue();
        recordTags(sheetId, in.tags());
        return find(sheetId, id);
    }

    /** Update a DRAFT claim on the sheet; null when no such draft is on it. */
    public Claim update(String sheetId, long id, ClaimInput in) {
        int n = jdbc.update("UPDATE claim SET amount_cents = ?, claim_date = ?, note = ?, corrects_number = ?, ref = ?, tags = ?, locked_by = NULL, edited_by = ?"
                + " WHERE id = ? AND sheet_id = ? AND status = 'DRAFT' AND (locked_by IS NULL OR locked_by = ?)",
                in.cents(), Date.valueOf(in.date()), in.note(), in.corrects(), in.ref(), in.tags(), in.user(), id, sheetId, in.user());
        if (n == 1) recordTags(sheetId, in.tags());
        return n == 1 ? find(sheetId, id) : null;
    }

    /**
     * Move a claim at status {@code from} to another person, unbinding it from any statement and
     * listing it as their newest claim; false when it is no longer at {@code from} or with {@code fromPerson}.
     */
    public synchronized boolean reassign(String sheetId, long id, long fromPerson, String from, long toPerson) {
        return jdbc.update("UPDATE claim SET person_id = ?, stated = FALSE, stated_cents = NULL, stated_whole = FALSE,"
                + " list_seq = (SELECT COALESCE(MAX(o.list_seq), 0) + 1 FROM claim o WHERE o.sheet_id = ?)"
                + " WHERE id = ? AND sheet_id = ? AND person_id = ? AND status = ?",
                toPerson, sheetId, id, sheetId, fromPerson, from) == 1;
    }

    /**
     * Shrink an OPEN claim still of {@code fromCents} to {@code toCents}, unbinding it from any
     * statement; false when it is no longer OPEN or no longer of that amount.
     */
    public boolean shrink(String sheetId, long id, long fromCents, long toCents) {
        return jdbc.update("UPDATE claim SET amount_cents = ?, stated = FALSE, stated_cents = NULL, stated_whole = FALSE"
                + " WHERE id = ? AND sheet_id = ? AND status = 'OPEN' AND amount_cents = ?",
                toCents, id, sheetId, fromCents) == 1;
    }

    /**
     * Add the OPEN claim split off {@code original}: {@code cents}, the original's person, date and
     * note, opened by {@code user}, its due-by fixed now from the terms in force on the sheet's today, listed
     * as the newest claim, carrying the original's tags, recording the original's number as split-from and, as a split is judged by
     * the original alone, a late entry when the original is one.
     */
    public synchronized Claim addSplit(String sheetId, Claim original, long cents, String user) {
        java.time.LocalDate date = java.time.LocalDate.parse(original.date());
        int terms = termsNow(sheetId, original.personId());
        java.time.LocalDate dueBy = businessDaysAfter(sheetId, date, terms);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount_cents, claim_date, note, created_by, status, opened_by, due_by, split_from, late_entry, tags, terms_days, list_seq)"
                            + " VALUES (?, ?, ?, ?, ?, ?, 'OPEN', ?, ?, ?, ?, ?, ?, (SELECT COALESCE(MAX(o.list_seq), 0) + 1 FROM claim o WHERE o.sheet_id = ?))",
                    new String[] {"ID"});
            ps.setString(1, sheetId);
            ps.setLong(2, original.personId());
            ps.setLong(3, cents);
            ps.setDate(4, Date.valueOf(date));
            ps.setString(5, original.note());
            ps.setString(6, user);
            ps.setString(7, user);
            ps.setDate(8, Date.valueOf(dueBy));
            ps.setString(9, original.number());
            ps.setBoolean(10, original.lateEntry());
            ps.setString(11, original.tags().isEmpty() ? null : String.join(",", original.tags()));
            ps.setInt(12, terms);
            ps.setString(13, sheetId);
            return ps;
        }, keys);
        long id = Objects.requireNonNull(keys.getKey()).longValue();
        return find(sheetId, id);
    }

    /** Every tag ever used on the sheet, sorted. */
    public List<String> tags(String sheetId) {
        return jdbc.queryForList("SELECT tag FROM sheet_tag WHERE sheet_id = ? ORDER BY tag", String.class, sheetId);
    }

    /** Remember each of {@code tags} (stored form, "a,b"; null for none) as used on the sheet. */
    private void recordTags(String sheetId, String tags) {
        for (String t : Claim.tagList(tags))
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, t);
    }

    /** Lock a DRAFT claim's editor for {@code user}; false when it is no longer a draft or another user holds it. */
    public boolean lock(String sheetId, long id, String user) {
        return jdbc.update("UPDATE claim SET locked_by = ? WHERE id = ? AND sheet_id = ? AND status = 'DRAFT'"
                + " AND (locked_by IS NULL OR locked_by = ?)", user, id, sheetId, user) == 1;
    }

    /** Release the claim's editor lock when {@code user} holds it. */
    public void unlock(String sheetId, long id, String user) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE id = ? AND sheet_id = ? AND locked_by = ?", id, sheetId, user);
    }

    /** Release every editor lock on the sheet (its today changed). */
    public void unlockAll(String sheetId) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND locked_by IS NOT NULL", sheetId);
    }
}
