package net.officefloor.hq.app.voidreason;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the void reason just added. */
public class RespondWithVoidReasonCreated {
    public void respond(@Parameter VoidReason reason, ObjectResponse<ResponseEntity<VoidReasonResponse>> response) {
        response.send(new ResponseEntity<>(new VoidReasonResponse(reason.reason()), HttpStatus.CREATED));
    }
}
