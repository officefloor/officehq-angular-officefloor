package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Locks a claim of the sheet for the user opening its editor (releasing any other lock the user holds on a claim of
 * the same person) and publishes the sheet. Refused, taking no lock, when the claim is not DRAFT, lies in a closed
 * period or is locked by another user. Writes no audit record.
 */
public class ApplyClaimLock {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        repository.lockSheet(id);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        if (current != ClaimStatus.DRAFT) {
            throw new InvalidClaimStatusException("A " + current + " claim cannot be edited; void it and add a new one",
                    true);
        }
        repository.checkOpenPeriod(id, repository.claim(id, cid).dueBy());
        String by = user == null ? "" : user.trim();
        String lockedBy = repository.claimLockedBy(id, cid);
        if (lockedBy != null && !lockedBy.equalsIgnoreCase(by)) {
            throw new InvalidClaimStatusException("This claim is being edited by " + lockedBy, true);
        }
        repository.lockClaim(id, cid, by);
        sheet.set(repository.find(id));
    }
}
