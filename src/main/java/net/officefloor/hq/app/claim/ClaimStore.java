package net.officefloor.hq.app.claim;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;

/** The stored claims, kept per sheet, each belonging to a person on that sheet; listed newest first. */
@Service
public class ClaimStore {

    static final String NO_PERSON = "No such person on this sheet.";
    static final String NO_CLAIM = "No such claim on this sheet.";

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;
    private final SettingsStore settings;
    private final net.officefloor.hq.app.holiday.HolidayStore holidays;
    private final net.officefloor.hq.app.rate.RateStore rates;

    public ClaimStore(JdbcTemplate jdbc, SheetStore sheets, SettingsStore settings,
            net.officefloor.hq.app.holiday.HolidayStore holidays, net.officefloor.hq.app.rate.RateStore rates) {
        this.jdbc = jdbc;
        this.rates = rates;
        this.sheets = sheets;
        this.settings = settings;
        this.holidays = holidays;
    }

    public List<Claim> list(String sheetId) {
        return withLogs(sheetId, jdbc.query(
                "SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? ORDER BY listed DESC, id DESC", ClaimStore::row, sheetId));
    }

    private static final String COLUMNS = "id, person_id, amount, claim_date, note, status, number, settled_due, opened_by, stated, stated_due, corrects, listed, due_by, deferred_until, proofs, split_from, late_entry, reminded_on, ext_ref, tags, settle_batch, added_seq, waived, proof_photos, held, review_assignee";

    private static Claim row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new Claim(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3).setScale(2).toPlainString(),
                rs.getDate(4).toLocalDate().toString(), rs.getString(5), rs.getString(6), rs.getString(7),
                due(rs.getBigDecimal(8)), rs.getString(9), rs.getBoolean(10),
                due(rs.getBigDecimal(11)), rs.getString(12), rs.getLong(13),
                rs.getDate(14).toLocalDate().toString(),
                rs.getDate(15) == null ? null : rs.getDate(15).toLocalDate().toString(), rs.getInt(16), rs.getString(17), List.of(), rs.getBoolean(18),
                rs.getDate(19) == null ? null : rs.getDate(19).toLocalDate().toString(), rs.getString(20), rs.getString(21), List.of(),
                (Integer) rs.getObject(22, Integer.class), rs.getLong(23)).withWaived(rs.getBoolean(24)).withProofPhotos(rs.getInt(25)).withHeld(rs.getBoolean(26)).withReviewAssignee(rs.getString(27));
    }

    /** The claims with their status logs attached (read in one query for the sheet). */
    private List<Claim> withLogs(String sheetId, List<Claim> claims) {
        if (claims.isEmpty()) {
            return claims;
        }
        java.util.Map<Long, List<String>> logs = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, status, by_user, log_date, due FROM claim_log WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    logs.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(rs.getString(2) + " by " + rs.getString(3) + " on "
                                    + rs.getDate(4).toLocalDate() + " due=" + rs.getString(5));
                }, sheetId);
        java.util.Map<Long, List<String>> comments = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, by_user, comment_date, text FROM claim_comment WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    comments.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(rs.getString(2) + " on " + rs.getDate(3).toLocalDate() + ": " + rs.getString(4));
                }, sheetId);
        java.util.Map<Long, List<String>> lines = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, label, qty, unit FROM claim_line WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    lines.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(rs.getString(2) + " " + rs.getInt(3) + " x " + rs.getBigDecimal(4).setScale(2).toPlainString());
                }, sheetId);
        java.util.Map<Long, List<ClaimShare>> shares = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, person_id, share FROM claim_share WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    shares.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(new ClaimShare(rs.getLong(2), rs.getBigDecimal(3).setScale(2).toPlainString()));
                }, sheetId);
        return claims.stream().map(c -> c.withLog(List.copyOf(logs.getOrDefault(c.id(), List.of())))
                .withShares(List.copyOf(shares.getOrDefault(c.id(), List.of())))
                .withComments(List.copyOf(comments.getOrDefault(c.id(), List.of())))
                .withLines(List.copyOf(lines.getOrDefault(c.id(), List.of())))).toList();
    }

    private Claim withLog(String sheetId, Claim claim) {
        return withLogs(sheetId, List.of(claim)).get(0);
    }

    /** Write a line of the claim's status log: its status now, by whom, on the sheet's today, at its due now. */
    private void log(String sheetId, Claim claim, String user) {
        java.math.BigDecimal due = shown(sheetId, claim);
        jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, log_date, due) VALUES (?, ?, ?, ?, ?, ?)",
                sheetId, claim.id(), claim.status(), user, Date.valueOf(sheets.today(sheetId)),
                due == null ? "n/a" : due.setScale(2).toPlainString());
    }

    /**
     * Move a claim on the sheet to the transition's status; refused (nothing written) when there is no
     * such claim or its status does not allow the change.
     */
    /** A status change: the claim as it was and as it is now, and the change made (its event names it). */
    public record Changed(Claim before, Claim after, ClaimStatus.Transition made) {
    }

    public Changed changeStatus(String sheetId, long id, ClaimStatus.Transition transition, String user)
            throws InvalidSheetRequestException {
        return changeStatus(sheetId, id, transition, user, false);
    }

    /**
     * Refuse (throwing exactly as {@link #changeStatus} would) when the claim cannot be moved by the
     * transition; writes nothing. Returns the change that would be made (PENDING for a clerk above the limit).
     */
    public ClaimStatus.Transition checkStatus(String sheetId, long id, ClaimStatus.Transition transition, String user)
            throws InvalidSheetRequestException {
        return changeStatus(sheetId, id, transition, user, true).made();
    }

    /**
     * Settle the claim just split off another by a part-settle: exactly as a settle (PENDING for a clerk above
     * the clerk limit), except that the four-eyes rules and the proof rule were judged on the original claim.
     */
    public Changed settleSplitOff(String sheetId, long id, String user) throws InvalidSheetRequestException {
        return changeStatus(sheetId, id, ClaimStatus.transition("settle"), user, false, true);
    }

    private Changed changeStatus(String sheetId, long id, ClaimStatus.Transition transition, String user,
            boolean checkOnly) throws InvalidSheetRequestException {
        return changeStatus(sheetId, id, transition, user, checkOnly, false);
    }

    /** The due a claim showed as of a date (null: it had none), frozen by a settle as of that date. */
    public record AsOfDue(java.math.BigDecimal due) {
    }

    /**
     * Settle the claim (or send it to PENDING, as any settle) freezing the due it showed as of a date instead
     * of the due it shows now; every other rule is judged exactly as for a settle.
     */
    public Changed settleAsOf(String sheetId, long id, String user, AsOfDue asOf) throws InvalidSheetRequestException {
        return changeStatus(sheetId, id, ClaimStatus.transition("settle"), user, false, false, asOf);
    }

    /** Whether the user is the approver of the person (who may approve or reject their PENDING claims). */
    private boolean isApprover(String sheetId, long personId, String user) {
        List<String> found = jdbc.query("SELECT approver FROM person WHERE sheet_id = ? AND id = ?",
                (rs, i) -> rs.getString(1), sheetId, personId);
        return !found.isEmpty() && found.get(0) != null && found.get(0).equals(user);
    }

    private Changed changeStatus(String sheetId, long id, ClaimStatus.Transition transition, String user,
            boolean checkOnly, boolean judgedOnOriginal) throws InvalidSheetRequestException {
        return changeStatus(sheetId, id, transition, user, checkOnly, judgedOnOriginal, null);
    }

    private Changed changeStatus(String sheetId, long id, ClaimStatus.Transition transition, String user,
            boolean checkOnly, boolean judgedOnOriginal, AsOfDue asOf) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        if (!transition.from().contains(claim.status())) {
            throw new InvalidSheetRequestException(transition.refusal());
        }
        boolean approving = ClaimStatus.PENDING.equals(claim.status()) && ClaimStatus.SETTLED.equals(transition.to());
        boolean rejecting = ClaimStatus.PENDING.equals(claim.status()) && ClaimStatus.OPEN.equals(transition.to());
        boolean reviewing = ClaimStatus.REVIEW.equals(claim.status()) && ClaimStatus.OPEN.equals(transition.to());
        // open, settle and void follow the permission matrix; approving, rejecting and reviewing stay with stewards
        String permitted = approving || rejecting || reviewing ? null
                : ClaimStatus.OPEN.equals(transition.to()) ? "open"
                : ClaimStatus.SETTLED.equals(transition.to()) ? "settle"
                : ClaimStatus.VOID.equals(transition.to()) ? "void" : null;
        if (permitted != null && !settings.allowed(sheetId, user, permitted)) {
            throw new InvalidSheetRequestException("Your role (" + settings.role(sheetId, user) + ") may not "
                    + permitted + " a claim.");
        }
        if ((approving || rejecting) && !SettingsStore.STEWARD.equals(settings.role(sheetId, user))
                && !isApprover(sheetId, claim.personId(), user)) {
            throw new InvalidSheetRequestException(
                    "Only a steward can " + (approving ? "approve" : "reject") + " a pending claim.");
        }
        if (reviewing && !SettingsStore.STEWARD.equals(settings.role(sheetId, user))) {
            throw new InvalidSheetRequestException("Only a steward can review a claim.");
        }
        if (ClaimStatus.OPEN.equals(transition.to()) && !rejecting && !reviewing
                && !SettingsStore.STEWARD.equals(settings.role(sheetId, user))) {
            // while the person's flag is in force (the sheet's today on or before its until-date) only a steward opens
            List<String> flag = jdbc.query("SELECT flag_reason FROM person WHERE sheet_id = ? AND id = ?"
                    + " AND flag_reason IS NOT NULL AND flag_until >= ?", (rs, i) -> rs.getString(1), sheetId,
                    claim.personId(), java.sql.Date.valueOf(sheets.today(sheetId)));
            if (!flag.isEmpty()) {
                throw new InvalidSheetRequestException(
                        "This person is flagged (" + flag.get(0) + "): only a steward can open their claim.");
            }
        }
        if (ClaimStatus.SETTLED.equals(transition.to()) && claim.deferredOn(sheets.today(sheetId).toString())) {
            throw new InvalidSheetRequestException(
                    "This claim is deferred until " + claim.deferredUntil() + ": it cannot be settled before then.");
        }
        if (approving && user.equals(claim.openedBy())) {
            throw new InvalidSheetRequestException("The user who opened a claim cannot approve it.");
        }
        if (ClaimStatus.SETTLED.equals(transition.to()) && !approving && !judgedOnOriginal && user.equals(claim.openedBy())) {
            throw new InvalidSheetRequestException("The user who opened a claim cannot settle it.");
        }
        if (ClaimStatus.SETTLED.equals(transition.to()) && !judgedOnOriginal && user.equals(editedBy(sheetId, id))) {
            throw new InvalidSheetRequestException("The user who last edited a claim cannot "
                    + (approving ? "approve" : "settle") + " it.");
        }
        boolean reversing = ClaimStatus.SETTLED.equals(claim.status()) && ClaimStatus.VOID.equals(transition.to());
        if (reversing) {
            // only a steward reverses a settlement, and only within days of it (by the sheet's today)
            if (!SettingsStore.STEWARD.equals(settings.role(sheetId, user))) {
                throw new InvalidSheetRequestException("Only a steward can void a settled claim.");
            }
            String settledOn = ClaimStatus.settledOn(withLog(sheetId, claim));
            java.time.LocalDate today = sheets.today(sheetId);
            if (settledOn == null || today.isAfter(java.time.LocalDate.parse(settledOn)
                    .plusDays(ClaimStatus.VOID_SETTLED_DAYS))) {
                throw new InvalidSheetRequestException("A settled claim can be voided only within "
                        + ClaimStatus.VOID_SETTLED_DAYS + " days of its settlement.");
            }
        }
        if (ClaimStatus.DRAFT.equals(transition.to()) && ClaimStatus.DELETED.equals(claim.status())) {
            // a deleted draft is restored only on the sheet-today it was deleted
            String deletedOn = ClaimStatus.deletedOn(withLog(sheetId, claim));
            if (deletedOn == null || !sheets.today(sheetId).toString().equals(deletedOn)) {
                throw new InvalidSheetRequestException(
                        "A deleted claim can be restored only on the day it was deleted.");
            }
        }
        ClaimStatus.Transition made = transition;
        String number = claim.number();
        String openedBy = claim.openedBy();
        // a voided settlement keeps its frozen figure on the claim; it counts in no total once VOID
        java.math.BigDecimal settledDue = reversing && claim.due() != null ? new java.math.BigDecimal(claim.due()) : null;
        if (ClaimStatus.SETTLED.equals(transition.to())) {
            // settling (or approving) freezes the late charge in with the figure under it; a pending
            // claim's figure is live
            settledDue = asOf != null ? asOf.due() : shownDue(sheetId, claim);
            // a claim whose due is above the proof threshold in force on its date needs a proof to be settled
            // or approved; this is decided before the clerk limit, so such a claim never goes to PENDING
            // (its person's grade's own threshold when one is set, else the sheet's)
            java.time.LocalDate claimDate = java.time.LocalDate.parse(claim.date());
            java.math.BigDecimal threshold = settings.proofThresholdOf(sheetId,
                    gradeOn(sheetId, claim.personId(), claimDate), claimDate);
            if (judgedOnOriginal) {
                threshold = null; // the proof rule was judged on the claim it was split off
            }
            if (threshold != null && settledDue != null && settledDue.compareTo(threshold) > 0 && claim.proofs() == 0) {
                throw new InvalidSheetRequestException("This claim's due (" + settledDue.setScale(2).toPlainString()
                        + ") is above the proof threshold (" + threshold.toPlainString()
                        + "): add a proof before it is " + (approving ? "approved." : "settled."));
            }
            // while proof kinds are set, such a claim needs at least one proof of each listed kind
            if (threshold != null && settledDue != null && settledDue.compareTo(threshold) > 0) {
                for (String kind : settings.proofKinds(sheetId)) {
                    int have = SettingsStore.PHOTO.equals(kind) ? claim.proofPhotos() : claim.proofReceipts();
                    if (have == 0) {
                        throw new InvalidSheetRequestException("This claim's due (" + settledDue.setScale(2).toPlainString()
                                + ") is above the proof threshold (" + threshold.toPlainString() + "): add a " + kind
                                + " proof before it is " + (approving ? "approved." : "settled."));
                    }
                }
            }
            // a clerk's settle of a claim whose due is above the clerk limit waits for a steward instead;
            // an n/a due is within any
            // (the limit in force on the claim's date: its person's grade's own when one is set, else the sheet's)
            java.math.BigDecimal limit = settings.clerkLimitOf(sheetId,
                    gradeOn(sheetId, claim.personId(), sheets.today(sheetId)), java.time.LocalDate.parse(claim.date()));
            if (!approving && limit != null && settledDue != null && settledDue.compareTo(limit) > 0
                    && SettingsStore.CLERK.equals(SettingsStore.asRule(settings.role(sheetId, user)))) {
                made = ClaimStatus.PEND_IT;
                settledDue = null;
            }
        }
        if (ClaimStatus.OPEN.equals(transition.to()) && reviewing) {
            // a reviewed claim stays unnumbered until it is settled; it keeps who opened it
        } else if (ClaimStatus.OPEN.equals(transition.to()) && !rejecting) {
            // a claim whose due is above the note threshold in force on its date cannot be opened with an empty note
            java.math.BigDecimal noteThreshold = settings.noteThreshold(sheetId, java.time.LocalDate.parse(claim.date()));
            java.math.BigDecimal due = noteThreshold == null ? null : shown(sheetId, claim);
            if (due != null && due.compareTo(noteThreshold) > 0
                    && (claim.note() == null || claim.note().trim().isEmpty())) {
                throw new InvalidSheetRequestException("This claim's due (" + due.setScale(2).toPlainString()
                        + ") is above the note threshold (" + noteThreshold.toPlainString()
                        + "): add a note before it is opened.");
            }
            openedBy = user;
            // a claim whose due is above the review threshold in force on its date goes to REVIEW, unnumbered
            java.math.BigDecimal reviewThreshold = settings.reviewThreshold(sheetId, java.time.LocalDate.parse(claim.date()));
            java.math.BigDecimal shownDue = reviewThreshold == null ? null : shown(sheetId, claim);
            if (shownDue != null && shownDue.compareTo(reviewThreshold) > 0) {
                made = ClaimStatus.REVIEW_IT;
            }
            // an opened claim is unnumbered: it is numbered when it is settled or approved
        }
        // a voided claim keeps the number it had; numbers are never reused. A pending claim keeps its
        // statement binding (stated, stated_due): it stays bound while pending and once rejected
        // settling one at a time (or a rejection back to OPEN) leaves the claim in no batch; a bulk settle
        // sets the batch afterwards (assignBatch); approving keeps the batch that sent it to PENDING
        Integer batch = (!approving && ClaimStatus.SETTLED.equals(transition.to())) || rejecting ? null : claim.batch();
        if (checkOnly) {
            return new Changed(claim, claim, made);
        }
        if (ClaimStatus.SETTLED.equals(made.to()) && number == null) {
            // a claim is numbered when it is settled (or approved): the next of its sequence, placed by its due-by
            // now; a claim numbered before (when claims were numbered on opening) keeps its number
            number = nextNumber(sheetId, java.time.LocalDate.parse(claim.dueBy()));
        }
        int n = jdbc.update("UPDATE claim SET status = ?, number = ?, settled_due = ?, opened_by = ?, settle_batch = ? "
                + "WHERE id = ? AND sheet_id = ? AND status = ?",
                made.to(), number, settledDue, openedBy, batch, id, sheetId, claim.status());
        if (n != 1) {
            throw new InvalidSheetRequestException(transition.refusal());
        }
        Claim after = new Claim(claim.id(), claim.personId(), claim.amount(), claim.date(), claim.note(),
                made.to(), number, due(settledDue), openedBy, claim.stated(), claim.statedDue(), claim.corrects(), claim.listed(),
                claim.dueBy(), claim.deferredUntil(), claim.proofs(), claim.splitFrom(), List.of(), claim.lateEntry(), claim.remindedOn(), claim.ref(), claim.tags(), List.of(), batch, claim.addedSeq()).withWaived(claim.waived()).withProofPhotos(claim.proofPhotos()).withHeld(claim.held());
        log(sheetId, after, user);
        return new Changed(withLog(sheetId, claim), withLog(sheetId, after), made);
    }

    /** Mark the claims as settled by the bulk settle numbered batch: the claims as they are now. */
    public List<Claim> assignBatch(String sheetId, List<Claim> claims, int batch) {
        List<Claim> out = new java.util.ArrayList<>();
        for (Claim c : claims) {
            jdbc.update("UPDATE claim SET settle_batch = ? WHERE id = ? AND sheet_id = ?", batch, c.id(), sheetId);
            out.add(new Claim(c.id(), c.personId(), c.amount(), c.date(), c.note(), c.status(), c.number(), c.due(),
                    c.openedBy(), c.stated(), c.statedDue(), c.corrects(), c.listed(), c.dueBy(), c.deferredUntil(),
                    c.proofs(), c.splitFrom(), c.log(), c.lateEntry(), c.remindedOn(), c.ref(), c.tags(), c.comments(),
                    batch, c.addedSeq()).withWaived(c.waived()).withProofPhotos(c.proofPhotos()).withHeld(c.held()));
        }
        return out;
    }

    /** Who last edited the claim (through its form or amount entry); null when never edited. */
    private String editedBy(String sheetId, long id) {
        List<String> by = jdbc.queryForList("SELECT edited_by FROM claim WHERE id = ? AND sheet_id = ?",
                String.class, id, sheetId);
        return by.isEmpty() ? null : by.get(0);
    }

    /** The sheet's today. */
    public java.time.LocalDate today(String sheetId) {
        return sheets.today(sheetId);
    }

    /** A deferral: the claim as it was and as it is now. */
    public record Deferred(Claim before, Claim after) {
    }

    /**
     * Defer an OPEN claim on the sheet to a date after the sheet's today: until then it counts in no total,
     * is not overdue, cannot be settled and is not bound by a statement — but one a statement binds now
     * stays counted (and can be settled) until the binding ends (see {@link Claim#deferredOn}). Refused (nothing written) when
     * there is no such claim, it is not OPEN, or the date is not after the sheet's today.
     */
    public Deferred defer(String sheetId, long id, java.time.LocalDate until) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        String refusal = "Only an open claim can be deferred.";
        if (!ClaimStatus.OPEN.equals(claim.status())) {
            throw new InvalidSheetRequestException(refusal);
        }
        java.time.LocalDate today = sheets.today(sheetId);
        if (!until.isAfter(today)) {
            throw new InvalidSheetRequestException("Defer a claim to a date after the sheet's today (" + today + ").");
        }
        int n = jdbc.update("UPDATE claim SET deferred_until = ? WHERE id = ? AND sheet_id = ? AND status = ?",
                Date.valueOf(until), id, sheetId, ClaimStatus.OPEN);
        if (n != 1) {
            throw new InvalidSheetRequestException(refusal);
        }
        return new Deferred(withLog(sheetId, claim), find(sheetId, id));
    }

    /**
     * Add a comment to a claim on the sheet (in any status), kept with the user who wrote it and the sheet's
     * today. Refused (nothing written) when there is no such claim. Answers the claim as it is now.
     */
    public Claim comment(String sheetId, long id, String user, String text) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, comment_date, text) VALUES (?, ?, ?, ?, ?)",
                sheetId, id, user, Date.valueOf(sheets.today(sheetId)), text);
        return find(sheetId, id);
    }

    /**
     * Add a line to a DRAFT claim on the sheet: its amount becomes the quantities times the unit amounts of
     * its lines added up, and the user becomes the one who last edited it. Refused (nothing written) when
     * there is no such claim or it is not a DRAFT. Answers the claim as it is now.
     */
    public Claim addLine(String sheetId, long id, String user, String label, int qty, java.math.BigDecimal unit)
            throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        if (!ClaimStatus.DRAFT.equals(found.get(0).status())) {
            throw new ClaimNotDraftException();
        }
        jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit) VALUES (?, ?, ?, ?, ?)",
                sheetId, id, label, qty, unit.setScale(2));
        jdbc.update("UPDATE claim SET amount = ?, edited_by = ? WHERE id = ? AND sheet_id = ?",
                linesTotal(sheetId, id), user, id, sheetId);
        return find(sheetId, id);
    }

    /** The quantities times the unit amounts of the claim's lines added up; null when it has no lines. */
    public java.math.BigDecimal linesTotal(String sheetId, long id) {
        List<java.math.BigDecimal> each = jdbc.query("SELECT qty, unit FROM claim_line WHERE sheet_id = ? AND claim_id = ?",
                (rs, i) -> rs.getBigDecimal(2).multiply(java.math.BigDecimal.valueOf(rs.getInt(1))), sheetId, id);
        if (each.isEmpty()) {
            return null;
        }
        return each.stream().reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add).setScale(2);
    }

    /**
     * Remind an OPEN or PENDING claim on the sheet: its reminded date becomes the sheet's today. Refused
     * (nothing written) when there is no such claim, it is in another status, or it was already reminded
     * on the sheet's today. Answers the claim as it is now.
     */
    public Claim remind(String sheetId, long id) throws InvalidSheetRequestException {
        return remind(sheetId, id, null).claim();
    }

    /** A reminder: the claim as it is now, and whether this reminder escalated it. */
    public record Reminded(Claim claim, boolean escalated) {
    }

    /**
     * Remind as {@link #remind(String, long)}; when an escalation gap (whole days; null: off) is given and the
     * previous reminder was at least that many days before the sheet's today, the claim is escalated — once ever.
     */
    public Reminded remind(String sheetId, long id, Integer escalateAfter) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        String refusal = "Only an open or pending claim can be reminded.";
        if (!ClaimStatus.OPEN.equals(claim.status()) && !ClaimStatus.PENDING.equals(claim.status())) {
            throw new InvalidSheetRequestException(refusal);
        }
        java.time.LocalDate today = sheets.today(sheetId);
        if (today.toString().equals(claim.remindedOn())) {
            throw new InvalidSheetRequestException("This claim was already reminded today (" + today + ").");
        }
        boolean escalate = false;
        if (escalateAfter != null && claim.remindedOn() != null && !claim.remindedOn().isEmpty()) {
            java.time.LocalDate previous = java.time.LocalDate.parse(claim.remindedOn());
            Boolean already = jdbc.queryForObject("SELECT escalated FROM claim WHERE id = ? AND sheet_id = ?",
                    Boolean.class, id, sheetId);
            escalate = !Boolean.TRUE.equals(already)
                    && java.time.temporal.ChronoUnit.DAYS.between(previous, today) >= escalateAfter;
        }
        int n = jdbc.update("UPDATE claim SET reminded_on = ?, escalated = escalated OR ? WHERE id = ? AND sheet_id = ? AND status = ?",
                Date.valueOf(today), escalate, id, sheetId, claim.status());
        if (n != 1) {
            throw new InvalidSheetRequestException(refusal);
        }
        return new Reminded(find(sheetId, id), escalate);
    }

    /** A re-dating: the claim as it was and as it is now. */
    public record Redated(Claim before, Claim after) {
    }

    /**
     * Re-date an OPEN or PENDING claim on the sheet. Its due-by, and so its period and number, and any figure
     * a statement bound it to stay as they were. Refused (nothing written)
     * when there is no such claim or its status is not OPEN or PENDING.
     */
    public Redated redate(String sheetId, long id, java.time.LocalDate date) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        String refusal = "Only an open or pending claim can be re-dated.";
        if (!ClaimStatus.open(claim.status())) {
            throw new InvalidSheetRequestException(refusal);
        }
        // its period follows its due-by, which a re-date leaves as it is: so does its number
        String number = claim.number();
        int n = jdbc.update("UPDATE claim SET claim_date = ?, number = ? WHERE id = ? AND sheet_id = ? AND status = ?",
                Date.valueOf(date), number, id, sheetId, claim.status());
        if (n != 1) {
            throw new InvalidSheetRequestException(refusal);
        }
        return new Redated(withLog(sheetId, claim), find(sheetId, id));
    }

    /**
     * Set a DRAFT, OPEN or PENDING claim's due-by directly: it stays as set (a holiday added later does not
     * move it). Refused (nothing written) when there is no such claim or it is of another status.
     */
    public Redated setDueBy(String sheetId, long id, java.time.LocalDate dueBy) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        String refusal = "Only a draft, open or pending claim can have its due-by set.";
        if (!ClaimStatus.DRAFT.equals(claim.status()) && !ClaimStatus.open(claim.status())) {
            throw new InvalidSheetRequestException(refusal);
        }
        int n = jdbc.update("UPDATE claim SET due_by = ?, due_by_set = TRUE WHERE id = ? AND sheet_id = ? AND status = ?",
                Date.valueOf(dueBy), id, sheetId, claim.status());
        if (n != 1) {
            throw new InvalidSheetRequestException(refusal);
        }
        return new Redated(withLog(sheetId, claim), find(sheetId, id));
    }

    /** A proof added: the claim as it was and as it is now. */
    public record Proved(Claim before, Claim after) {
    }

    /**
     * Raise a claim's proofs count by one. Refused (nothing written) when there is no such claim or it is
     * SETTLED, VOID or DELETED.
     */
    public Proved addProof(String sheetId, long id) throws InvalidSheetRequestException {
        return addProof(sheetId, id, SettingsStore.RECEIPT);
    }

    /**
     * Raise a claim's proofs count by one, a proof of the given kind (receipt or photo). Refused (nothing
     * written) when the kind is neither, there is no such claim or it is SETTLED, VOID or DELETED.
     */
    public Proved addProof(String sheetId, long id, String kind) throws InvalidSheetRequestException {
        if (!SettingsStore.PROOF_KIND_VALUES.contains(kind)) {
            throw new InvalidSheetRequestException("A proof's kind is receipt or photo.");
        }
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        String refusal = "A proof cannot be added to a settled, void or deleted claim.";
        if (ClaimStatus.SETTLED.equals(claim.status()) || ClaimStatus.VOID.equals(claim.status())
                || ClaimStatus.DELETED.equals(claim.status())) {
            throw new InvalidSheetRequestException(refusal);
        }
        int n = jdbc.update("UPDATE claim SET proofs = proofs + 1, proof_photos = proof_photos + ? WHERE id = ? AND sheet_id = ? AND status = ?",
                SettingsStore.PHOTO.equals(kind) ? 1 : 0, id, sheetId, claim.status());
        if (n != 1) {
            throw new InvalidSheetRequestException(refusal);
        }
        return new Proved(withLog(sheetId, claim), find(sheetId, id));
    }

    /**
     * Waive an OPEN or PENDING claim's late charge: from then on it bears none. Refused (nothing written)
     * when there is no such claim, it is of any other status, or it is already waived. Answers with the claim now.
     */
    public Claim waive(String sheetId, long id) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        if (claim.waived()) {
            throw new InvalidSheetRequestException("This claim's late charge is already waived.");
        }
        if (!ClaimStatus.OPEN.equals(claim.status()) && !ClaimStatus.PENDING.equals(claim.status())) {
            throw new InvalidSheetRequestException("Only an open or pending claim's late charge can be waived.");
        }
        int n = jdbc.update("UPDATE claim SET waived = TRUE WHERE id = ? AND sheet_id = ? AND status = ? AND NOT waived",
                id, sheetId, claim.status());
        if (n != 1) {
            throw new InvalidSheetRequestException("This claim's late charge cannot be waived.");
        }
        return find(sheetId, id);
    }

    /**
     * Assign a REVIEW claim's review to a user (trimmed, not blank). Refused (nothing written) when there is no
     * such claim, the user is blank, or the claim is of any other status. Answers with the claim now.
     */
    public Claim assignReview(String sheetId, long id, String user) throws InvalidSheetRequestException {
        String assignee = user == null ? "" : user.trim();
        if (assignee.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the user to assign the review to.");
        }
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        if (!ClaimStatus.REVIEW.equals(found.get(0).status())) {
            throw new InvalidSheetRequestException("Only a claim in review can have its review assigned.");
        }
        int n = jdbc.update("UPDATE claim SET review_assignee = ? WHERE id = ? AND sheet_id = ? AND status = ?",
                assignee, id, sheetId, ClaimStatus.REVIEW);
        if (n != 1) {
            throw new InvalidSheetRequestException("This claim's review cannot be assigned.");
        }
        return find(sheetId, id);
    }

    /**
     * Share a claim with another person on the sheet: they hold the given percent (two decimals, more than
     * 0.00) of its due. Refused (nothing written) when there is no such claim, it is SETTLED, VOID or DELETED,
     * the person is the claim's own, already holds a share of it, or the shares would total more than 100.00.
     * Answers with the claim now.
     */
    public Claim share(String sheetId, long id, long personId, java.math.BigDecimal share)
            throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        if (ClaimStatus.SETTLED.equals(claim.status()) || ClaimStatus.VOID.equals(claim.status())
                || ClaimStatus.DELETED.equals(claim.status())) {
            throw new InvalidSheetRequestException("A settled, void or deleted claim cannot be shared.");
        }
        if (claim.personId() == personId) {
            throw new InvalidSheetRequestException("A claim cannot be shared with its own person.");
        }
        List<java.math.BigDecimal> held = jdbc.query(
                "SELECT share FROM claim_share WHERE sheet_id = ? AND claim_id = ?", (rs, i) -> rs.getBigDecimal(1),
                sheetId, id);
        Integer already = jdbc.queryForObject(
                "SELECT COUNT(*) FROM claim_share WHERE sheet_id = ? AND claim_id = ? AND person_id = ?",
                Integer.class, sheetId, id, personId);
        if (already != null && already > 0) {
            throw new InvalidSheetRequestException("That person already holds a share of this claim.");
        }
        java.math.BigDecimal total = share;
        for (java.math.BigDecimal h : held) {
            total = total.add(h);
        }
        if (total.compareTo(new java.math.BigDecimal("100.00")) > 0) {
            throw new InvalidSheetRequestException("A claim's shares cannot total more than 100.00.");
        }
        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share) VALUES (?, ?, ?, ?)",
                sheetId, id, personId, share);
        return find(sheetId, id);
    }

    /**
     * Toggle an OPEN or PENDING claim's hold: a claim not held becomes held, a held one released. Refused
     * (nothing written) when there is no such claim or it is of any other status. Answers with the claim now.
     */
    public Claim toggleHold(String sheetId, long id) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        if (!ClaimStatus.open(claim.status())) {
            throw new InvalidSheetRequestException("Only an open or pending claim can be held or released.");
        }
        int n = jdbc.update("UPDATE claim SET held = ? WHERE id = ? AND sheet_id = ? AND status = ? AND held = ?",
                !claim.held(), id, sheetId, claim.status(), claim.held());
        if (n != 1) {
            throw new InvalidSheetRequestException("This claim cannot be held or released.");
        }
        return find(sheetId, id);
    }

    /** A re-settle: the claim as it was and as it is now. */
    public record Resettled(Claim before, Claim after) {
    }

    /**
     * Re-settle a SETTLED claim on the sheet: freeze it again at the figure it would have today as an OPEN
     * claim bound by no statement (today's rates, grades, floor and late charge), and log a SETTLED line.
     * Refused (nothing written) when there is no such claim or it is not SETTLED.
     */
    public Resettled resettle(String sheetId, long id, String user) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        String refusal = "Only a settled claim can be re-settled.";
        if (!ClaimStatus.SETTLED.equals(claim.status())) {
            throw new InvalidSheetRequestException(refusal);
        }
        Claim asOpen = new Claim(claim.id(), claim.personId(), claim.amount(), claim.date(), claim.note(),
                ClaimStatus.OPEN, claim.number(), null, claim.openedBy(), false, null, claim.corrects(),
                claim.listed(), claim.dueBy(), claim.deferredUntil(), claim.proofs(), claim.splitFrom(), List.of(), claim.lateEntry(), claim.remindedOn(), claim.ref(), claim.tags(), List.of(), claim.batch(), claim.addedSeq()).withWaived(claim.waived()).withProofPhotos(claim.proofPhotos()).withHeld(claim.held());
        java.math.BigDecimal settledDue = withLateCharge(sheetId, asOpen, liveDue(sheetId, asOpen));
        int n = jdbc.update("UPDATE claim SET settled_due = ? WHERE id = ? AND sheet_id = ? AND status = ?",
                settledDue, id, sheetId, ClaimStatus.SETTLED);
        if (n != 1) {
            throw new InvalidSheetRequestException(refusal);
        }
        Claim after = new Claim(claim.id(), claim.personId(), claim.amount(), claim.date(), claim.note(),
                claim.status(), claim.number(), due(settledDue), claim.openedBy(), claim.stated(), claim.statedDue(),
                claim.corrects(), claim.listed(), claim.dueBy(), claim.deferredUntil(), claim.proofs(), claim.splitFrom(), List.of(), claim.lateEntry(), claim.remindedOn(), claim.ref(), claim.tags(), List.of(), claim.batch(), claim.addedSeq()).withWaived(claim.waived()).withProofPhotos(claim.proofPhotos()).withHeld(claim.held());
        log(sheetId, after, user);
        return new Resettled(withLog(sheetId, claim), withLog(sheetId, after));
    }

    /**
     * The due a claim shows now: the due frozen when it was settled, else the due its person's last
     * statement bound it to as shown then (late charge included), else its live figure with the late charge
     * on top while it is OPEN or PENDING and overdue (the charge follows the sheet's today). Null when it has none.
     */
    public java.math.BigDecimal shown(String sheetId, Claim claim) {
        if (claim.due() != null) {
            return new java.math.BigDecimal(claim.due());
        }
        return shownDue(sheetId, claim);
    }

    /**
     * The due an unsettled claim shows now: the figure its person's last statement bound it to as shown
     * then (late charge and floor included; it no longer follows the sheet's today), else its live due
     * floored, with the late charge on the floored figure on top.
     */
    private java.math.BigDecimal shownDue(String sheetId, Claim claim) {
        if (claim.stated()) {
            return claim.statedDue() == null ? null : new java.math.BigDecimal(claim.statedDue());
        }
        return withLateCharge(sheetId, claim, liveDue(sheetId, claim));
    }

    /**
     * A claim's due from the figure under it (its rate figure, or the one a statement bound): the greater of
     * the floor in force on its date and the figure (its floored figure), plus the late charge worked out on
     * that floored figure. A correction has neither.
     */
    private java.math.BigDecimal withLateCharge(String sheetId, Claim claim, java.math.BigDecimal figure) {
        if (claim.correction()) {
            return figure; // a correction carries no late charge and no floor
        }
        // the floor is applied first, the late charge is worked out on the floored figure
        java.math.BigDecimal floored = SettingsStore.floored(figure, settings.floor(sheetId, java.time.LocalDate.parse(claim.date())));
        return claim.waived() ? floored : LateCharge.withCharge(floored, claim.status(), overdueFrom(sheetId, claim),
                sheets.today(sheetId), d -> settings.latePct(sheetId, d), rounding(sheetId, claim));
    }

    /**
     * The date a claim's overdue days count from: its due-by plus the grace days of the grade its person holds on
     * the claim's date, in force on that date. The due-by itself is unchanged.
     */
    public String overdueFrom(String sheetId, Claim claim) {
        if (claim.dueBy() == null || claim.date() == null) {
            return claim.dueBy();
        }
        String grade = gradeOn(sheetId, claim.personId(), java.time.LocalDate.parse(claim.date()));
        return SettingsStore.overdueFrom(claim.dueBy(), claim.date(), grade,
                (g, d) -> settings.gradeGrace(sheetId, g, d));
    }

    /** A claim's rate figure at the given rate (no floor, no late charge); null when no rate applies. */
    public java.math.BigDecimal figureAt(String sheetId, Claim claim, java.math.BigDecimal rate) {
        if (rate == null) {
            return null;
        }
        return new java.math.BigDecimal(claim.amount()).multiply(rate)
                .divide(java.math.BigDecimal.valueOf(100)).setScale(2, rounding(sheetId, claim));
    }

    /**
     * The due a claim of the given status showed on a past day from the figure under it: the late charge
     * floored first (the floor then on its date), with the late charge as it was on that day (at the late
     * percents then) worked out on the floored figure on top.
     * A correction has neither.
     */
    public java.math.BigDecimal shownOn(String sheetId, Claim claim, String status, java.math.BigDecimal figure,
            java.time.LocalDate day, java.util.function.Function<java.time.LocalDate, java.math.BigDecimal> latePct,
            java.math.BigDecimal floor) {
        if (claim.correction()) {
            return figure;
        }
        java.math.BigDecimal floored = SettingsStore.floored(figure, floor); // the floor first
        return claim.waived() ? floored : LateCharge.withCharge(floored, status, overdueFrom(sheetId, claim), day, latePct,
                rounding(sheetId, claim));
    }

    /** Whether the person's grade in force on the date has a rate in force on that date. */
    public boolean hasRate(String sheetId, long personId, java.time.LocalDate date) {
        return rateOn(sheetId, personId, date, Long.MAX_VALUE) != null; // as a claim added now would see it
    }

    /** The grade a person holds on a date: the one with the latest from-date on or before it; null when none. */
    /**
     * The terms (days) for a claim of the person created on the day (the sheet's today when it was added): the
     * person's own terms in force on that day (the latest from-date on or before it, else those from the beginning
     * of time), else the terms of the grade they had that day, else the sheet's terms in force that day.
     */
    private int termsOn(String sheetId, long personId, java.time.LocalDate date) {
        List<Integer> always = jdbc.query("SELECT terms FROM person WHERE id = ? AND sheet_id = ?",
                (rs, i) -> rs.getObject(1, Integer.class), personId, sheetId);
        List<net.officefloor.hq.app.person.PersonStore.TermsFrom> dated = jdbc.query(
                "SELECT person_id, from_date, terms FROM person_terms_dated WHERE sheet_id = ? AND person_id = ? ORDER BY from_date",
                (rs, i) -> new net.officefloor.hq.app.person.PersonStore.TermsFrom(rs.getDate(2).toLocalDate().toString(),
                        (Integer) rs.getObject(3, Integer.class)), sheetId, personId);
        Integer own = net.officefloor.hq.app.person.PersonStore.termsOn(always.isEmpty() ? null : always.get(0), dated,
                date.toString());
        if (own != null) {
            return own;
        }
        return settings.termsOf(sheetId, gradeOn(sheetId, personId, date), date);
    }

    private String gradeOn(String sheetId, long personId, java.time.LocalDate date) {
        List<String> grade = jdbc.query("SELECT grade FROM person_grade WHERE person_id = ? AND sheet_id = ? "
                + "AND (from_date IS NULL OR from_date <= ?) ORDER BY from_date DESC NULLS LAST, id DESC LIMIT 1",
                (rs, i) -> rs.getString(1), personId, sheetId, java.sql.Date.valueOf(date));
        return grade.isEmpty() ? null : grade.get(0);
    }

    /**
     * The rate of the person's grade on a date, in force on that date, as a claim of the added sequence sees it
     * (a forward-only rate only for claims added after it was saved); null when none applies.
     */
    private java.math.BigDecimal rateOn(String sheetId, long personId, java.time.LocalDate date, long addedSeq) {
        // the sheet's own rate, else its parent's, then the parent's parent, up so many levels
        return rates.claimRateOn(sheetId, gradeOn(sheetId, personId, date), date, addedSeq);
    }

    /** A claim on the sheet; null when the sheet has no such claim. */
    public Claim find(String sheetId, long id) {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ?",
                ClaimStore::row, id, sheetId);
        return found.isEmpty() ? null : withLog(sheetId, found.get(0));
    }

    /** A person's claims on the sheet, newest first. */
    public List<Claim> listOfPerson(String sheetId, long personId) {
        return withLogs(sheetId, jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY listed DESC, id DESC",
                ClaimStore::row, sheetId, personId));
    }

    /** Unbind every claim of the person a statement bound (live again). */
    public void unbindPerson(String sheetId, long personId) {
        jdbc.update("UPDATE claim SET stated = FALSE, stated_due = NULL WHERE sheet_id = ? AND person_id = ? AND stated",
                sheetId, personId);
    }

    /** Bind a claim to a figure (stated), or unbind it (live again) when not stated. */
    public void bind(String sheetId, long id, boolean stated, java.math.BigDecimal figure) {
        jdbc.update("UPDATE claim SET stated = ?, stated_due = ? WHERE id = ? AND sheet_id = ?", stated,
                stated ? figure : null, id, sheetId);
    }

    /** A claim's rate figure: its amount at its grade's rate in force on its date (no floor); null when no rate applies. */
    private java.math.BigDecimal liveDue(String sheetId, Claim claim) {
        java.math.BigDecimal rate = rateOn(sheetId, claim.personId(), java.time.LocalDate.parse(claim.date()), claim.addedSeq());
        if (rate == null) {
            return null;
        }
        // the floor is applied before the late charge (see withLateCharge)
        return new java.math.BigDecimal(claim.amount()).multiply(rate)
                .divide(java.math.BigDecimal.valueOf(100)).setScale(2, rounding(sheetId, claim));
    }

    /** The policy date in force on the sheet: the one set, else the sheet's today. */
    public java.time.LocalDate policyDate(String sheetId) {
        java.time.LocalDate set = settings.policyDate(sheetId);
        return set != null ? set : sheets.today(sheetId);
    }

    /** How the claim's live figures round (see {@link Rounding}). */
    private java.math.RoundingMode rounding(String sheetId, Claim claim) {
        List<Claim> corrected = claim.correction() && claim.corrects() != null
                ? jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND person_id = ? AND number = ?",
                        ClaimStore::row, sheetId, claim.personId(), claim.corrects())
                : List.of();
        return Rounding.of(Rounding.dateOf(claim, corrected), policyDate(sheetId),
                settings.history(sheetId, SettingsStore.ROUNDING));
    }

    private static String due(java.math.BigDecimal due) {
        return due == null ? null : due.setScale(2).toPlainString();
    }

    /**
     * The sheet's next claim number, taken in one atomic statement: the row lock on the sheet makes
     * claims opened at the same moment wait for each other, so numbers have no gaps and no repeats.
     */
    private String nextNumber(String sheetId, java.time.LocalDate dueBy) {
        java.time.LocalDate today = sheets.today(sheetId); // the sheet row exists from its first load; make sure of it
        java.time.LocalDate from = settings.periodNumberingFrom(sheetId);
        if (from == null || today.isBefore(from)) {
            // numbered FY<yyyy>-<n> within the fiscal year of the claim's due-by (by the sheet's fiscal start month).
            // The sheets of the tree share each year's sequence: the next after the last number given anywhere in it.
            // Their rows are locked (in id order) so claims opened at the same moment on any of them wait for each other.
            int startMonth = settings.fiscalStartMonth(sheetId);
            int fy = dueBy.getMonthValue() >= startMonth ? dueBy.getYear() : dueBy.getYear() - 1;
            List<String> tree = SettingsStore.tree(jdbc, sheetId);
            long last = 0;
            for (String id : tree) {
                jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, i) -> rs.getString(1), id);
                List<Long> got = jdbc.query("SELECT last_number FROM claim_fy_seq WHERE sheet_id = ? AND fy = ?",
                        (rs, i) -> rs.getLong(1), id, fy);
                if (!got.isEmpty()) {
                    last = Math.max(last, got.get(0));
                }
            }
            long next = last + 1;
            jdbc.update("MERGE INTO claim_fy_seq (sheet_id, fy, last_number) KEY (sheet_id, fy) VALUES (?, ?, ?)",
                    sheetId, fy, next);
            return "FY" + fy + "-" + next;
        }
        // numbered within the period of the claim's due-by (X: in no period); the sheet row lock serialises the sequences
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, i) -> rs.getString(1), sheetId);
        List<String> period = jdbc.query("SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?",
                (rs, i) -> rs.getString(1), sheetId, Date.valueOf(dueBy), Date.valueOf(dueBy));
        String key = period.isEmpty() ? NO_PERIOD : period.get(0);
        List<Long> last = jdbc.query("SELECT last_number FROM claim_number_seq WHERE sheet_id = ? AND seq_key = ?",
                (rs, i) -> rs.getLong(1), sheetId, key);
        long next = (last.isEmpty() ? 0 : last.get(0)) + 1;
        jdbc.update("MERGE INTO claim_number_seq (sheet_id, seq_key, last_number) KEY (sheet_id, seq_key) VALUES (?, ?, ?)",
                sheetId, key, next);
        return key + "-" + next;
    }

    /** The sheet's next claim number for a claim due by the date, by the sheet's own numbering (see a clone). */
    public String numberFor(String sheetId, java.time.LocalDate dueBy) {
        return nextNumber(sheetId, dueBy);
    }

    /** The sequence a claim in no period is numbered in while period numbering is on. */
    static final String NO_PERIOD = "X";

    public Claim add(String sheetId, long personId, ClaimFields fields, String user) throws InvalidSheetRequestException {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, personId, sheetId);
        if (n == null || n == 0) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        refuseBadCorrection(sheetId, personId, null, fields);
        refuseUsedRef(sheetId, null, fields.ref());
        // the due-by is fixed now with the terms in force on the sheet's today (the day the claim is created): the
        // person's own, else those of their grade that day, else the sheet's
        int terms = termsOn(sheetId, personId, sheets.today(sheetId));
        java.time.LocalDate dueBy = businessDaysAfter(sheetId, fields.date(), terms);
        boolean lateEntry = inSoftClosed(sheetId, dueBy);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, corrects, due_by, late_entry, ext_ref, tags, due_terms) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, fields.amount());
            ps.setDate(4, Date.valueOf(fields.date()));
            ps.setString(5, fields.note());
            ps.setString(6, fields.corrects());
            ps.setDate(7, Date.valueOf(dueBy));
            ps.setBoolean(8, lateEntry);
            ps.setString(9, fields.ref());
            ps.setString(10, fields.tags());
            ps.setInt(11, terms);
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        markTagsUsed(sheetId, fields.tagList());
        Claim added = claim(id, personId, fields, ClaimStatus.DRAFT, null, null, null, false, null, listedOf(sheetId, id),
                dueBy.toString(), lateEntry, addedSeqOf(sheetId, id));
        log(sheetId, added, user);
        return withLog(sheetId, added);
    }

    /**
     * Change a draft claim on the sheet; null when the sheet has no such claim. Refused (nothing
     * written) when the claim is no longer a draft.
     */
    public Claim update(String sheetId, long id, ClaimFields fields, String user)
            throws ClaimNotDraftException, InvalidSheetRequestException {
        List<Claim> owner = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (owner.isEmpty()) {
            return null;
        }
        if (!ClaimStatus.DRAFT.equals(owner.get(0).status())) {
            throw new ClaimNotDraftException();
        }
        java.math.BigDecimal lined = linesTotal(sheetId, id);
        if (lined != null && lined.compareTo(fields.amount()) != 0) {
            throw new InvalidSheetRequestException("This claim has lines: its amount is their total ("
                    + lined.toPlainString() + ").");
        }
        refuseBadCorrection(sheetId, owner.get(0).personId(), id, fields);
        refuseUsedRef(sheetId, id, fields.ref());
        int n = jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ?, corrects = ?, ext_ref = ?, tags = ?, edited_by = ? "
                + "WHERE id = ? AND sheet_id = ? AND status = ?",
                fields.amount(), Date.valueOf(fields.date()), fields.note(), fields.corrects(), fields.ref(), fields.tags(), user, id, sheetId,
                ClaimStatus.DRAFT);
        if (n != 1) {
            throw new ClaimNotDraftException();
        }
        markTagsUsed(sheetId, fields.tagList());
        return find(sheetId, id);
    }

    /** Whether the date lies in a soft-closed period: a claim added with its due-by there is a late entry. */
    private boolean inSoftClosed(String sheetId, java.time.LocalDate dueBy) {
        Integer soft = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND soft = TRUE "
                + "AND from_date <= ? AND to_date >= ?", Integer.class, sheetId, Date.valueOf(dueBy),
                Date.valueOf(dueBy));
        return soft != null && soft > 0;
    }

    /**
     * The due-by a claim of the person dated on the date would be fixed with if added now: the terms-th business
     * day after its date (skipping weekends and the sheet's holidays as they are now), the terms being the
     * person's own, else those of their grade, else the sheet's, each in force on the sheet's today.
     */
    public java.time.LocalDate dueByFor(String sheetId, long personId, java.time.LocalDate date) {
        return businessDaysAfter(sheetId, date, termsOn(sheetId, personId, sheets.today(sheetId)));
    }

    /** The terms-th business day after the date: weekends and the sheet's holidays are skipped. */
    public java.time.LocalDate businessDaysAfter(String sheetId, java.time.LocalDate date, int terms) {
        return holidays.businessDaysAfter(sheetId, date, terms);
    }

    /**
     * A holiday was added: every claim on the sheet that is not SETTLED or VOID and whose due-by is on or after
     * the holiday has its due-by worked out again from its date, with the terms it was fixed with, over the
     * holidays now on the sheet (a due-by a steward set directly stays as set). Answers how many due-bys moved.
     */
    public int refixDueBys(String sheetId, java.time.LocalDate holiday) {
        record Fixed(long id, java.time.LocalDate date, int terms, java.time.LocalDate dueBy) {
        }
        List<Fixed> fixed = jdbc.query("SELECT id, claim_date, due_terms, due_by FROM claim WHERE sheet_id = ? "
                + "AND status NOT IN (?, ?) AND due_by >= ? AND due_by_set = FALSE FOR UPDATE",
                (rs, i) -> new Fixed(rs.getLong(1), rs.getDate(2).toLocalDate(), rs.getInt(3),
                        rs.getDate(4).toLocalDate()),
                sheetId, ClaimStatus.SETTLED, ClaimStatus.VOID, Date.valueOf(holiday));
        int moved = 0;
        for (Fixed f : fixed) {
            java.time.LocalDate dueBy = businessDaysAfter(sheetId, f.date(), f.terms());
            if (!dueBy.equals(f.dueBy())) {
                jdbc.update("UPDATE claim SET due_by = ? WHERE id = ? AND sheet_id = ?", Date.valueOf(dueBy), f.id(),
                        sheetId);
                moved++;
            }
        }
        return moved;
    }

    /**
     * The due-by a claim dated on the date would get if added now for a person (not yet on the sheet) of the grade:
     * the terms in force on the sheet's today.
     */
    public java.time.LocalDate dueByForGrade(String sheetId, String grade, java.time.LocalDate date) {
        return businessDaysAfter(sheetId, date, settings.termsOf(sheetId, grade, sheets.today(sheetId)));
    }

    /** The name of a person on the sheet (as it is now). */
    public String personName(String sheetId, long personId) {
        return jdbc.queryForObject("SELECT name FROM person WHERE id = ? AND sheet_id = ?", String.class,
                personId, sheetId);
    }

    private static Claim claim(long id, long personId, ClaimFields fields, String status, String number,
            String due, String openedBy, boolean stated, String statedDue, long listed, String dueBy, boolean lateEntry, long addedSeq) {
        return new Claim(id, personId, fields.amount().setScale(2).toPlainString(), fields.date().toString(),
                fields.note(), status, number, due, openedBy, stated, statedDue, fields.corrects(), listed, dueBy, null, 0, null, List.of(), lateEntry, null, fields.ref(), fields.tags(), List.of(), null, addedSeq);
    }

    /**
     * A correction (negative amount) is refused unless the number it corrects is that of a SETTLED claim of
     * the same person on the sheet.
     */
    private void refuseBadCorrection(String sheetId, long personId, Long exceptId, ClaimFields fields)
            throws InvalidSheetRequestException {
        if (!fields.correction()) {
            return;
        }
        Integer n = fields.corrects() == null ? Integer.valueOf(0)
                : jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? "
                        + "AND number = ? AND status = ?", Integer.class, sheetId, personId, fields.corrects(),
                        ClaimStatus.SETTLED);
        if (n == null || n == 0) {
            throw new InvalidSheetRequestException(
                    "A correction must name the number of a settled claim of the same person.");
        }
        // a correction may not exceed what remains of its target: the target's amount less the corrections
        // already made against it (VOID or DELETED ones, and the claim being edited, left out)
        java.math.BigDecimal target = jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM claim "
                + "WHERE sheet_id = ? AND person_id = ? AND number = ? AND status = ?", java.math.BigDecimal.class,
                sheetId, personId, fields.corrects(), ClaimStatus.SETTLED);
        java.math.BigDecimal made = jdbc.queryForObject("SELECT COALESCE(SUM(ABS(amount)), 0) FROM claim "
                + "WHERE sheet_id = ? AND person_id = ? AND corrects = ? AND status NOT IN (?, ?) AND id <> ?",
                java.math.BigDecimal.class, sheetId, personId, fields.corrects(), ClaimStatus.VOID,
                ClaimStatus.DELETED, exceptId == null ? -1L : exceptId);
        java.math.BigDecimal remains = target.subtract(made);
        if (fields.amount().abs().compareTo(remains) > 0) {
            throw new InvalidSheetRequestException("A correction may not exceed what remains of the claim it corrects ("
                    + remains.max(java.math.BigDecimal.ZERO).setScale(2).toPlainString() + ").");
        }
    }

    /**
     * A reference already carried by a claim on the sheet (other than the one given), compared without
     * regard to case, is refused. A null reference is none.
     */
    public void refuseUsedRef(String sheetId, Long exceptId, String ref) throws InvalidSheetRequestException {
        if (ref == null) {
            return;
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND LOWER(ext_ref) = LOWER(?)"
                + (exceptId == null ? "" : " AND id <> " + exceptId.longValue()), Integer.class, sheetId, ref);
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException("The reference " + ref + " is already used on this sheet.");
        }
    }

    /** A claim's place in the order claims were added (Long.MAX_VALUE when the sheet has no such claim). */
    private long addedSeqOf(String sheetId, long id) {
        List<Long> seq = jdbc.queryForList("SELECT added_seq FROM claim WHERE id = ? AND sheet_id = ?", Long.class, id, sheetId);
        return seq.isEmpty() ? Long.MAX_VALUE : seq.get(0);
    }

    private long listedOf(String sheetId, long id) {
        return jdbc.queryForObject("SELECT listed FROM claim WHERE id = ? AND sheet_id = ?", Long.class, id, sheetId);
    }

    /** A move of a claim to another person: the claim as it was and as it is now. */
    public record Moved(Claim before, Claim after) {
    }

    /** The statuses a claim may be moved to another person from. */
    private static final java.util.Set<String> MOVABLE = java.util.Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN,
            ClaimStatus.PENDING);

    /**
     * Move a DRAFT, OPEN or PENDING claim on the sheet to another person on it. It keeps its date; a claim
     * still carrying a number given on opening (before numbering moved to settlement) takes the next number of
     * its sequence, any other stays unnumbered,
     * loses any figure a statement bound it to (live again) and is listed first under its new person.
     * Refused (nothing written) when there is no such claim or person, the person is its own, or its status
     * does not allow it.
     */
    public Moved move(String sheetId, long id, long toPersonId) throws InvalidSheetRequestException {
        return move(sheetId, id, toPersonId, false);
    }

    /**
     * As {@link #move(String, long, long)}; with samePerson, a claim already on the person is moved onto
     * them again (listed first, unbound from any statement) rather than refused.
     */
    public Moved move(String sheetId, long id, long toPersonId, boolean samePerson) throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        if (!MOVABLE.contains(claim.status())) {
            throw new InvalidSheetRequestException("Only a draft, open or pending claim can be moved to another person.");
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, toPersonId, sheetId);
        if (n == null || n == 0) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        if (!samePerson && toPersonId == claim.personId()) {
            throw new InvalidSheetRequestException("Choose another person to move the claim to.");
        }
        // a numbered claim takes the next number of the sequence it is numbered in; its old one is never reused.
        // a draft has no number and gets none
        String number = claim.number() == null ? null : nextNumber(sheetId, java.time.LocalDate.parse(claim.dueBy()));
        int updated = jdbc.update("UPDATE claim SET person_id = ?, number = ?, stated = FALSE, stated_due = NULL, "
                + "listed = NEXT VALUE FOR claim_listed_seq WHERE id = ? AND sheet_id = ? AND status = ?",
                toPersonId, number, id, sheetId, claim.status());
        if (updated != 1) {
            throw new InvalidSheetRequestException("Only a draft, open or pending claim can be moved to another person.");
        }
        return new Moved(withLog(sheetId, claim), find(sheetId, id));
    }

    /** A split: the claim as it was, as it is now (with the rest of its amount), and the new claim split off it. */
    public record Split(Claim before, Claim after, Claim split) {
    }

    /**
     * Split an amount off an OPEN claim on the sheet: the claim keeps the rest of its amount and loses any
     * figure a statement bound it to; a new OPEN claim with the amount, the same date and note, no
     * number (it is numbered when settled), opened by the user, with a due-by fixed now from the terms in force on the sheet's today, splits from it.
     * Refused (nothing written) when there is no such claim, it is not OPEN or is deferred, the amount is not
     * more than 0 and less than its amount, or the user's role may not open a claim.
     */
    /** The due-by a claim split off the claim now takes: its date plus the terms in force on the sheet's today. */
    public java.time.LocalDate splitDueBy(String sheetId, Claim claim) {
        int terms = termsOn(sheetId, claim.personId(), sheets.today(sheetId));
        return businessDaysAfter(sheetId, java.time.LocalDate.parse(claim.date()), terms);
    }

    public Split split(String sheetId, long id, java.math.BigDecimal amount, String user)
            throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        String refusal = "Only an open claim can be split.";
        if (!ClaimStatus.OPEN.equals(claim.status())) {
            throw new InvalidSheetRequestException(refusal);
        }
        if (claim.deferredOn(sheets.today(sheetId).toString())) {
            throw new InvalidSheetRequestException("This claim is deferred until " + claim.deferredUntil()
                    + ": it cannot be split.");
        }
        java.math.BigDecimal whole = new java.math.BigDecimal(claim.amount());
        if (amount.signum() <= 0 || amount.compareTo(whole) >= 0) {
            throw new InvalidSheetRequestException("Split off an amount more than 0.00 and less than the claim's ("
                    + claim.amount() + ").");
        }
        if (!settings.allowed(sheetId, user, "open")) {
            throw new InvalidSheetRequestException("Your role (" + settings.role(sheetId, user)
                    + ") may not open a claim, so it may not split one.");
        }
        java.math.BigDecimal rest = whole.subtract(amount).setScale(2);
        int n = jdbc.update("UPDATE claim SET amount = ?, stated = FALSE, stated_due = NULL "
                + "WHERE id = ? AND sheet_id = ? AND status = ?", rest, id, sheetId, ClaimStatus.OPEN);
        if (n != 1) {
            throw new InvalidSheetRequestException(refusal);
        }
        java.time.LocalDate date = java.time.LocalDate.parse(claim.date());
        int terms = termsOn(sheetId, claim.personId(), sheets.today(sheetId)); // created now: today's terms
        java.time.LocalDate dueBy = splitDueBy(sheetId, claim);
        String number = null; // a claim split off is unnumbered until it is settled
        boolean lateEntry = inSoftClosed(sheetId, dueBy);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, due_by, status, number, "
                            + "opened_by, split_from, late_entry, tags, due_terms, added_seq) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, claim.personId());
            ps.setBigDecimal(3, amount.setScale(2));
            ps.setDate(4, Date.valueOf(date));
            ps.setString(5, claim.note());
            ps.setDate(6, Date.valueOf(dueBy));
            ps.setString(7, ClaimStatus.OPEN);
            ps.setString(8, number);
            ps.setString(9, user);
            ps.setString(10, claim.number());
            ps.setBoolean(11, lateEntry);
            ps.setString(12, claim.tags()); // a claim split off carries the original's tags
            ps.setInt(13, terms);
            ps.setLong(14, claim.addedSeq()); // a claim split off was on the sheet as long as the original
            return ps;
        }, keys);
        long newId = keys.getKey().longValue();
        Claim split = find(sheetId, newId);
        log(sheetId, split, user);
        return new Split(withLog(sheetId, claim), find(sheetId, id), find(sheetId, newId));
    }

    /**
     * Transfer every claim of a person on the sheet to a person on another sheet, then remove them (with their
     * logs, comments, void reasons and locks) from this sheet. Each keeps its status, dates, note, frozen figure,
     * tags, proofs, log and any figure a statement bound it to, listed in the same order; its reference
     * and settle batch are not carried. Each that had a number takes the next number of the other sheet, in the
     * order they were opened (by the sheet's today when each was opened, then by the order they were added); a
     * correction or split naming a number carried with them names its new number.
     */
    public void transfer(String sheetId, long personId, String toSheet, long toPersonId) {
        record Moving(long id, String number, java.time.LocalDate dueBy, java.time.LocalDate openedOn, String tags) {
        }
        List<Moving> moving = jdbc.query("SELECT c.id, c.number, c.due_by, (SELECT MIN(l.log_date) FROM claim_log l"
                + " WHERE l.sheet_id = c.sheet_id AND l.claim_id = c.id AND l.status = ?), c.claim_date, c.tags"
                + " FROM claim c WHERE c.sheet_id = ? AND c.person_id = ? ORDER BY c.listed, c.id",
                (rs, i) -> new Moving(rs.getLong(1), rs.getString(2), rs.getDate(3).toLocalDate(),
                        (rs.getDate(4) != null ? rs.getDate(4) : rs.getDate(5)).toLocalDate(), rs.getString(6)),
                ClaimStatus.OPEN, sheetId, personId);
        // numbers on the other sheet, in the order the claims were opened, then added
        java.util.Map<String, String> numbers = new java.util.HashMap<>();
        java.util.Map<Long, String> numberOf = new java.util.HashMap<>();
        moving.stream().filter(m -> m.number() != null)
                .sorted(java.util.Comparator.comparing(Moving::openedOn).thenComparingLong(Moving::id))
                .forEach(m -> {
                    String next = nextNumber(toSheet, m.dueBy());
                    numbers.put(m.number(), next);
                    numberOf.put(m.id(), next);
                });
        for (Moving m : moving) {
            GeneratedKeyHolder keys = new GeneratedKeyHolder();
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, status, number, settled_due,"
                                + " opened_by, stated, stated_due, corrects, due_by, deferred_until, proofs, split_from,"
                                + " late_entry, reminded_on, ext_ref, tags, edited_by, settle_batch, due_terms, proof_photos, due_by_set)"
                                + " SELECT ?, ?, amount, claim_date, note, status, ?, settled_due, opened_by, stated, stated_due,"
                                + " corrects, due_by, deferred_until, proofs, split_from, late_entry, reminded_on, NULL,"
                                + " tags, edited_by, NULL, due_terms, proof_photos, due_by_set FROM claim WHERE id = ? AND sheet_id = ?",
                        new String[] { "ID" });
                ps.setString(1, toSheet);
                ps.setLong(2, toPersonId);
                ps.setString(3, numberOf.get(m.id()));
                ps.setLong(4, m.id());
                ps.setString(5, sheetId);
                return ps;
            }, keys);
            long newId = keys.getKey().longValue();
            // a correction or split naming a number that moved with them names its new number
            List<String[]> refs = jdbc.query("SELECT corrects, split_from FROM claim WHERE id = ?",
                    (rs, i) -> new String[] { rs.getString(1), rs.getString(2) }, newId);
            if (!refs.isEmpty()) {
                String corrects = refs.get(0)[0];
                String splitFrom = refs.get(0)[1];
                jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ?",
                        corrects == null ? null : numbers.getOrDefault(corrects, corrects),
                        splitFrom == null ? null : numbers.getOrDefault(splitFrom, splitFrom), newId);
            }
            for (Object[] line : jdbc.query("SELECT status, by_user, log_date, due FROM claim_log"
                    + " WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                    (rs, i) -> new Object[] { rs.getString(1), rs.getString(2), rs.getDate(3), rs.getString(4) },
                    sheetId, m.id())) {
                jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, log_date, due) VALUES (?, ?, ?, ?, ?, ?)",
                        toSheet, newId, line[0], line[1], line[2], line[3]);
            }
            for (Object[] line : jdbc.query("SELECT by_user, comment_date, text FROM claim_comment"
                    + " WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                    (rs, i) -> new Object[] { rs.getString(1), rs.getDate(2), rs.getString(3) }, sheetId, m.id())) {
                jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, comment_date, text) VALUES (?, ?, ?, ?, ?)",
                        toSheet, newId, line[0], line[1], line[2]);
            }
            jdbc.update("INSERT INTO claim_void_reason (sheet_id, claim_id, reason) SELECT ?, ?, reason"
                    + " FROM claim_void_reason WHERE sheet_id = ? AND claim_id = ?", toSheet, newId, sheetId, m.id());
            jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit) SELECT ?, ?, label, qty, unit"
                    + " FROM claim_line WHERE sheet_id = ? AND claim_id = ? ORDER BY id", toSheet, newId, sheetId, m.id());
            if (m.tags() != null && !m.tags().isEmpty()) {
                markTagsUsed(toSheet, java.util.Arrays.stream(m.tags().split(",")).map(String::trim)
                        .filter(t -> !t.isEmpty()).toList());
            }
        }
        for (Moving m : moving) {
            jdbc.update("DELETE FROM claim_log WHERE sheet_id = ? AND claim_id = ?", sheetId, m.id());
            jdbc.update("DELETE FROM claim_comment WHERE sheet_id = ? AND claim_id = ?", sheetId, m.id());
            jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND claim_id = ?", sheetId, m.id());
            jdbc.update("DELETE FROM claim_line WHERE sheet_id = ? AND claim_id = ?", sheetId, m.id());
            jdbc.update("DELETE FROM claim_void_reason WHERE sheet_id = ? AND claim_id = ?", sheetId, m.id());
            jdbc.update("DELETE FROM claim_lock WHERE sheet_id = ? AND claim_id = ?", sheetId, m.id());
        }
        jdbc.update("DELETE FROM claim WHERE sheet_id = ? AND person_id = ?", sheetId, personId);
    }

    /** Record the tags as used on the sheet: every tag ever used is kept. */
    private void markTagsUsed(String sheetId, List<String> tags) {
        for (String tag : tags) {
            jdbc.update("MERGE INTO claim_tag_used (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, tag);
        }
    }

    /** Every tag ever used on the sheet, sorted. */
    public List<String> tagsUsed(String sheetId) {
        return jdbc.queryForList("SELECT tag FROM claim_tag_used WHERE sheet_id = ? ORDER BY tag", String.class, sheetId);
    }

    /** Remove every claim (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM claim_log");
        jdbc.update("DELETE FROM claim_comment");
        jdbc.update("DELETE FROM claim_share");
        jdbc.update("DELETE FROM claim_line");
        jdbc.update("DELETE FROM claim");
        jdbc.update("DELETE FROM claim_tag_used");
        jdbc.update("DELETE FROM claim_number_seq");
        jdbc.update("DELETE FROM claim_fy_seq");
    }
}
