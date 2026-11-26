package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import org.springframework.stereotype.Service;

/**
 * Writes the audit record of each change to a sheet: the event, then {@code sheet=} and {@code by=},
 * then the event's fields. Called only once a change has been stored, so a refused change writes nothing.
 */
@Service
public class SheetAudit {

    /** The request header carrying the signed-in user's name. */
    public static final String USER_HEADER = "X-User";

    /** Lines that only report figures: they never say whom a delegated steward acted for. */
    private static final java.util.Set<String> REPORTS = java.util.Set.of("ROLLUP", "TOTALS", "ALERT");

    private final Audit audit;
    private final SheetRepository repository;

    public SheetAudit(Audit audit, SheetRepository repository) {
        this.audit = audit;
        this.repository = repository;
    }

    /** DELEGATED: a steward delegated the steward role to a user from a date to a date, inclusive. */
    public void delegated(String sheetId, String user, String name, LocalDate from, LocalDate to) {
        record("DELEGATED", sheetId, user, "user=" + name + " from=" + from + " to=" + to);
    }

    /** PLAN_ADDED: a plan was added to a person: its amount (two decimals), start, every N days (or
     *  day=, the day of the month, for a monthly plan) and end; then, when it names a
     *  descendant sheet its claims go to, sheet=<id>. */
    public void planAdded(String sheetId, String user, String name, BigDecimal amount, LocalDate start, Integer every,
            Integer day, LocalDate end, String targetSheet) {
        record("PLAN_ADDED", sheetId, user, "name=" + name + " amount=" + amount.setScale(2).toPlainString() + " start="
                + start + (day != null ? " day=" + day : " every=" + every) + " end=" + end
                + (targetSheet != null ? " sheet=" + targetSheet : ""));
    }

    /** PLAN_CHANGED: a person's plan, named by its start, had its amount changed to {@code amount} (two decimals). */
    public void planChanged(String sheetId, String user, String name, LocalDate start, BigDecimal amount) {
        record("PLAN_CHANGED", sheetId, user, "name=" + name + " start=" + start + " amount="
                + amount.setScale(2).toPlainString());
    }

    /** PLAN_PAUSED: a person's plan, named by its start, was paused. */
    public void planPaused(String sheetId, String user, String name, LocalDate start) {
        record("PLAN_PAUSED", sheetId, user, "name=" + name + " start=" + start);
    }

    /** PLAN_RESUMED: a person's paused plan, named by its start, was resumed. */
    public void planResumed(String sheetId, String user, String name, LocalDate start) {
        record("PLAN_RESUMED", sheetId, user, "name=" + name + " start=" + start);
    }

    /** POOL_ADDED: a pool was added to the sheet. */
    public void poolAdded(String sheetId, String user, String name) {
        record("POOL_ADDED", sheetId, user, "name=" + name);
    }

    /** POOL_MEMBER_ADDED: a person, or another pool (name is its name), was added to a pool with a share (two decimals),
     *  then from=<date> and to=<date> when given. */
    public void poolMemberAdded(String sheetId, String user, String pool, String name, String share,
            java.time.LocalDate from, java.time.LocalDate to) {
        record("POOL_MEMBER_ADDED", sheetId, user, "pool=" + pool + " name=" + name + " share=" + share
                + (from != null ? " from=" + from : "") + (to != null ? " to=" + to : ""));
    }

    /** CREW_ADDED: a crew was added to the sheet with its lead. */
    public void crewAdded(String sheetId, String user, String name, String lead) {
        record("CREW_ADDED", sheetId, user, "name=" + name + " lead=" + lead);
    }

    /** CREW_MEMBER_ADDED: a person was added to a crew. */
    public void crewMemberAdded(String sheetId, String user, String crew, String name) {
        record("CREW_MEMBER_ADDED", sheetId, user, "crew=" + crew + " name=" + name);
    }

    /** SHEET_CLONE_MADE on the sheet cloned: {@code to=} the sheet the clone was made on. */
    public void sheetCloneMade(String sheetId, String user, String to) {
        record("SHEET_CLONE_MADE", sheetId, user, "to=" + to);
    }

    /** SHEET_CLONED on the clone: {@code from=} the sheet it was cloned from. */
    public void sheetCloned(String sheetId, String user, String from) {
        record("SHEET_CLONED", sheetId, user, "from=" + from);
    }

    /** SHEET_ARCHIVED: a steward archived the sheet. */
    public void sheetArchived(String sheetId, String user) {
        record("SHEET_ARCHIVED", sheetId, user, "");
    }

    /** {@code terms}: the person's own terms, null when none (then left off the record). */
    public void personAdded(String sheetId, String user, String name, String grade, Integer terms, String contact) {
        record("PERSON_ADDED", sheetId, user, "name=" + name + " grade=" + grade + (terms == null ? "" : " terms=" + terms)
                + (contact == null ? "" : " contact=" + contact));
    }

    /** {@code terms}, {@code contact}: the person's terms and contact as changed by the edit ("" when cleared), null when
     *  unchanged (left off). */
    public void personEdited(String sheetId, String user, String name, String grade, String terms, String contact) {
        record("PERSON_EDITED", sheetId, user, "name=" + name + " grade=" + grade + (terms == null ? "" : " terms=" + terms)
                + (contact == null ? "" : " contact=" + contact));
    }

    public void personRetired(String sheetId, String user, String name, LocalDate from) {
        record("PERSON_RETIRED", sheetId, user, "name=" + name + " from=" + from);
    }

    /** PERSON_UNRETIRED: a retired person was unretired on the sheet's today. */
    public void personUnretired(String sheetId, String user, String name, LocalDate on) {
        record("PERSON_UNRETIRED", sheetId, user, "name=" + name + " on=" + on);
    }

    /** PERSON_MERGED: a person was merged into another and left the sheet. */
    public void personMerged(String sheetId, String user, String from, String into) {
        record("PERSON_MERGED", sheetId, user, "from=" + from + " into=" + into);
    }

    /** PERSON_MERGE_UNDONE: the last merge into a person was undone; {@code name=} the person restored,
     *  {@code from=} the person they had been merged into. */
    public void personMergeUndone(String sheetId, String user, String name, String from) {
        record("PERSON_MERGE_UNDONE", sheetId, user, "name=" + name + " from=" + from);
    }

    /** PERSON_TRANSFERRED on the sheet a person left: {@code to=} the sheet they went to. */
    public void personTransferredTo(String sheetId, String user, String name, String to) {
        record("PERSON_TRANSFERRED", sheetId, user, "name=" + name + " to=" + to);
    }

    /** PERSON_TRANSFER_UNDONE on the sheet a person was transferred back from: {@code to=} the sheet they went back to. */
    public void personTransferUndone(String sheetId, String user, String name, String to) {
        record("PERSON_TRANSFER_UNDONE", sheetId, user, "name=" + name + " to=" + to);
    }

    /** PERSON_TRANSFERRED on the sheet a person arrived on: {@code from=} the sheet they came from. */
    public void personTransferredFrom(String sheetId, String user, String name, String from) {
        record("PERSON_TRANSFERRED", sheetId, user, "name=" + name + " from=" + from);
    }

    public void patronAdded(String sheetId, String user, String name, String patron) {
        record("PATRON_ADDED", sheetId, user, "name=" + name + " patron=" + patron);
    }

    public void personAliasAdded(String sheetId, String user, String name, String alias) {
        record("PERSON_ALIAS_ADDED", sheetId, user, "name=" + name + " alias=" + alias);
    }

    public void personHeld(String sheetId, String user, String name, LocalDate from) {
        record("PERSON_HELD", sheetId, user, "name=" + name + " from=" + from);
    }

    /** APPROVER_SET: a person's approver was set to a user name (blank: cleared). */
    public void approverSet(String sheetId, String user, String name, String approver) {
        record("APPROVER_SET", sheetId, user, "name=" + name + " user=" + approver);
    }

    /** PERSON_FLAGGED: a steward flagged a person with a reason until a date. */
    public void personFlagged(String sheetId, String user, String name, String reason, LocalDate until) {
        record("PERSON_FLAGGED", sheetId, user, "name=" + name + " reason=" + reason + " until=" + until);
    }

    /** PERSON_MOVED: a person swapped places with the one above or below; their new position counts from 1. */
    public void personMoved(String sheetId, String user, String name, int position) {
        record("PERSON_MOVED", sheetId, user, "name=" + name + " position=" + position);
    }

    public void personWatched(String sheetId, String user, String name) {
        record("PERSON_WATCHED", sheetId, user, "name=" + name);
    }

    public void personUnwatched(String sheetId, String user, String name) {
        record("PERSON_UNWATCHED", sheetId, user, "name=" + name);
    }

    /** NOTIFY: one per user watching the person whose claim was settled, approved or re-settled. */
    public void notify(String sheetId, String user, String watcher, String person, String number) {
        record("NOTIFY", sheetId, user, "user=" + watcher + " person=" + person + " number=" + number);
    }

    /** RATE_SET; {@code from=} is added only when the rate has a from-date. */
    public void rateSet(String sheetId, String user, String grade, BigDecimal rate, LocalDate from, LocalDate to) {
        record("RATE_SET", sheetId, user, "grade=" + grade + " rate=" + rate.setScale(2).toPlainString()
                + (from == null ? "" : " from=" + from) + (to == null ? "" : " to=" + to));
    }

    /** A rate's newest version withdrawn; {@code from} left off the record when the rate has no from-date. */
    public void rateWithdrawn(String sheetId, String user, String grade, LocalDate from) {
        record("RATE_WITHDRAWN", sheetId, user, "grade=" + grade + (from == null ? "" : " from=" + from));
    }

    public void openingSet(String sheetId, String user, String name, String period, BigDecimal amount) {
        record("OPENING_SET", sheetId, user, "name=" + name + " period=" + period + " amount="
                + amount.setScale(2).toPlainString());
    }

    public void rollover(String sheetId, String user, String fy, int periods) {
        record("ROLLOVER", sheetId, user, "fy=" + fy + " periods=" + periods);
    }

    public void rolloverUndone(String sheetId, String user, String fy) {
        record("ROLLOVER_UNDONE", sheetId, user, "fy=" + fy);
    }

    public void roleSet(String sheetId, String user, String name, String role) {
        record("ROLE_SET", sheetId, user, "user=" + name + " role=" + role);
    }

    /** A setting saved; {@code from} is the from-date given for it (left off the record when none was). */
    public void settingChanged(String sheetId, String user, String key, String value, LocalDate from) {
        record("SETTING_CHANGED", sheetId, user, "key=" + key + " value=" + value + (from == null ? "" : " from=" + from));
    }

    public void periodAdded(String sheetId, String user, String name, LocalDate from, LocalDate to, Integer cap) {
        record("PERIOD_ADDED", sheetId, user, "period=" + name + " from=" + from + " to=" + to
                + (cap == null ? "" : " cap=" + cap));
    }

    public void holidayAdded(String sheetId, String user, LocalDate date) {
        record("HOLIDAY_ADDED", sheetId, user, "date=" + date);
    }

    /** GRADE_ADDED: a grade was added to the sheet. */
    public void gradeAdded(String sheetId, String user, String grade) {
        record("GRADE_ADDED", sheetId, user, "grade=" + grade);
    }

    /** GRADE_RETIRED: a grade was retired on the sheet. */
    public void gradeRetired(String sheetId, String user, String grade) {
        record("GRADE_RETIRED", sheetId, user, "grade=" + grade);
    }

    /** GRADE_MERGED: a grade was merged into another. */
    public void gradeMerged(String sheetId, String user, String from, String into) {
        record("GRADE_MERGED", sheetId, user, "from=" + from + " into=" + into);
    }

    /** NOTE_ADDED: a note was added to the sheet. */
    public void noteAdded(String sheetId, String user, String text) {
        record("NOTE_ADDED", sheetId, user, "text=" + text);
    }

    public void templateSaved(String sheetId, String user, String name, java.math.BigDecimal amount, String note) {
        record("TEMPLATE_SAVED", sheetId, user, "name=" + name + " amount=" + amount.toPlainString() + " note=" + note);
    }

    public void voidReasonAdded(String sheetId, String user, String reason) {
        record("VOID_REASON_ADDED", sheetId, user, "reason=" + reason);
    }

    public void periodClosed(String sheetId, String user, String name, String total) {
        record("PERIOD_CLOSED", sheetId, user, "period=" + name + " total=" + total);
    }

    /** A period closed of itself when the sheet's today moved past its to-date plus the grace days. */
    public void periodAutoClosed(String sheetId, String user, String name, String total) {
        record("PERIOD_CLOSED", sheetId, user, "period=" + name + " total=" + total + " auto=yes");
    }

    public void periodSoftClosed(String sheetId, String user, String name, String total) {
        record("PERIOD_SOFT_CLOSED", sheetId, user, "period=" + name + " total=" + total);
    }

    /** LATE_ENTRY: a claim was added while its period is soft-closed. */
    public void lateEntry(String sheetId, String user, String person, BigDecimal amount, LocalDate date) {
        record("LATE_ENTRY", sheetId, user, claimFields(person, amount, date));
    }

    /** PERIOD_LOCKED / PERIOD_UNLOCKED: a steward locked or unlocked a period. */
    public void periodLocked(String sheetId, String user, String name, boolean locked) {
        record(locked ? "PERIOD_LOCKED" : "PERIOD_UNLOCKED", sheetId, user, "period=" + name);
    }

    public void periodReopened(String sheetId, String user, String name) {
        record("PERIOD_REOPENED", sheetId, user, "period=" + name);
    }

    public void claimAdded(String sheetId, String user, String person, BigDecimal amount, LocalDate date) {
        claimAdded(sheetId, user, person, amount, date, null);
    }

    /** CLAIM_ADDED, ending with ref=&lt;reference&gt; when the claim was given one. */
    public void claimAdded(String sheetId, String user, String person, BigDecimal amount, LocalDate date, String ref) {
        claimAdded(sheetId, user, person, amount, date, ref, java.util.List.of());
    }

    /** CLAIM_ADDED, ending with ref=&lt;reference&gt; when the claim was given one, then tags=&lt;tags, comma
     *  separated, sorted&gt; when it was given any. */
    public void claimAdded(String sheetId, String user, String person, BigDecimal amount, LocalDate date, String ref,
            java.util.List<String> tags) {
        record("CLAIM_ADDED", sheetId, user, claimFields(person, amount, date) + (ref == null ? "" : " ref=" + ref)
                + (tags == null || tags.isEmpty() ? "" : " tags=" + String.join(",", tags)));
    }

    public void claimEdited(String sheetId, String user, String person, BigDecimal amount, LocalDate date,
            String number) {
        record("CLAIM_EDITED", sheetId, user, claimFields(person, amount, date) + numberField(number));
    }

    /** STATEMENT: the person's due-total when it was taken and how many of their claims counted then. */
    public void statement(String sheetId, String user, String name, String dueTotal, int claims) {
        statement(sheetId, user, name, dueTotal, claims, null);
    }

    /** STATEMENT, ending with asof=&lt;date&gt; when it was taken as of a date. */
    public void statement(String sheetId, String user, String name, String dueTotal, int claims, LocalDate asOf) {
        record("STATEMENT", sheetId, user, "name=" + name + " due-total=" + dueTotal + " claims=" + claims
                + (asOf == null ? "" : " asof=" + asOf));
    }

    /** STATEMENT_CANCELLED: the person's last statement was cancelled; due-total is the cancelled one's. */
    public void statementCancelled(String sheetId, String user, String name, String dueTotal) {
        record("STATEMENT_CANCELLED", sheetId, user, "name=" + name + " due-total=" + dueTotal);
    }

    /**
     * CLAIM_OPENED, CLAIM_SETTLED or CLAIM_VOIDED, as the claim moves to that status; number is the claim's (when
     * voided: the one it had); due (CLAIM_SETTLED only, else null) is the due fixed on settling, or n/a.
     */
    public void claimStatus(String sheetId, String user, ClaimStatus status, String person, BigDecimal amount,
            LocalDate date, String number, String due) {
        String event = switch (status) {
            case OPEN -> "CLAIM_OPENED";
            case SETTLED -> "CLAIM_SETTLED";
            case VOID -> "CLAIM_VOIDED";
            case PENDING -> "CLAIM_PENDING";
            case DELETED -> "CLAIM_DELETED";
            case REVIEW -> "CLAIM_REVIEW";
            case DRAFT -> throw new IllegalArgumentException("A claim never moves back to DRAFT");
        };
        record(event, sheetId, user, claimFields(person, amount, date) + numberField(number)
                + (due == null ? "" : " due=" + due));
    }

    /** A claim line with the given event name; {@code extra} (e.g. " due=..." or " reason=...") goes at the end. */
    public void claimEvent(String sheetId, String user, String event, String person, BigDecimal amount,
            LocalDate date, String number, String extra) {
        record(event, sheetId, user, claimFields(person, amount, date) + numberField(number) + extra);
    }

    /** BATCH_SETTLED: after a bulk settle's claim lines, its batch number, how many claims it holds and the frozen
     *  figures of those SETTLED added up. */
    public void batchSettled(String sheetId, String user, int batch, int count, String total) {
        record("BATCH_SETTLED", sheetId, user, "batch=" + batch + " count=" + count + " total=" + total);
    }

    /** One SCORE line per person, in list order, with the score as it stands in {@code sheet}. */
    public void score(String sheetId, String user, Sheet sheet) {
        if (sheet == null) {
            return;
        }
        for (Person p : sheet.people()) {
            record("SCORE", sheetId, user, "name=" + p.name() + " score=" + p.score());
        }
    }

    /** One SNAPSHOT line per person, in list order, with the due-total as it stands in {@code sheet}. */
    public void snapshot(String sheetId, String user, Sheet sheet) {
        if (sheet == null) {
            return;
        }
        for (Person p : sheet.people()) {
            record("SNAPSHOT", sheetId, user, "name=" + p.name() + " due-total=" + p.dueTotal());
        }
    }

    /**
     * After a change's own lines: one ROLLUP line per person whose claimed, due-total or overdue-total moved (a person new to
     * the sheet counts as moved), in the order they were added; then TOTALS when the sheet's claimed-total,
     * due-total or overdue-total moved. {@code before} is the sheet as it was before the change (null: it did not exist).
     */
    public void rollup(String sheetId, String user, Sheet before, Sheet after) {
        if (after == null) {
            return;
        }
        Map<Long, Person> was = new HashMap<>();
        if (before != null) {
            before.people().forEach(p -> was.put(p.id(), p));
        }
        for (Person p : after.people()) {
            Person old = was.get(p.id());
            if (old == null || !old.claimed().equals(p.claimed()) || !old.dueTotal().equals(p.dueTotal())
                    || !old.overdueTotal().equals(p.overdueTotal())) {
                record("ROLLUP", sheetId, user, "person=" + p.name() + " claimed=" + p.claimed()
                        + " due-total=" + p.dueTotal() + " overdue-total=" + p.overdueTotal());
            }
        }
        String claimedBefore = before == null ? ZERO : before.claimedTotal();
        String dueBefore = before == null ? ZERO : before.dueTotal();
        String overdueBefore = before == null ? ZERO : before.overdueTotal();
        if (!claimedBefore.equals(after.claimedTotal()) || !dueBefore.equals(after.dueTotal())
                || !overdueBefore.equals(after.overdueTotal())) {
            record("TOTALS", sheetId, user, "claimed-total=" + after.claimedTotal() + " due-total=" + after.dueTotal()
                    + " overdue-total=" + after.overdueTotal());
        }
        // then one ALERT per person whose due-total went from at or below the alert threshold (or none) to above it
        if (after.alertThreshold() != null) {
            BigDecimal threshold = new BigDecimal(after.alertThreshold());
            for (Person p : after.people()) {
                Person old = was.get(p.id());
                boolean wasAbove = old != null && above(old.dueTotal(), threshold);
                if (!wasAbove && above(p.dueTotal(), threshold)) {
                    record("ALERT", sheetId, user, "name=" + p.name() + " due-total=" + p.dueTotal());
                }
            }
        }
    }

    /** Whether a due-total is above the threshold; an n/a one (no rate) never is. */
    private static boolean above(String dueTotal, BigDecimal threshold) {
        return dueTotal != null && !SheetRepository.NA.equals(dueTotal)
                && new BigDecimal(dueTotal).compareTo(threshold) > 0;
    }

    private static final String ZERO = "0.00";

    private static String claimFields(String person, BigDecimal amount, LocalDate date) {
        return "person=" + person + " amount=" + amount.setScale(2).toPlainString() + " date=" + date;
    }

    /** " number=<n>" at the end of a line about a claim that has (or, when voided, had) a number. */
    private static String numberField(String number) {
        return number == null ? "" : " number=" + number;
    }

    /** Records held back on this thread while a change that may still be refused runs (null: write at once). */
    private final ThreadLocal<java.util.List<String>> held = new ThreadLocal<>();

    /** Holds back the records written on this thread until {@link #release()} (written) or {@link #discard()}. */
    public void hold() {
        held.set(new java.util.ArrayList<>());
    }

    /** Writes the records held back, in order, and stops holding. */
    public void release() {
        java.util.List<String> lines = held.get();
        held.remove();
        if (lines != null) {
            lines.forEach(audit::record);
        }
    }

    /** Drops the records held back (the change was refused) and stops holding. */
    public void discard() {
        held.remove();
    }

    private void record(String event, String sheetId, String user, String fields) {
        String by = user == null ? "" : user.trim();
        // a change by a user acting as a steward through a delegation ends with the steward they act for
        String delegator = REPORTS.contains(event) ? null : repository.delegator(sheetId, by);
        String line = event + " sheet=" + sheetId + " by=" + by + (fields.isEmpty() ? "" : " " + fields)
                + (delegator == null ? "" : " for=" + delegator);
        java.util.List<String> lines = held.get();
        if (lines != null) {
            lines.add(line);
            return;
        }
        audit.record(line);
    }
}
