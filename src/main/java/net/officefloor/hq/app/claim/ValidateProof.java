package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks an addition of a proof before anything is written: a loaded sheet, a signed-in user and a kind of receipt or photo (none: a receipt). */
public class ValidateProof {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ProofRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            ClaimRepository repository, Out<ValidProof> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        String kindText = request.kind() == null ? "" : request.kind().trim();
        ProofKind kind = kindText.isEmpty() ? ProofKind.RECEIPT : ProofKind.parse(kindText);
        if (kind == null) {
            throw new InvalidClaimException("Choose a proof kind of receipt or photo.");
        }
        body.set(new ValidProof(id, by, kind, !kindText.isEmpty()));
    }
}
