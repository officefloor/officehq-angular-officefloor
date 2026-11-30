package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;

/** Changes the amount of a draft claim as the claim form would edit it, for other packages. */
public final class DraftAmounts {
    private DraftAmounts() {
    }

    /**
     * Gives the claim, when it is still a draft, the amount, keeping its other values, held to the claim
     * form's rules, and records CLAIM_EDITED. True when the claim was edited; a claim in any other status,
     * or one the form would refuse, is left as it was.
     */
    public static boolean edit(String sheetId, long claimId, String user, BigDecimal amount,
            ClaimRepository repository, PeriodRepository periods, Audit audit) {
        var found = repository.find(sheetId, claimId);
        if (found.isEmpty() || found.get().status() != ClaimStatus.DRAFT) return false;
        Claim claim = found.get();
        if (claim.amount().compareTo(amount) == 0) return false;
        try {
            ValidClaim request = ValidateClaim.check(sheetId, new ClaimRequest(user, amount.toPlainString(),
                    claim.date().toString(), claim.note(), claim.corrects(), claim.ref(), claim.tags()), repository);
            ClosedPeriods.refuse(periods, sheetId, claim.dueBy());
            ClaimResponse edited = ApplyClaim.edit(request, claim, repository);
            audit.record(ClaimAudit.line("CLAIM_EDITED", request, edited, repository));
            return true;
        } catch (InvalidClaimException e) {
            return false;
        }
    }
}
