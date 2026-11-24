package net.officefloor.hq.app.claim;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** A claim of a person on a sheet: an amount (negative only for a correction), a date, a note (may be empty) and a status. */
@Entity
@Table(name = "claim")
public class Claim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    /** For a cloned claim, the key of the claim it was cloned from (null: its own id is its key). */
    @Column(name = "added_key")
    private Long addedKey;

    @Column(name = "person_id", nullable = false)
    private Long personId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "claim_date", nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private String note;

    @Column(nullable = false)
    private String status;

    /** Given when the claim is settled or approved (the tree's next number in its fiscal year, <FY>-<n> (earlier ones a plain n), or under period numbering <period>-<n> / X-<n>); null for a draft (a voided claim keeps it). */
    @Column(name = "claim_number")
    private String number;

    /** The due fixed when the claim was settled; null when not settled or settled with no rate. */
    @Column(name = "settled_due", precision = 14, scale = 2)
    private BigDecimal settledDue;

    /** The user who opened the claim; null for a draft or a voided claim. */
    @Column(name = "opened_by")
    private String openedBy;

    /** The user who last edited the claim (claim form or amount entry); null when never edited. */
    @Column(name = "edited_by")
    private String editedBy;

    /** Whether the person's last statement bound the claim to {@link #statedDue}. */
    @Column(nullable = false)
    private boolean stated;

    /** The figure the claim was bound to by a statement; null when unbound or bound to n/a. */
    @Column(name = "stated_due", precision = 14, scale = 2)
    private BigDecimal statedDue;

    /** Whether {@link #statedDue} is the due as shown when bound (late charge and floor included,
     *  shown as it is); false for an older binding of the rate figure alone. */
    @Column(name = "stated_shown", nullable = false)
    private boolean statedShown;

    /** For a correction (a negative amount): the number of the SETTLED claim of the same person it
     *  corrects; null for any other claim. */
    @Column(name = "corrects")
    private String corrects;

    /** For a correction: the date of the claim it corrects (it rounds by that date); null otherwise. */
    @Column(name = "corrects_date")
    private LocalDate correctsDate;

    /** Where the claim is listed under its person (newest first): given by the store when the claim
     *  is added, and again when it is moved to another person. */
    @Column(name = "listed", insertable = false, updatable = false)
    private Long listed;

    /** The claim's due-by: fixed when the claim is created, from the terms (the person's own, else
     *  their grade's, else the sheet's) in force on the day it is created (the sheet's today then); it changes later only when a holiday is added on or before it (see ApplyHoliday), or when a steward sets it directly (see ApplyDueBy), after which it stays as set. */
    @Column(name = "due_by")
    private LocalDate dueBy;

    /** The terms (business days after its date) the due-by was fixed with; null when not recorded. */
    @Column(name = "due_terms")
    private Integer dueTerms;

    /** The bulk-settle batch that settled the claim (to SETTLED or PENDING); null when none did. */
    @Column(name = "batch")
    private Integer batch;

    /** The claim's status log: one line per status it has had, oldest first (see {@link ClaimLog}). */
    @Column(name = "status_log", nullable = false, length = 1000000)
    private String statusLog = "";

    /** The date the claim is deferred until (set while OPEN, to a date after the sheet's today then);
     *  null when never deferred. See {@link #isDeferredOn}. */
    @Column(name = "deferred_until")
    private LocalDate deferredUntil;

    /** The last sheet-today a reminder was written for the claim; null when never reminded. */
    /** The claim's external reference (trimmed); null when none. No two claims of a sheet share
     *  one, compared without regard to case (see {@link ClaimRefs}). */
    @Column(name = "ref")
    private String ref;

    public String getRef() {
        return ref;
    }

    public void setRef(String ref) {
        this.ref = ref;
    }

    /** The sheet of the plan the claim was generated from; null when no plan made it. */
    @Column(name = "plan_sheet")
    private String planSheet;

    /** The seq (on {@link #planSheet}) of the plan the claim was generated from; null when no plan made it. */
    @Column(name = "plan_seq")
    private Integer planSeq;

    public String getPlanSheet() {
        return planSheet;
    }

    public Integer getPlanSeq() {
        return planSeq;
    }

    /** Record the plan (its sheet and seq) that generated the claim. */
    public void setPlan(String planSheet, Integer planSeq) {
        this.planSheet = planSheet;
        this.planSeq = planSeq;
    }

    /** The claim's tags, sorted and comma separated (see {@link ClaimTags}); null when none. */
    @Column(name = "tags")
    private String tags;

    /** The people the claim is shared with: one "<person id> <share>" line each, in the order added
     *  (see {@link ClaimShare}); null when none. */
    @Column(name = "shares", length = 4000)
    private String shares;

    /** The claim's holders, in the order added (empty when none). */
    public java.util.List<ClaimShare> getShares() {
        return shares == null || shares.isBlank() ? java.util.List.of()
                : java.util.Arrays.stream(shares.split("\n")).filter(l -> !l.isBlank()).map(ClaimShare::parse).toList();
    }

    /** Add a holder to the claim. */
    public void addShare(ClaimShare share) {
        shares = shares == null || shares.isBlank() ? share.line() : shares + "\n" + share.line();
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    /** The reason the claim was voided with, from the sheet's list; null when none was given. */
    @Column(name = "void_reason")
    private String voidReason;

    public String getVoidReason() {
        return voidReason;
    }

    public void setVoidReason(String voidReason) {
        this.voidReason = voidReason;
    }

    /** Whether the claim has been escalated (at most once ever). */
    @Column(name = "escalated", nullable = false)
    private boolean escalated;

    public boolean isEscalated() {
        return escalated;
    }

    public void setEscalated(boolean escalated) {
        this.escalated = escalated;
    }

    /** Whether a steward has waived the claim's late charge (it bears none from then on). */
    @Column(name = "waived", nullable = false)
    private boolean waived;

    public boolean isWaived() {
        return waived;
    }

    public void setWaived(boolean waived) {
        this.waived = waived;
    }

    /** Whether the claim is held: it then leaves every live total as a held person's claims do
     *  (unless a statement binds its figure). */
    @Column(name = "held", nullable = false)
    private boolean held;

    /** Whether a steward set the due-by directly: it then stays as set (a holiday does not move it). */
    @Column(name = "due_by_set", nullable = false)
    private boolean dueBySet;

    public boolean isDueBySet() {
        return dueBySet;
    }

    public void setDueBySet(boolean dueBySet) {
        this.dueBySet = dueBySet;
    }

    public boolean isHeld() {
        return held;
    }

    public void setHeld(boolean held) {
        this.held = held;
    }

    /** The sheet's today when the claim last went to REVIEW (null: never). */
    @Column(name = "review_day")
    private LocalDate reviewDay;

    public LocalDate getReviewDay() {
        return reviewDay;
    }

    public void setReviewDay(LocalDate reviewDay) {
        this.reviewDay = reviewDay;
    }

    /** The sheet's today when the claim last went to PENDING (null: never). */
    @Column(name = "pending_day")
    private LocalDate pendingDay;

    public LocalDate getPendingDay() {
        return pendingDay;
    }

    public void setPendingDay(LocalDate pendingDay) {
        this.pendingDay = pendingDay;
    }

    /** The user a steward assigned the REVIEW claim to (null: nobody). */
    @Column(name = "review_assigned")
    private String reviewAssigned;

    public String getReviewAssigned() {
        return reviewAssigned;
    }

    public void setReviewAssigned(String reviewAssigned) {
        this.reviewAssigned = reviewAssigned;
    }

    @Column(name = "reminded_on")
    private LocalDate remindedOn;

    public LocalDate getRemindedOn() {
        return remindedOn;
    }

    public void setRemindedOn(LocalDate remindedOn) {
        this.remindedOn = remindedOn;
    }

    /** True when the claim was added while the period containing its due-by was soft-closed. */
    @Column(name = "late_entry", nullable = false)
    private boolean lateEntry;

    public boolean isLateEntry() {
        return lateEntry;
    }

    public void setLateEntry(boolean lateEntry) {
        this.lateEntry = lateEntry;
    }

    /** For a claim split off another: the number of the claim it was split from; null otherwise. */
    @Column(name = "split_from")
    private String splitFrom;

    public String getSplitFrom() {
        return splitFrom;
    }

    public void setSplitFrom(String splitFrom) {
        this.splitFrom = splitFrom;
    }

    /** The user whose open editor locks the claim for everyone else; null when not locked. */
    @Column(name = "locked_by")
    private String lockedBy;

    public String getLockedBy() {
        return lockedBy;
    }

    public void setLockedBy(String lockedBy) {
        this.lockedBy = lockedBy;
    }

    /** Whether the claim is locked by a user other than {@code user}. */
    public boolean isLockedByOther(String user) {
        return lockedBy != null && !lockedBy.equals(user);
    }

    /** How many proofs the claim has (raised by one at a time). */
    @Column(name = "proofs", nullable = false)
    private int proofs;

    public int getProofs() {
        return proofs;
    }

    /** How many receipt proofs the claim has. */
    @Column(name = "proof_receipts", nullable = false)
    private int proofReceipts;

    /** How many photo proofs the claim has. */
    @Column(name = "proof_photos", nullable = false)
    private int proofPhotos;

    public int getProofReceipts() {
        return proofReceipts;
    }

    public int getProofPhotos() {
        return proofPhotos;
    }

    /** How many proofs of {@code kind} (receipt or photo) the claim has. */
    public int proofsOf(String kind) {
        return ProofKind.PHOTO.equals(kind) ? proofPhotos : ProofKind.RECEIPT.equals(kind) ? proofReceipts : 0;
    }

    /** Raise the proofs count, and that of {@code kind} (receipt or photo), by one. */
    public void addProof(String kind) {
        if (ProofKind.PHOTO.equals(kind)) {
            proofPhotos++;
        } else {
            proofReceipts++;
        }
        addProof();
    }

    /** Raise the proofs count by one. */
    public void addProof() {
        proofs++;
    }

    /** The claim's comments, oldest first, one per line: "<user> on <date>: <text>"; '' when none. */
    @Column(name = "comments", nullable = false, length = 1000000)
    private String comments = "";

    /** The claim's comments, oldest first: "<user> on <date>: <text>". */
    public java.util.List<String> getComments() {
        return comments == null || comments.isEmpty() ? java.util.List.of() : java.util.List.of(comments.split("\n"));
    }

    /** Add a comment line ("<user> on <date>: <text>") to the end of the claim's comments. */
    public void addComment(String line) {
        comments = comments == null || comments.isEmpty() ? line : comments + "\n" + line;
    }

    /** The claim's lines, oldest first, one per line: "<qty>|<unit>|<label>"; '' when none. */
    @Column(name = "claim_lines", nullable = false, length = 1000000)
    private String lines = "";

    /** The claim's lines, oldest first. */
    public java.util.List<ClaimLine> getLines() {
        return lines == null || lines.isEmpty() ? java.util.List.of()
                : java.util.Arrays.stream(lines.split("\n")).map(ClaimLine::parse).toList();
    }

    /** Whether the claim has lines (its amount is then their amounts added up). */
    public boolean hasLines() {
        return lines != null && !lines.isEmpty();
    }

    /** Add a line to the end of the claim's lines; its amount becomes the lines' amounts added up. */
    public void addLine(ClaimLine line) {
        lines = hasLines() ? lines + "\n" + line.stored() : line.stored();
        amount = getLines().stream().map(ClaimLine::total).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    protected Claim() {
    }

    public Claim(String sheetId, Long personId, BigDecimal amount, LocalDate date, String note, String corrects) {
        this.sheetId = sheetId;
        this.corrects = corrects;
        this.personId = personId;
        this.amount = amount;
        this.date = date;
        this.note = note;
        this.status = ClaimStatus.DRAFT.name();
    }

    /** The claim's status log lines, oldest first. */
    public java.util.List<String> getStatusLog() {
        return statusLog == null || statusLog.isEmpty() ? java.util.List.of() : java.util.List.of(statusLog.split("\n"));
    }

    /** The sheet's today on which the claim was created (its status log's first line), else its date. */
    public java.time.LocalDate createdOn() {
        java.util.List<String> log = getStatusLog();
        if (!log.isEmpty()) {
            java.util.regex.Matcher m = LOG_LINE.matcher(log.get(0));
            if (m.matches()) {
                return java.time.LocalDate.parse(m.group(2));
            }
        }
        return date;
    }

    /** The sheet's today on which the claim was last settled (its status log's last SETTLED line), or null. */
    public java.time.LocalDate settledOn() {
        return lastLoggedOn(ClaimStatus.SETTLED);
    }

    /** The sheet-today of the status log's last line for {@code status} (null: none). */
    public java.time.LocalDate lastLoggedOn(ClaimStatus status) {
        java.util.List<String> log = getStatusLog();
        for (int i = log.size() - 1; i >= 0; i--) {
            java.util.regex.Matcher m = LOG_LINE.matcher(log.get(i));
            if (m.matches() && status.name().equals(m.group(1))) {
                return java.time.LocalDate.parse(m.group(2));
            }
        }
        return null;
    }

    /** Whether the claim is VOID and was SETTLED just before it was voided (per its status log). */
    public boolean voidedFromSettled() {
        java.util.List<String> log = getStatusLog();
        return getStatus() == ClaimStatus.VOID && log.size() >= 2 && log.get(log.size() - 2).startsWith("SETTLED ");
    }

    private static final java.util.regex.Pattern LOG_LINE = java.util.regex.Pattern
            .compile("(\\S+) by .* on (\\d{4}-\\d{2}-\\d{2}) due=.*");

    /** Add a line to the end of the claim's status log. */
    public void appendStatusLog(String line) {
        statusLog = statusLog == null || statusLog.isEmpty() ? line : statusLog + "\n" + line;
    }

    public LocalDate getDueBy() {
        return dueBy;
    }

    public void setDueBy(LocalDate dueBy) {
        this.dueBy = dueBy;
    }

    public Integer getDueTerms() {
        return dueTerms;
    }

    public void setDueTerms(Integer dueTerms) {
        this.dueTerms = dueTerms;
    }

    public Integer getBatch() {
        return batch;
    }

    public void setBatch(Integer batch) {
        this.batch = batch;
    }

    /** The order in which the claim was added, compared with a forward-only rate's
     *  {@code forwardAfter}: its id, or for a clone the key of its original; null while unsaved. */
    public Long getAddedKey() {
        return addedKey != null ? addedKey : id;
    }

    public Long getId() {
        return id;
    }

    public String getSheetId() {
        return sheetId;
    }

    public Long getPersonId() {
        return personId;
    }

    /** Move the claim to another sheet (with its person). */
    public void setSheetId(String sheetId) {
        this.sheetId = sheetId;
    }

    /** Move the claim to another person on the sheet. */
    public void setPersonId(Long personId) {
        this.personId = personId;
    }

    public Long getListed() {
        return listed;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCorrects() {
        return corrects;
    }

    public void setCorrects(String corrects) {
        this.corrects = corrects;
    }

    public LocalDate getCorrectsDate() {
        return correctsDate;
    }

    public void setCorrectsDate(LocalDate correctsDate) {
        this.correctsDate = correctsDate;
    }

    /** The date that decides how the claim rounds: for a correction, the date of the claim it
     *  corrects; else its own date. */
    public LocalDate roundingDate() {
        return correctsDate != null ? correctsDate : date;
    }

    /** How the claim's live figures round: by the sheet's rounding mode in force on its rounding
     *  date when one is; else under the sheet's policy date (in force: the sheet's today when none is
     *  set): half up when dated before it, else half to even. */
    public java.math.RoundingMode roundingMode(net.officefloor.hq.app.sheet.Sheet sheet) {
        java.math.RoundingMode set = sheet.roundingModeOn(roundingDate());
        return set != null ? set : roundingMode(sheet.policyDateInForce());
    }

    /** How the claim's live figures round under the sheet's {@code policyDate} alone. */
    public java.math.RoundingMode roundingMode(LocalDate policyDate) {
        return policyDate != null && roundingDate().isBefore(policyDate) ? java.math.RoundingMode.HALF_UP
                : java.math.RoundingMode.HALF_EVEN;
    }

    /** Whether the claim is a correction: its amount is negative (no floor, no late charge). */
    public boolean isCorrection() {
        return amount.signum() < 0;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public ClaimStatus getStatus() {
        return ClaimStatus.valueOf(status);
    }

    public void setStatus(ClaimStatus status) {
        this.status = status.name();
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public BigDecimal getSettledDue() {
        return settledDue;
    }

    public void setSettledDue(BigDecimal settledDue) {
        this.settledDue = settledDue;
    }

    public String getOpenedBy() {
        return openedBy;
    }

    public void setOpenedBy(String openedBy) {
        this.openedBy = openedBy;
    }

    public String getEditedBy() {
        return editedBy;
    }

    public void setEditedBy(String editedBy) {
        this.editedBy = editedBy;
    }

    public boolean isStated() {
        return stated;
    }

    public BigDecimal getStatedDue() {
        return statedDue;
    }

    /** Whether the claim is bound to its due as shown (see {@link #bindShown}). */
    public boolean isStatedShown() {
        return stated && statedShown;
    }

    /** Bind the claim to a statement's due as shown, late charge included (null for n/a): while
     *  bound it shows and totals that figure, its late charge no longer following the sheet's today. */
    public void bindShown(BigDecimal due) {
        this.stated = true;
        this.statedDue = due;
        this.statedShown = true;
    }

    /** Leave the claim unbound: its figure is live again. */
    public void unbind() {
        this.stated = false;
        this.statedDue = null;
        this.statedShown = false;
    }

    /** Whether the claim's figure is bound by a statement now: it is stated (a PENDING claim too,
     *  which shows and totals the bound figure like any other claim that counts). */
    public boolean isBound() {
        return stated;
    }

    public LocalDate getDeferredUntil() {
        return deferredUntil;
    }

    public void setDeferredUntil(LocalDate deferredUntil) {
        this.deferredUntil = deferredUntil;
    }

    /** Whether the claim is deferred on {@code today}: it is deferred until a date after {@code today}
     *  and no statement binds it (it then counts in no total, is not overdue, cannot be settled and is
     *  left unbound by a statement); from that date on it is a claim like any other. A claim a statement
     *  binds when it is deferred stays in the totals and counts, and can be settled, while bound: the
     *  deferral takes effect only once the binding ends (the statement is cancelled, or the next
     *  statement leaves it unbound), then for a claim settled (or made PENDING) while bound too. */
    public boolean isDeferredOn(LocalDate today) {
        return deferredUntil != null && today != null && getStatus().counts() && !isBound()
                && today.isBefore(deferredUntil);
    }

    /** Whether the claim counts toward claimed, due-total and every total. */
    public boolean counts() {
        return getStatus().counts();
    }

    /** Whether the claim counts toward live totals for its {@code person} on the sheet's {@code today}:
     *  a deferred claim counts in none; every OPEN or PENDING claim counts in none, unless a statement binds it,
     *  once the person's retirement date is reached on {@code today}. A hold (the claim's own or one of the
     *  person's) does not take a claim out of any total: it only takes the person out of the pool cuts. */
    public boolean countsFor(net.officefloor.hq.app.person.Person person, LocalDate today) {
        return !isDeferredOn(today)
                && getStatus().countsFor(person.retiredOn(today) && !isBound());
    }

    /** Whether the claim counts toward claimed (and so the claimed-total) for its {@code person} on
     *  the sheet's {@code today}: as {@link #countsFor}, except that a hold (the claim's own or one of
     *  the person's) does not take it out; a deferred claim and, once the person's retirement date is
     *  reached, an unbound OPEN or PENDING claim still count in none. */
    public boolean countsInClaimedFor(net.officefloor.hq.app.person.Person person, LocalDate today) {
        return !isDeferredOn(today) && getStatus().countsFor(person.retiredOn(today) && !isBound());
    }

    /** A copy of this claim on the sheet {@code sheetId} under the person {@code personId}, for a
     *  clone: its status, figures, dates, note and logs kept; unbound (statements are not copied),
     *  unlocked, and numbered by the caller. */
    public Claim cloneTo(String sheetId, Long personId) {
        Claim copy = new Claim(sheetId, personId, amount, date, note, corrects);
        copy.status = status;
        copy.number = number;
        copy.settledDue = settledDue;
        copy.openedBy = openedBy;
        copy.editedBy = editedBy;
        copy.correctsDate = correctsDate;
        copy.dueBy = dueBy;
        copy.dueTerms = dueTerms;
        copy.batch = batch;
        copy.statusLog = statusLog;
        copy.deferredUntil = deferredUntil;
        copy.ref = ref;
        copy.tags = tags;
        copy.voidReason = voidReason;
        copy.remindedOn = remindedOn;
        copy.escalated = escalated;
        copy.waived = waived;
        copy.held = held;
        copy.dueBySet = dueBySet;
        copy.reviewDay = reviewDay;
        copy.pendingDay = pendingDay;
        copy.reviewAssigned = reviewAssigned;
        copy.lateEntry = lateEntry;
        copy.splitFrom = splitFrom;
        copy.proofs = proofs;
        copy.proofReceipts = proofReceipts;
        copy.proofPhotos = proofPhotos;
        copy.comments = comments;
        copy.lines = lines;
        copy.addedKey = getAddedKey();
        return copy;
    }
}
