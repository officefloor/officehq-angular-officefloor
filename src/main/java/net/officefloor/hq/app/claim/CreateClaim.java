package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** POST /api/sheets/{sheetId}/people/{personId}/claims: add a claim to a person and answer with it. */
public class CreateClaim {
    public void create(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ClaimFields fields, ClaimStore store, SheetStore sheets, ObjectResponse<Claim> response)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long person = Ids.parse(personId, ClaimStore.NO_PERSON);
        ClaimFields dated = fields.date() != null ? fields
                : new ClaimFields(fields.amount(), sheets.today(sheet), fields.note());
        response.send(store.add(sheet, person, dated));
    }
}
