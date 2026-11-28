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
 * A steward waives an OPEN or PENDING claim's late charge: writes CLAIM_WAIVED, and from then on the claim
 * bears no late charge, whatever its overdue state. Anyone but a steward, a claim in any other status, or
 * a claim already waived is refused, writing nothing.
 */
public class WaiveClaim {
    public void waive(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLockRequest request, ClaimRepository claims, SettingRepository settings, Rollup rollup,
            Audit audit, ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid = ClaimIds.parse(claimId);
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can waive a claim's late charge.");
        if (!claim.status().equals("OPEN") && !claim.status().equals("PENDING"))
            throw new InvalidSheetException("A " + claim.status() + " claim's late charge cannot be waived.");
        if (claim.waived()) throw new InvalidSheetException("The claim's late charge is already waived.");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.waive(id, cid))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        audit.record("CLAIM_WAIVED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number()));
        rollup.report(id, by, figuresBefore);
        response.send(claims.find(id, cid));
    }
}
