package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the proof's kind: receipt or photo, receipt when none is chosen; any other kind is refused. */
public class ValidateProof {

    public void validate(@RequestBody(required = false) ProofRequest request, Out<ProofInput> body)
            throws InvalidClaimException {
        String raw = request == null || request.kind() == null ? "" : request.kind().trim().toLowerCase(Locale.ROOT);
        if (raw.isEmpty()) {
            body.set(new ProofInput(ProofKind.RECEIPT, false));
            return;
        }
        if (!ProofKind.isKind(raw)) {
            throw new InvalidClaimException("A proof's kind must be receipt or photo.");
        }
        body.set(new ProofInput(raw, true));
    }
}
