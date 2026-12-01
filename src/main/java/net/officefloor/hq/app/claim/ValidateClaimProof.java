package net.officefloor.hq.app.claim;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimProof {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid ClaimProofRequest request, Out<ClaimProof> body) throws ViewerRefusedException, InvalidClaimException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String kind = request.kind() == null || request.kind().isBlank() ? null : request.kind().trim();
        if (kind != null && !SettingsRepository.PROOF_KIND_VALUES.contains(kind)) {
            throw new InvalidClaimException("A proof's kind must be receipt or photo.");
        }
        body.set(new ClaimProof(request.user().trim(), kind));
    }
}
