package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public class RespondWithClaimSplit {
    public void respond(@Val ClaimSplit split, ObjectResponse<ResponseEntity<ClaimSplitResponse>> response) {
        response.send(new ResponseEntity<>(ClaimSplitResponse.from(split), HttpStatus.CREATED));
    }
}
