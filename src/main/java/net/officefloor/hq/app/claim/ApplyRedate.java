package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Re-dates an open or pending claim; any other is refused. Its due-by stays as it was fixed and a figure
 * a statement bound stays bound. Its period follows the new date: when per-period numbering is on and
 * the period changes, it takes the next number of its new period's sequence (the old one is never given again).
 */
public class ApplyRedate {
    public void apply(@Val ValidRedate request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response, Out<Redating> redating) throws InvalidClaimException {
        if (!claim.status().isOpen()) {
            throw new InvalidClaimException("Only an open or pending claim can be re-dated. This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        String number = claim.number();
        if (repository.periodNumberingOn(claim.sheetId())
                && !repository.numberSequenceOf(claim.sheetId(), claim.date())
                        .equals(repository.numberSequenceOf(claim.sheetId(), request.date()))) {
            number = repository.nextNumber(claim.sheetId(), request.date());
        }
        Claim redated = claim.withDate(request.date(), number);
        if (!repository.redate(redated, claim)) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        redating.set(new Redating(claim.date(), request.date()));
        response.set(ClaimResponse.from(redated, repository));
    }
}
