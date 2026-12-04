package net.officefloor.hq.app.claim;

/** The audit line of a claim's status change, the same for a single change and a bulk one. */
final class ClaimAudit {
    private ClaimAudit() {
    }

    static String statusLine(String event, String sheet, String by, String person, Claim changed, String reason) {
        // a voided claim keeps its number, and its line carries it
        String number = changed.number();
        return event + " sheet=" + sheet + " by=" + by + " person=" + person + " amount=" + changed.amount()
                + " date=" + changed.date() + (number != null ? " number=" + number : "")
                + (ClaimStatus.SETTLED.equals(changed.status())
                        ? " due=" + (changed.due() != null ? changed.due() : "n/a")
                        : "")
                + ("CLAIM_REJECTED".equals(event) ? " reason=" + reason : "");
    }

    /** The line of a claim going to REVIEW, or reviewed by a steward: it names the claim, with no number. */
    static String reviewLine(String event, String sheet, String by, String person, Claim changed) {
        return event + " sheet=" + sheet + " by=" + by + " person=" + person + " amount=" + changed.amount()
                + " date=" + changed.date();
    }
}
