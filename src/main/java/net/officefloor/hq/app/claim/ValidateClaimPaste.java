package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the pasted text from the body (empty when it has none). */
public class ValidateClaimPaste {
    public void validate(@RequestBody ClaimPasteRequest request, Out<ClaimPasteRequest> body) {
        body.set(request == null || request.text() == null ? new ClaimPasteRequest("") : request);
    }
}
