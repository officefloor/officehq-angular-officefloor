package net.officefloor.hq.app.claim;

/** The rule of a correction: a claim with a negative amount must name, by number, a SETTLED claim
 *  of the same person that it corrects. */
public final class Corrections {

    private Corrections() {
    }

    /** The date of the claim a correction of {@code personId} corrects (the correction rounds by
     *  it), or null when {@code input} is not a correction or names none. */
    public static java.time.LocalDate correctedDate(ClaimRepository repository, String sheetId, Long personId,
            ClaimInput input) {
        if (!input.isCorrection()) {
            return null;
        }
        return repository.findBySheetIdAndNumber(sheetId, input.corrects()).stream()
                .filter(c -> c.getPersonId().equals(personId) && c.getStatus() == ClaimStatus.SETTLED)
                .map(Claim::getDate).findFirst().orElse(null);
    }

    /** Refuse the claim of {@code personId} when it is a correction that does not name a SETTLED
     *  claim of that person on the sheet. */
    public static void refuseIfNotCorrecting(ClaimRepository repository, String sheetId, Long personId,
            ClaimInput input) throws InvalidClaimException {
        if (!input.isCorrection()) {
            return;
        }
        boolean found = repository.findBySheetIdAndNumber(sheetId, input.corrects()).stream()
                .anyMatch(c -> c.getPersonId().equals(personId) && c.getStatus() == ClaimStatus.SETTLED);
        if (!found) {
            throw new InvalidClaimException("A correction must name a settled claim of the same person (no. "
                    + input.corrects() + " is not one).");
        }
    }

    /** Refuse a correction of {@code personId} larger than what remains of the claim it corrects: that
     *  claim's amount less the amounts of the corrections already made against it (VOID or DELETED ones
     *  left out, as is the claim {@code selfId} being edited, if any). */
    public static void refuseIfOverRemaining(ClaimRepository repository, String sheetId, Long personId,
            ClaimInput input, Long selfId) throws InvalidClaimException {
        if (!input.isCorrection()) {
            return;
        }
        Claim target = repository.findBySheetIdAndNumber(sheetId, input.corrects()).stream()
                .filter(c -> c.getPersonId().equals(personId) && c.getStatus() == ClaimStatus.SETTLED)
                .findFirst().orElse(null);
        if (target == null) {
            return;
        }
        java.math.BigDecimal remaining = target.getAmount();
        for (Claim c : repository.findBySheetIdAndPersonIdOrderByIdDesc(sheetId, personId)) {
            if (input.corrects().equals(c.getCorrects()) && !c.getId().equals(selfId)
                    && c.getStatus() != ClaimStatus.VOID && c.getStatus() != ClaimStatus.DELETED) {
                remaining = remaining.subtract(c.getAmount().abs());
            }
        }
        if (input.amount().abs().compareTo(remaining) > 0) {
            throw new InvalidClaimException("A correction may not exceed what remains of claim no. "
                    + input.corrects() + " (" + remaining.max(java.math.BigDecimal.ZERO).setScale(2).toPlainString()
                    + ").");
        }
    }
}
