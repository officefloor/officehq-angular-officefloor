package net.officefloor.hq.app.person;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/transfer-undo: a steward undoes the transfer that brought the
 * person here, on the sheet-today they arrived (see {@link PersonTransfers#undo}). Answers with the person as
 * they now are on the sheet they came from.
 */
public class UndoTransfer {
    public void undo(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            PersonTransfers transfers, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        Person person = transfers.person(sheet, personId);
        response.send(transfers.undo(sheet, by, person));
    }
}
