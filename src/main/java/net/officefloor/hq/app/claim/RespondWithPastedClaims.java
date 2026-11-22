package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public class RespondWithPastedClaims {
    public void respond(@Val PastedClaims pasted, ObjectResponse<ResponseEntity<PasteClaimsResponse>> response) {
        response.send(new ResponseEntity<>(PasteClaimsResponse.from(pasted), HttpStatus.CREATED));
    }
}
