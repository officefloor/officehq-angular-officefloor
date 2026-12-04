package net.officefloor.hq.app.person;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/transfer: a steward transfers the person to another sheet
 * by id, by the rules of {@link PersonTransfers#transfer}. Answers with the person as they now are on the
 * other sheet.
 */
public class TransferPerson {
    public void transfer(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val TransferFields fields, PersonTransfers transfers,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        Person person = transfers.person(sheet, personId);
        response.send(transfers.transfer(sheet, by, person, fields.toSheet()));
    }
}
