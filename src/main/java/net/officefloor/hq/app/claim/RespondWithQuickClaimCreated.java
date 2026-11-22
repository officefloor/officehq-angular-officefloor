package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public class RespondWithQuickClaimCreated {
    public void respond(@Val QuickClaim quick, ObjectResponse<ResponseEntity<QuickClaimResponse>> response) {
        response.send(new ResponseEntity<>(QuickClaimResponse.from(quick), HttpStatus.CREATED));
    }
}
