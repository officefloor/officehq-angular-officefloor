package net.officefloor.hq.app.claim;

/** The audit record of a claim: amount as the screen shows it (two decimals), date as yyyy-mm-dd. */
final class ClaimAudit {
    private ClaimAudit() {
    }

    static String line(String event, ValidClaim request, ClaimResponse claim, ClaimRepository repository) {
        return line(event, request.sheetId(), request.user(), claim, repository);
    }

    static String line(String event, String sheetId, String user, ClaimResponse claim,
            ClaimRepository repository) {
        return event + " sheet=" + sheetId + " by=" + user + " person="
                + repository.personName(sheetId, claim.personId()) + " amount=" + claim.amount()
                + " date=" + claim.date();
    }
}
