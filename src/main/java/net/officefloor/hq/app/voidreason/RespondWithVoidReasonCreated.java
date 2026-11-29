package net.officefloor.hq.app.voidreason;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the added void reason (no claim voided with it yet). */
public class RespondWithVoidReasonCreated {
    public void respond(@Val ValidVoidReason reason, ObjectResponse<ResponseEntity<VoidReasonResponse>> response) {
        response.send(new ResponseEntity<>(new VoidReasonResponse(reason.reason(), 0), HttpStatus.CREATED));
    }
}
