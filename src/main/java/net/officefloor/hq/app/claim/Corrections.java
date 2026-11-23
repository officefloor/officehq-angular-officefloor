package net.officefloor.hq.app.claim;

/** The rule of a correction: a claim with a negative amount must name, by number, a SETTLED claim
 *  of the same person that it corrects. */
public final class Corrections {

    private Corrections() {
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
}
