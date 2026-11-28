package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Open a claim's editor: lock the claim for its user until the editor is saved or cancelled, or the
 * sheet's today changes. A viewer, a claim that cannot be edited (not a DRAFT, or dated in a closed
 * period) and a claim locked by another user are refused, taking no lock. Writes no audit line.
 */
public class LockClaim {
    public void lock(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLockRequest request, SheetRepository sheets, ClaimRepository claims,
            PeriodRepository periods, SettingRepository settings, ObjectResponse<ClaimResponse> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        long cid = ClaimIds.parse(claimId);
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        // Only a draft can be edited; to change an open claim, void it and add a new one.
        if (!"DRAFT".equals(claim.status()))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be edited; void it and add a new one.");
        periods.requireOpen(id, LocalDate.parse(claim.date()));
        String holder = claim.lockedBy();
        if (holder != null && !holder.equals(by))
            throw new InvalidSheetException("The claim is being edited by " + holder + ".");
        if (!claims.lock(id, cid, by))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        claims.unlockOthers(id, claim.personId(), cid, by);
        response.send(claims.find(id, cid));
    }
}
