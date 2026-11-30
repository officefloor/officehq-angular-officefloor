package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimStatus {
    public void validate(@RequestBody @Valid ClaimStatusRequest request, Out<ClaimStatusChange> body)
            throws InvalidClaimException {
        String action = request.action() == null ? "" : request.action().trim();
        String user = request.user().trim();
        body.set(switch (action) {
        case "open" -> new ClaimStatusChange(user, "OPEN", List.of("DRAFT"), "CLAIM_OPENED");
        case "settle" -> new ClaimStatusChange(user, "SETTLED", List.of("OPEN"), "CLAIM_SETTLED");
        case "void" -> new ClaimStatusChange(user, "VOID", List.of("DRAFT", "OPEN"), "CLAIM_VOIDED");
        default -> throw new InvalidClaimException("Unknown claim action: " + action + ".");
        });
    }
}
