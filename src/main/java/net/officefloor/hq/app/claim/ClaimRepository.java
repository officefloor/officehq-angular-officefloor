package net.officefloor.hq.app.claim;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Stores the claims on each sheet. */
@Repository
public class ClaimRepository {

    private static final String COLUMNS = "id, sheet_id, person_id, amount_cents, claim_date, note, status, claim_label, settled_due_cents, opened_by, stated, stated_due_cents, corrects_label, due_by, deferred_until, proofs, split_from, late_entry, reminded_on, ref, tags, added_mark, waived, held";

    private final JdbcTemplate jdbc;

    public ClaimRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Claim map(ResultSet rs, int i) throws SQLException {
        return new Claim(rs.getLong("id"), rs.getString("sheet_id"), rs.getLong("person_id"),
                rs.getLong("amount_cents"), rs.getDate("claim_date").toLocalDate(), rs.getString("note"),
                ClaimStatus.valueOf(rs.getString("status")), rs.getString("claim_label"),
                rs.getObject("settled_due_cents", Long.class),
                rs.getString("opened_by"), rs.getBoolean("stated"), rs.getObject("stated_due_cents", Long.class),
                rs.getString("corrects_label"), rs.getDate("due_by").toLocalDate(),
                rs.getDate("deferred_until") == null ? null : rs.getDate("deferred_until").toLocalDate(), rs.getInt("proofs"),
                rs.getString("split_from"), rs.getBoolean("late_entry"),
                rs.getDate("reminded_on") == null ? null : rs.getDate("reminded_on").toLocalDate(), rs.getString("ref"), rs.getString("tags"),
                rs.getObject("added_mark", Long.class), rs.getBoolean("waived"), rs.getBoolean("held"));
    }

    /** The sheet's claims, newest first. */
    public List<Claim> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? ORDER BY list_order DESC, id DESC",
                ClaimRepository::map, sheetId);
    }

    /** The claim with this id on this sheet, or null. */
    public Claim find(String sheetId, long id) {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND id = ?",
                ClaimRepository::map, sheetId, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Adds a claim to a person on the sheet as a new entry, due by {@code dueBy}: a late entry when its due-by
     * falls inside one of the sheet's soft-closed periods.
     */
    public Claim insertEntry(String sheetId, long personId, long amountCents, LocalDate date, String note,
            String corrects, LocalDate dueBy, int terms) {
        Integer soft = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND closed AND soft"
                + " AND from_date <= ? AND to_date >= ?", Integer.class, sheetId, Date.valueOf(dueBy), Date.valueOf(dueBy));
        return insert(sheetId, personId, amountCents, date, note, corrects, dueBy, soft != null && soft > 0, terms);
    }

    /**
     * Adds a claim to a person on the sheet, due by {@code dueBy} (fixed now with {@code terms} business days, kept
     * so a later holiday can re-fix it), a late entry or not as given.
     */
    public Claim insert(String sheetId, long personId, long amountCents, LocalDate date, String note, String corrects,
            LocalDate dueBy, boolean lateEntry, int terms) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount_cents, claim_date, note, corrects_label, due_by, late_entry, terms)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[] {"id"});
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setLong(3, amountCents);
            ps.setDate(4, Date.valueOf(date));
            ps.setString(5, note);
            ps.setString(6, corrects);
            ps.setDate(7, Date.valueOf(dueBy));
            ps.setBoolean(8, lateEntry);
            ps.setInt(9, terms);
            return ps;
        }, keys);
        bumpListOrder(sheetId, keys.getKey().longValue());
        return new Claim(keys.getKey().longValue(), sheetId, personId, amountCents, date, note, ClaimStatus.DRAFT, null, null, null, false, null, corrects, dueBy, null, 0, null, lateEntry, null, null, null);
    }

    /** Sets a claim's external reference (null for none). */
    public Claim setRef(Claim c, String ref) {
        jdbc.update("UPDATE claim SET ref = ? WHERE id = ?", ref, c.id());
        return new Claim(c.id(), c.sheetId(), c.personId(), c.amountCents(), c.date(), c.note(), c.status(), c.number(),
                c.settledDueCents(), c.openedBy(), c.stated(), c.statedDueCents(), c.corrects(), c.dueBy(),
                c.deferredUntil(), c.proofs(), c.splitFrom(), c.lateEntry(), c.remindedOn(), ref, c.tags(), c.mark(), c.waived(), c.held());
    }

    /** Sets a claim's tags (null for none), noting each as used on its sheet. */
    public Claim setTags(Claim c, String tags) {
        jdbc.update("UPDATE claim SET tags = ? WHERE id = ?", tags, c.id());
        noteTags(c.sheetId(), tags);
        return c.withTags(tags);
    }

    /** Notes each of the tags (comma separated; null for none) as used on the sheet. */
    public void noteTags(String sheetId, String tags) {
        if (tags == null) return;
        for (String t : tags.split(",")) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, t);
        }
    }

    /** Every tag ever given to a claim or a person on the sheet, sorted. */
    public List<String> usedTags(String sheetId) {
        return jdbc.queryForList("SELECT tag FROM sheet_tag WHERE sheet_id = ? ORDER BY tag", String.class, sheetId);
    }

    /** Whether a claim on the sheet other than {@code exceptId} (null: any) carries this reference, ignoring case. */
    public boolean refUsed(String sheetId, String ref, Long exceptId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND LOWER(ref) = LOWER(?)"
                + " AND id <> ?", Integer.class, sheetId, ref, exceptId == null ? -1L : exceptId);
        return n != null && n > 0;
    }

    /** Changes a claim's amount, date, note, the number it corrects, its reference and its tags (noted as used on its sheet). */
    public void update(Claim c) {
        jdbc.update("UPDATE claim SET amount_cents = ?, claim_date = ?, note = ?, corrects_label = ?, ref = ?, tags = ? WHERE id = ?",
                c.amountCents(), Date.valueOf(c.date()), c.note(), c.corrects(), c.ref(), c.tags(), c.id());
        noteTags(c.sheetId(), c.tags());
    }

    /** Moves a claim from one status to another; false (and nothing changed) when it is no longer in the first. */
    public boolean changeStatus(long id, ClaimStatus from, ClaimStatus to) {
        return jdbc.update("UPDATE claim SET status = ? WHERE id = ? AND status = ?", to.name(), id, from.name()) == 1;
    }

    /**
     * Gives the claim the next number of the sequence its sheet's tree shares: one more than the last number given
     * on any sheet of {@code tree} (the sheet's whole tree, itself included). Every sheet row of the tree is locked
     * (in id order) until the transaction ends, so claims opened at the same moment anywhere in the tree get
     * distinct numbers with no gaps; the sheet keeps the number as its last.
     */
    public String assignNextNumber(String sheetId, List<String> tree, long id) {
        long last = 0;
        for (String s : tree) {
            for (Long n : jdbc.queryForList("SELECT last_claim_number FROM sheet WHERE id = ? FOR UPDATE", Long.class, s)) {
                last = Math.max(last, n);
            }
        }
        long number = last + 1;
        jdbc.update("UPDATE sheet SET last_claim_number = ? WHERE id = ?", number, sheetId);
        String label = String.valueOf(number);
        jdbc.update("UPDATE claim SET claim_number = ?, claim_label = ? WHERE id = ?", number, label, id);
        return label;
    }

    /**
     * Gives the claim the next number of the fiscal year {@code fy}'s sequence its sheet's tree shares, shown as
     * {@code FY<fy>-<n>} counting from 1 within that fiscal year: one more than the last number that fiscal year
     * gave on any sheet of {@code tree}. Every sheet row of the tree is locked (in id order) first, so claims
     * opened at the same moment anywhere in the tree get distinct numbers with no gaps; the sheet keeps the
     * number as its last for that fiscal year.
     */
    public String assignNextFiscalNumber(String sheetId, List<String> tree, long id, int fy) {
        String seqKey = "FY" + fy;
        long last = 0;
        for (String s : tree) {
            jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", s);
        }
        for (String s : tree) {
            for (Long n : jdbc.queryForList(
                    "SELECT last_number FROM claim_number_sequence WHERE sheet_id = ? AND seq_key = ?",
                    Long.class, s, seqKey)) {
                last = Math.max(last, n);
            }
        }
        long next = last + 1;
        jdbc.update("MERGE INTO claim_number_sequence (sheet_id, seq_key, last_number) KEY (sheet_id, seq_key)"
                + " VALUES (?, ?, ?)", sheetId, seqKey, next);
        String label = seqKey + "-" + next;
        jdbc.update("UPDATE claim SET claim_label = ? WHERE id = ?", label, id);
        return label;
    }

    /**
     * Gives the claim the next number of a sequence of its own within the sheet ({@code seqKey}), shown as
     * {@code <prefix>-<n>} counting from 1. The sheet's row is locked first, so claims opened at the same
     * moment get distinct numbers with no gaps; the sheet-wide sequence is left as it was.
     */
    public String assignNextNumberIn(String sheetId, long id, String seqKey, String prefix) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        List<Long> last = jdbc.queryForList(
                "SELECT last_number FROM claim_number_sequence WHERE sheet_id = ? AND seq_key = ?",
                Long.class, sheetId, seqKey);
        long next = (last.isEmpty() ? 0 : last.get(0)) + 1;
        jdbc.update("MERGE INTO claim_number_sequence (sheet_id, seq_key, last_number) KEY (sheet_id, seq_key)"
                + " VALUES (?, ?, ?)", sheetId, seqKey, next);
        String label = prefix + "-" + next;
        jdbc.update("UPDATE claim SET claim_label = ? WHERE id = ?", label, id);
        return label;
    }

    /**
     * Moves a claim (still in the status and on the date it was) to another date, leaving its due-by and any
     * statement binding as they are; false (and nothing changed) when it changed meanwhile.
     */
    public boolean redate(Claim claim, LocalDate date) {
        return jdbc.update("UPDATE claim SET claim_date = ? WHERE id = ? AND status = ? AND claim_date = ?",
                Date.valueOf(date), claim.id(), claim.status().name(), Date.valueOf(claim.date())) == 1;
    }

    /**
     * Re-fixes the due-by of every claim on the sheet that is not SETTLED or VOID and is due by {@code from} or
     * later: the {@code terms}-th business day (the terms it was fixed with) after its date, over {@code holidays}.
     * Gives back how many due-bys moved.
     */
    public int refixDueBys(String sheetId, LocalDate from, java.util.Set<LocalDate> holidays) {
        record Due(long id, LocalDate date, LocalDate dueBy, int terms) {}
        List<Due> due = jdbc.query("SELECT id, claim_date, due_by, terms FROM claim WHERE sheet_id = ?"
                + " AND status NOT IN ('SETTLED', 'VOID', 'DELETED') AND NOT due_by_set AND due_by >= ?",
                (rs, i) -> new Due(rs.getLong(1), rs.getDate(2).toLocalDate(), rs.getDate(3).toLocalDate(),
                        rs.getInt(4)), sheetId, Date.valueOf(from));
        int moved = 0;
        for (Due d : due) {
            LocalDate next = net.officefloor.hq.app.holiday.HolidayRepository.businessDaysAfter(d.date(), d.terms(),
                    holidays);
            if (next.equals(d.dueBy())) continue;
            jdbc.update("UPDATE claim SET due_by = ? WHERE id = ?", Date.valueOf(next), d.id());
            moved++;
        }
        return moved;
    }

    /** Fixes the due a claim had when it was settled (null to keep it live). */
    public void setSettledDue(long id, Long dueCents) {
        jdbc.update("UPDATE claim SET settled_due_cents = ? WHERE id = ?", dueCents, id);
    }

    /** Defers a claim until a date. */
    public void setDeferredUntil(long id, LocalDate until) {
        jdbc.update("UPDATE claim SET deferred_until = ? WHERE id = ?", Date.valueOf(until), id);
    }

    /** Holds (true) or releases (false) a claim. */
    public void setHeld(long id, boolean held) {
        jdbc.update("UPDATE claim SET held = ? WHERE id = ?", held, id);
    }

    /**
     * Sets a claim's due-by directly (a steward's override), so long as it is still in the status and due by the
     * date it was; from then on a holiday added does not move it. False (and nothing changed) when it changed meanwhile.
     */
    public boolean setDueBy(Claim claim, LocalDate dueBy) {
        return jdbc.update("UPDATE claim SET due_by = ?, due_by_set = TRUE WHERE id = ? AND status = ? AND due_by = ?",
                Date.valueOf(dueBy), claim.id(), claim.status().name(), Date.valueOf(claim.dueBy())) == 1;
    }

    /** Waives a claim's late charge. */
    public void setWaived(long id) {
        jdbc.update("UPDATE claim SET waived = TRUE WHERE id = ?", id);
    }

    /** Marks the claim escalated, unless it already was: true when this call marked it (once per claim ever). */
    public boolean markEscalated(long id) {
        return jdbc.update("UPDATE claim SET escalated = TRUE WHERE id = ? AND escalated = FALSE", id) > 0;
    }

    /** Records the sheet-today a claim was reminded on. */
    /** Assigns the claim's review to a user. */
    public void setReviewAssigned(long id, String user) {
        jdbc.update("UPDATE claim SET review_assigned = ? WHERE id = ?", user, id);
    }

    /** The user the claim's review is assigned to; null when none. */
    public String reviewAssigned(String sheetId, long id) {
        List<String> found = jdbc.queryForList("SELECT review_assigned FROM claim WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The users the sheet's claims' reviews are assigned to, by claim id (claims with none left out). */
    public Map<Long, String> reviewAssignedBySheet(String sheetId) {
        Map<Long, String> out = new HashMap<>();
        jdbc.query("SELECT id, review_assigned FROM claim WHERE sheet_id = ? AND review_assigned IS NOT NULL",
                (ResultSet rs) -> {
                    out.put(rs.getLong(1), rs.getString(2));
                }, sheetId);
        return out;
    }

    public void setRemindedOn(long id, LocalDate on) {
        jdbc.update("UPDATE claim SET reminded_on = ? WHERE id = ?", Date.valueOf(on), id);
    }

    /** Raises a claim's proofs count by one; gives back the count it now has. */
    public int addProof(long id) {
        return addProof(id, "receipt");
    }

    /** Raises a claim's proofs count by one proof of a kind (receipt or photo); gives back the count it now has. */
    public int addProof(long id, String kind) {
        if ("photo".equals(kind)) {
            jdbc.update("UPDATE claim SET proofs = proofs + 1, proofs_photo = proofs_photo + 1 WHERE id = ?", id);
        } else {
            jdbc.update("UPDATE claim SET proofs = proofs + 1 WHERE id = ?", id);
        }
        return jdbc.queryForObject("SELECT proofs FROM claim WHERE id = ?", Integer.class, id);
    }

    /** How many of a claim's proofs are photos (the rest are receipts). */
    public int photoProofs(long id) {
        List<Integer> found = jdbc.query("SELECT proofs_photo FROM claim WHERE id = ?",
                (rs, i) -> rs.getInt(1), id);
        return found.isEmpty() ? 0 : found.get(0);
    }

    /** How many of each claim's proofs on the sheet are photos, by claim id (a claim with none is left out). */
    public Map<Long, Integer> photoProofsBySheet(String sheetId) {
        Map<Long, Integer> out = new HashMap<>();
        jdbc.query("SELECT id, proofs_photo FROM claim WHERE sheet_id = ? AND proofs_photo > 0",
                (ResultSet rs) -> {
                    out.put(rs.getLong(1), rs.getInt(2));
                }, sheetId);
        return out;
    }

    /** Records the user who opened a claim. */
    public void setOpenedBy(long id, String user) {
        jdbc.update("UPDATE claim SET opened_by = ? WHERE id = ?", user, id);
    }

    /** Records the user who last edited a claim. */
    public void setEditedBy(long id, String user) {
        jdbc.update("UPDATE claim SET edited_by = ? WHERE id = ?", user, id);
    }

    /** The user who last edited a claim, or null when it has never been edited. */
    public String editedBy(long id) {
        List<String> found = jdbc.queryForList("SELECT edited_by FROM claim WHERE id = ?", String.class, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The claim on the sheet with this number, or null. */
    public Claim findByNumber(String sheetId, String number) {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND claim_label = ?",
                ClaimRepository::map, sheetId, number);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The person's claims on the sheet, newest first. */
    public List<Claim> listForPerson(String sheetId, long personId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY list_order DESC, id DESC",
                ClaimRepository::map, sheetId, personId);
    }

    /**
     * Takes {@code partCents} off an OPEN claim (still at the amount it was), unbinding it from any statement
     * figure; false (and nothing changed) when it changed meanwhile.
     */
    public boolean splitOff(Claim claim, long partCents) {
        return jdbc.update("UPDATE claim SET amount_cents = amount_cents - ?, stated = FALSE, stated_due_cents = NULL"
                + " WHERE id = ? AND status = ? AND amount_cents = ?",
                partCents, claim.id(), ClaimStatus.OPEN.name(), claim.amountCents()) == 1;
    }

    /** Records the number of the claim a claim was split from. */
    public void setSplitFrom(long id, String number) {
        jdbc.update("UPDATE claim SET split_from = ? WHERE id = ?", number, id);
    }

    /** Binds a claim to the figure it has at a statement (null: none), or unbinds it (stated false). */
    public void setStated(long id, boolean stated, Long dueCents) {
        jdbc.update("UPDATE claim SET stated = ?, stated_due_cents = ? WHERE id = ?", stated, stated ? dueCents : null, id);
    }

    /** Gives the claim the sheet's next list order, so it is listed first (newest). */
    private void bumpListOrder(String sheetId, long id) {
        jdbc.update("UPDATE claim SET list_order = (SELECT COALESCE(MAX(c.list_order), 0) + 1 FROM claim c"
                + " WHERE c.sheet_id = ?) WHERE id = ?", sheetId, id);
    }

    /**
     * Moves a claim to another person, unbinding it from any statement figure and listing it as that
     * person's newest claim; false (and nothing changed) when it is no longer in the status it was.
     */
    public boolean reassign(Claim claim, long personId) {
        if (jdbc.update("UPDATE claim SET person_id = ?, stated = FALSE, stated_due_cents = NULL"
                + " WHERE id = ? AND status = ? AND person_id = ?",
                personId, claim.id(), claim.status().name(), claim.personId()) != 1) {
            return false;
        }
        bumpListOrder(claim.sheetId(), claim.id());
        return true;
    }

    /**
     * Moves all of a person's claims to another person, in the order they were added, keeping their numbers and
     * dates, unbinding each from any statement figure and listing each as that person's newest claim.
     */
    public void moveAll(String sheetId, long fromId, long toId) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                Long.class, sheetId, fromId);
        for (Long id : ids) {
            jdbc.update("UPDATE claim SET person_id = ? WHERE id = ?", toId, id);
            bumpListOrder(sheetId, id);
        }
    }

    /** Keeps the reason a claim was voided with. */
    public void setVoidReason(long id, String reason) {
        jdbc.update("UPDATE claim SET void_reason = ? WHERE id = ?", reason, id);
    }

    /** The reason each claim on the sheet voided with one was voided with, by claim id. */
    public Map<Long, String> voidReasons(String sheetId) {
        Map<Long, String> reasons = new HashMap<>();
        jdbc.query("SELECT id, void_reason FROM claim WHERE sheet_id = ? AND void_reason IS NOT NULL",
                rs -> {
                    reasons.put(rs.getLong(1), rs.getString(2));
                }, sheetId);
        return reasons;
    }

    /** The reason the claim was voided with, or null when none. */
    public String voidReason(String sheetId, long id) {
        List<String> found = jdbc.queryForList("SELECT void_reason FROM claim WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The number the sheet's next bulk-settle batch takes: one more than the last, 1 when there has been none. */
    public int nextSettleBatch(String sheetId) {
        return lastSettleBatch(sheetId) + 1;
    }

    /**
     * The number of the sheet's last bulk-settle batch, 0 when there has been none: kept on the sheet, so it stands
     * even once the claims it settled have left the sheet.
     */
    public int lastSettleBatch(String sheetId) {
        Integer claimed = jdbc.queryForObject("SELECT MAX(settle_batch) FROM claim WHERE sheet_id = ?", Integer.class,
                sheetId);
        List<Integer> kept = jdbc.queryForList("SELECT last_settle_batch FROM sheet WHERE id = ?", Integer.class,
                sheetId);
        Integer onSheet = kept.isEmpty() ? null : kept.get(0);
        return Math.max(claimed == null ? 0 : claimed, onSheet == null ? 0 : onSheet);
    }

    /** Records the bulk-settle batch that settled the claim, and keeps it on the sheet as its last batch. */
    public void setSettleBatch(String sheetId, long id, int batch) {
        jdbc.update("UPDATE claim SET settle_batch = ? WHERE sheet_id = ? AND id = ?", batch, sheetId, id);
        jdbc.update("UPDATE sheet SET last_settle_batch = ? WHERE id = ?"
                + " AND (last_settle_batch IS NULL OR last_settle_batch < ?)", batch, sheetId, batch);
    }

    /** The bulk-settle batch of each claim on the sheet that has one, by claim id. */
    public Map<Long, Integer> settleBatches(String sheetId) {
        Map<Long, Integer> batches = new HashMap<>();
        jdbc.query("SELECT id, settle_batch FROM claim WHERE sheet_id = ? AND settle_batch IS NOT NULL",
                rs -> {
                    batches.put(rs.getLong(1), rs.getInt(2));
                }, sheetId);
        return batches;
    }

    /**
     * Moves all of a person's claims to another sheet, listed there in the order they were added, keeping their
     * status, dates, notes, tags, settled figures, logs and comments, each unbound from any statement figure and
     * losing its reference and bulk-settle batch. Each claim that had a number is numbered afresh on the other
     * sheet by {@code numberer}, in the order they were opened (the sheet's today when each was first opened, then
     * the order they were added).
     */
    public void transferAll(String fromSheetId, String toSheetId, long personId,
            java.util.function.Function<Claim, String> numberer) {
        record Moving(long id, boolean numbered, LocalDate openedOn, String tags) {}
        List<Moving> moving = jdbc.query("SELECT c.id, c.claim_label, c.claim_date, c.tags,"
                + " (SELECT MIN(l.on_date) FROM claim_log l WHERE l.sheet_id = c.sheet_id AND l.claim_id = c.id"
                + " AND l.status = 'OPEN') AS opened_on"
                + " FROM claim c WHERE c.sheet_id = ? AND c.person_id = ? ORDER BY c.list_order, c.id",
                (rs, i) -> new Moving(rs.getLong("id"), rs.getString("claim_label") != null,
                        rs.getDate("opened_on") != null ? rs.getDate("opened_on").toLocalDate()
                                : rs.getDate("claim_date").toLocalDate(), rs.getString("tags")),
                fromSheetId, personId);
        for (Moving m : moving) {
            jdbc.update("UPDATE claim SET sheet_id = ?, ref = NULL,"
                    + " settle_batch = NULL, claim_number = NULL, claim_label = NULL WHERE id = ?", toSheetId, m.id());
            jdbc.update("UPDATE claim_log SET sheet_id = ? WHERE sheet_id = ? AND claim_id = ?", toSheetId, fromSheetId, m.id());
            jdbc.update("UPDATE claim_comment SET sheet_id = ? WHERE sheet_id = ? AND claim_id = ?", toSheetId, fromSheetId, m.id());
            jdbc.update("UPDATE claim_lock SET sheet_id = ? WHERE claim_id = ?", toSheetId, m.id());
            bumpListOrder(toSheetId, m.id());
            noteTags(toSheetId, m.tags());
        }
        moving.stream().filter(Moving::numbered)
                .sorted(java.util.Comparator.comparing(Moving::openedOn).thenComparingLong(Moving::id))
                .forEach(m -> numberer.apply(find(toSheetId, m.id())));
    }
}
