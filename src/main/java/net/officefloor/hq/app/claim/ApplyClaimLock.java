package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Opens a claim's editor: locks the claim for the user until the editor is saved or cancelled or the
 * sheet's today changes. A claim that cannot be edited (not a DRAFT, or in a closed period) or one another
 * user's editor holds is refused and takes no lock. Opening one claim's editor releases any other the user
 * held on the sheet. Nothing is audited: a lock changes no figure.
 */
public class ApplyClaimLock {
    static final String NOT_DRAFT = "Only a DRAFT claim can be edited; void it and add a new one.";

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimLock lock, ClaimRepository claims, PeriodRepository periods, Out<ClaimResponse> claim)
            throws ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!"DRAFT".equals(current.status())) {
            throw new InvalidClaimException(NOT_DRAFT);
        }
        ClosedPeriods.refuse(periods, id, LocalDate.parse(current.date()));
        if (!claims.lock(id, cid, lock.user())) {
            ClaimResponse now = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
            if (!"DRAFT".equals(now.status())) {
                throw new InvalidClaimException(NOT_DRAFT);
            }
            throw new InvalidClaimException("The claim is being edited by " + now.lockedBy() + ".");
        }
        claims.unlockOthers(id, cid, lock.user());
        claim.set(claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId)));
    }
}
