package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * GET /api/sheets/{sheetId}/claims/{claimId}/timeline: the audit lines about the claim, newest first, as the
 * file holds them — those carrying its number, or, for a claim with no number, those naming its person, amount
 * and date together. Reads the audit file; records nothing.
 */
public class ListClaimTimeline {
    public void list(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimStore store, Audit audit, ObjectResponse<List<String>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        Claim claim = store.find(sheet, id);
        if (claim == null) {
            throw new InvalidSheetRequestException(ClaimStore.NO_CLAIM);
        }
        response.send(audit.claimLines(sheet, claim.number(), store.personName(sheet, claim.personId()),
                claim.amount(), claim.date()));
    }
}
