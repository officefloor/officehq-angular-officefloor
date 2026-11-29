package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the count and the added claims. */
public class RespondWithPasted {
    public void respond(@Val PastedClaims added, ClaimRepository repository,
            ObjectResponse<ResponseEntity<PasteResponse>> response) {
        var claims = added.claims().stream().map(c -> ClaimResponse.from(c, repository)).toList();
        response.send(new ResponseEntity<>(new PasteResponse(claims.size(), claims), HttpStatus.CREATED));
    }
}
