package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithTransfer {
    public void respond(@Val TransferResponse transfer, ObjectResponse<TransferResponse> response) {
        response.send(transfer);
    }
}
