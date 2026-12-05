package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the kind of the proof being added (blank: none chosen, a receipt); refuses any kind but receipt or photo. */
public class ValidateProofKind {
    public void validate(@RequestBody(required = false) ProofRequest request, Out<ProofKind> body)
            throws InvalidClaimStatusException {
        String kind = request == null || request.kind() == null ? "" : request.kind().trim().toLowerCase();
        if (kind.isEmpty()) {
            body.set(new ProofKind("receipt", false));
            return;
        }
        if (!kind.equals("receipt") && !kind.equals("photo")) {
            throw new InvalidClaimStatusException("A proof's kind must be receipt or photo.");
        }
        body.set(new ProofKind(kind, true));
    }
}
