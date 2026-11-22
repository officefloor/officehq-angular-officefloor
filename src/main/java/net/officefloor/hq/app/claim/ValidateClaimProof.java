package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate adding a proof to a claim on a sheet that exists. */
public class ValidateClaimProof {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimProofRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<ClaimProofChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String kind = request.kind() == null || request.kind().isBlank() ? null : request.kind().trim().toLowerCase(java.util.Locale.ROOT);
        if (kind != null && !SettingsRepository.PROOF_KIND_LIST.contains(kind)) {
            throw new InvalidClaimException("A proof's kind must be receipt or photo");
        }
        out.set(new ClaimProofChange(id, request.user().trim(), kind));
    }
}
