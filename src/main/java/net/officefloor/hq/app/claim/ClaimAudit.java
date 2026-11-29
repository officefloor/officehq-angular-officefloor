package net.officefloor.hq.app.claim;

/** The audit record of a claim: amount as the screen shows it (two decimals), date as yyyy-mm-dd. */
final class ClaimAudit {
    private ClaimAudit() {
    }

    static String line(String event, ValidClaim request, ClaimResponse claim, ClaimRepository repository) {
        return event + " sheet=" + request.sheetId() + " by=" + request.user() + " person="
                + repository.personName(request.sheetId(), claim.personId()) + " amount=" + claim.amount()
                + " date=" + claim.date();
    }
}
