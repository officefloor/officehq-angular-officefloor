package net.officefloor.hq.app.claim;

/**
 * The audit record of a claim: amount as the screen shows it (two decimals), date as yyyy-mm-dd, and
 * number=<number> at the end when the claim has a number.
 */
final class ClaimAudit {
    private ClaimAudit() {
    }

    static String line(String event, ValidClaim request, ClaimResponse claim, ClaimRepository repository) {
        return line(event, request.sheetId(), request.user(), claim, claim.number(), repository);
    }

    /** The line, carrying the given number (a voided claim's line carries the number it had). */
    static String line(String event, String sheetId, String user, ClaimResponse claim, Integer number,
            ClaimRepository repository) {
        return event + " sheet=" + sheetId + " by=" + user + " person="
                + repository.personName(sheetId, claim.personId()) + " amount=" + claim.amount()
                + " date=" + claim.date() + (number == null ? "" : " number=" + number);
    }
}
