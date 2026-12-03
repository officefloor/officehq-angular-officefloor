package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** PUT /api/sheets/{sheetId}/claims/{claimId}: change a claim and answer with it. */
public class UpdateClaim {
    public void update(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimFields fields, ClaimStore store, SheetStore sheets, ObjectResponse<Claim> response)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        ClaimFields dated = fields.date() != null ? fields
                : new ClaimFields(fields.amount(), sheets.today(sheet), fields.note());
        Claim updated = store.update(sheet, id, dated);
        if (updated == null) {
            throw new InvalidSheetRequestException(ClaimStore.NO_CLAIM);
        }
        response.send(updated);
    }
}
