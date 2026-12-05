package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the claim just added. */
public class RespondWithClaimCreated {
    public void respond(@Parameter Claim claim, ClaimLog log, ObjectResponse<ResponseEntity<ClaimResponse>> response) {
        response.send(new ResponseEntity<>(ClaimResponse.from(claim, log.lines(claim.sheetId(), claim.id())), HttpStatus.CREATED));
    }
}
