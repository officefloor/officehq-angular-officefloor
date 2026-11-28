package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Toggle an OPEN or PENDING claim's hold: holds a claim not held (CLAIM_HELD), releases a held one
 * (CLAIM_RELEASED). While held, the claim leaves the live totals as a held person's claims do (a figure
 * bound by a statement stays in). A claim in any other status is refused, writing nothing.
 */
public class HoldClaim {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLockRequest request, ClaimRepository claims, SettingRepository settings, Rollup rollup,
            Audit audit, ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid = ClaimIds.parse(claimId);
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!claim.status().equals("OPEN") && !claim.status().equals("PENDING"))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be held or released.");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        boolean hold = !claim.held();
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.setHeld(id, cid, hold))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        audit.record((hold ? "CLAIM_HELD" : "CLAIM_RELEASED") + " sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number()));
        rollup.report(id, by, figuresBefore);
        response.send(claims.find(id, cid));
    }
}
