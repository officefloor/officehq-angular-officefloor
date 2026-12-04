package net.officefloor.hq.app.claim;

import java.util.List;
import java.util.Set;

/** A claim's statuses and the changes allowed between them. */
public final class ClaimStatus {
    public static final String DRAFT = "DRAFT";
    public static final String OPEN = "OPEN";
    /** Settled by a clerk above the clerk limit: waits for a steward to approve (SETTLED) or reject (OPEN). */
    public static final String PENDING = "PENDING";
    public static final String SETTLED = "SETTLED";
    public static final String VOID = "VOID";
    /** A deleted draft: counts nowhere; restorable to DRAFT on the sheet-today it was deleted. */
    public static final String DELETED = "DELETED";
    /** Opened with a due above the review threshold: waits for a steward's review (then OPEN); counts in no total. */
    public static final String REVIEW = "REVIEW";

    /** A status change: the statuses it may start from, the status it ends in and its audit event. */
    public record Transition(List<String> from, String to, String event, String refusal) {
    }

    private static final Transition OPEN_IT = new Transition(List.of(DRAFT), OPEN, "CLAIM_OPENED",
            "Only a draft claim can be opened.");
    private static final Transition SETTLE_IT = new Transition(List.of(OPEN), SETTLED, "CLAIM_SETTLED",
            "Only an open claim can be settled.");
    /** A clerk's settle of a claim whose due is above the clerk limit ends here instead of SETTLED. */
    static final Transition PEND_IT = new Transition(List.of(OPEN), PENDING, "CLAIM_PENDING",
            "Only an open claim can be settled.");
    private static final Transition VOID_IT = new Transition(List.of(DRAFT, OPEN, PENDING, SETTLED, REVIEW), VOID,
            "CLAIM_VOIDED", "Only a draft, open, pending, settled or in-review claim can be voided.");
    /** An open of a claim whose due is above the review threshold in force on its date ends here instead of OPEN. */
    static final Transition REVIEW_IT = new Transition(List.of(DRAFT), REVIEW, "CLAIM_REVIEW",
            "Only a draft claim can be opened.");
    /** A steward's review of a REVIEW claim: it becomes OPEN (audited CLAIM_REVIEWED, then CLAIM_OPENED). */
    static final Transition REVIEWED_IT = new Transition(List.of(REVIEW), OPEN, "CLAIM_REVIEWED",
            "Only a claim in review can be reviewed.");

    private static final Transition DELETE_IT = new Transition(List.of(DRAFT), DELETED, "CLAIM_DELETED",
            "Only a draft claim can be deleted.");
    static final Transition RESTORE_IT = new Transition(List.of(DELETED), DRAFT, "CLAIM_RESTORED",
            "Only a deleted claim can be restored.");

    /** Days after its settlement (by the sheet's today) a steward may still void a SETTLED claim. */
    static final int VOID_SETTLED_DAYS = 7;
    private static final Transition APPROVE_IT = new Transition(List.of(PENDING), SETTLED, "CLAIM_APPROVED",
            "Only a pending claim can be approved.");
    private static final Transition REJECT_IT = new Transition(List.of(PENDING), OPEN, "CLAIM_REJECTED",
            "Only a pending claim can be rejected.");

    /** Statuses that count toward claimed and due totals. */
    public static final Set<String> COUNTED = Set.of(OPEN, PENDING, SETTLED);

    /** Whether a claim is open in every total: OPEN, or PENDING a steward's approval. */
    public static boolean open(String status) {
        return OPEN.equals(status) || PENDING.equals(status);
    }

    /** Whether a claim of this status counts in the live totals: a held person's OPEN or PENDING claims do not. */
    public static boolean counts(String status, boolean held) {
        return SETTLED.equals(status) || (open(status) && !held);
    }

    /**
     * Whether a person's claim counts in the live totals: a SETTLED one always; an OPEN or PENDING one
     * unless the person's retirement date is reached and it is not bound by a statement, or (OPEN) it is
     * deferred to a date after the sheet's today (yyyy-mm-dd). A hold (the person's or the claim's) keeps
     * it in every total: a hold only takes the person's cut in the pools.
     */
    public static boolean counts(Claim c, net.officefloor.hq.app.person.Person p, String today) {
        return !c.deferredOn(today) && counts(c.status(), p.retiredOn(today) && !bound(c));
    }

    /**
     * Whether a person's claim counts toward claimed (and the claimed-total): as {@link #counts(Claim,
     * net.officefloor.hq.app.person.Person, String)}, except a hold (the person's or the claim's) does not
     * take it out of claimed — only the due figures leave the totals while it is held.
     */
    public static boolean countsClaimed(Claim c, net.officefloor.hq.app.person.Person p, String today) {
        return !c.deferredOn(today) && counts(c.status(), p.retiredOn(today) && !bound(c));
    }

    private static final java.util.regex.Pattern LOG_LINE =
            java.util.regex.Pattern.compile("^(\\S+) by .* on (\\d{4}-\\d{2}-\\d{2}) due=\\S*$");

    /**
     * The status a claim had at the end of the given day (yyyy-mm-dd) as its status log records it: the
     * status of its last line dated on or before it; null when it had none then (added after it). A claim
     * with no log at all is taken at its status now.
     */
    public static String statusAt(Claim c, String date) {
        if (c.log() == null || c.log().isEmpty()) {
            return c.status();
        }
        String status = null;
        for (String line : c.log()) {
            java.util.regex.Matcher m = LOG_LINE.matcher(line);
            if (m.matches() && m.group(2).compareTo(date) <= 0) {
                status = m.group(1);
            }
        }
        // a voided settlement is reversed: its frozen figure leaves every total, whatever the day
        if (status != null && VOID.equals(c.status()) && c.log().stream().anyMatch(l -> l.startsWith(SETTLED + " "))) {
            return VOID;
        }
        return status;
    }

    /**
     * Whether a person's claim counts in a period ending on the given day: by the status it had at the end
     * of that day, left out when deferred (on the sheet's today) or held as the live rules say.
     */
    public static boolean countsAtEnd(Claim c, net.officefloor.hq.app.person.Person p, String today, String end) {
        String status = statusAt(c, end);
        // a hold keeps out only claims open now: one settled or voided since is not held
        return status != null && !c.deferredOn(today)
                && counts(status, open(c.status()) && p.retiredOn(today) && !bound(c));
    }

    /** Whether a statement bound the claim to a figure (a PENDING claim included). */
    public static boolean bound(Claim c) {
        return c.stated();
    }

    /** The day (yyyy-mm-dd) a claim was last deleted as its status log records it; null when never. */
    public static String deletedOn(Claim c) {
        String date = null;
        for (String line : c.log() == null ? List.<String>of() : c.log()) {
            java.util.regex.Matcher m = LOG_LINE.matcher(line);
            if (m.matches() && DELETED.equals(m.group(1))) {
                date = m.group(2);
            }
        }
        return date;
    }

    /** The day (yyyy-mm-dd) a claim was last settled as its status log records it; null when never. */
    public static String settledOn(Claim c) {
        String date = null;
        for (String line : c.log() == null ? List.<String>of() : c.log()) {
            java.util.regex.Matcher m = LOG_LINE.matcher(line);
            if (m.matches() && SETTLED.equals(m.group(1))) {
                date = m.group(2);
            }
        }
        return date;
    }

    private ClaimStatus() {
    }

    /** The change the open button makes: a DRAFT to OPEN. */
    public static Transition opening() {
        return OPEN_IT;
    }

    /** The change for an action (open, settle, void, approve, reject, delete, restore, review); null when there is no such action. */
    static Transition transition(String action) {
        return switch (action) {
            case "open" -> OPEN_IT;
            case "settle" -> SETTLE_IT;
            case "void" -> VOID_IT;
            case "approve" -> APPROVE_IT;
            case "reject" -> REJECT_IT;
            case "delete" -> DELETE_IT;
            case "restore" -> RESTORE_IT;
            case "review" -> REVIEWED_IT;
            default -> null;
        };
    }
}
