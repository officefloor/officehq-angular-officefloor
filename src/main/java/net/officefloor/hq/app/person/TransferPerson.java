package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Transfer a person to another sheet by id, by the rules of {@link PersonTransfers}. */
public class TransferPerson {
    public void transfer(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val TransferRequest request, PersonTransfers transfers, Out<TransferResponse> transferred)
            throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        transferred.set(transfers.transfer(sheetId, personId, request.user(), request.toSheet()));
    }
}
