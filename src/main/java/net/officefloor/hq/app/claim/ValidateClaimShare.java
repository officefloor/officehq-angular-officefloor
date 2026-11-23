package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and validate sharing a claim on a sheet that exists: refused for a viewer, an archived sheet, no person chosen
 * or a share that is not a percent with at most two decimals above 0.00 and at most 100.00.
 */
public class ValidateClaimShare {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimShareRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<ClaimShareChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isViewer(id, user)) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        long personId;
        try {
            personId = Long.parseLong(request.personId() == null ? "" : request.personId().trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("Choose a person to share the claim with");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (!text.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new InvalidClaimException("A share is a percent with two decimals, e.g. 25.00");
        }
        BigDecimal share = new BigDecimal(text).setScale(2);
        if (share.signum() <= 0) {
            throw new InvalidClaimException("A share is more than 0.00");
        }
        if (share.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidClaimException("A share is at most 100.00");
        }
        out.set(new ClaimShareChange(id, user, personId, share));
    }
}
