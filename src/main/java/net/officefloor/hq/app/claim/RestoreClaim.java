package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Makes a DELETED claim a DRAFT again, only on the sheet-today it was deleted (its log's last DELETED line); any
 * other status, or a later day, is refused (nothing written). The claim as it now is goes on.
 */
public class RestoreClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, ClaimLog log, SheetRepository sheets)
            throws InvalidClaimStatusException {
        if (claim.status() != ClaimStatus.DELETED) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be restored; only a DELETED one can.");
        }
        LocalDate deletedOn = log.lastOn(claim.sheetId(), claim.id(), ClaimStatus.DELETED);
        LocalDate today = sheets.today(claim.sheetId());
        if (deletedOn == null || !deletedOn.equals(today)) {
            throw new InvalidClaimStatusException("A deleted claim can be restored only on the day it was deleted"
                    + (deletedOn == null ? "." : " (" + deletedOn + ")."));
        }
        if (!repository.changeStatus(claim.id(), ClaimStatus.DELETED, ClaimStatus.DRAFT)) {
            throw new InvalidClaimStatusException("A DELETED claim cannot become DRAFT.");
        }
        return claim.withStatus(ClaimStatus.DRAFT);
    }
}
