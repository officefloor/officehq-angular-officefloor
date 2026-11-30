package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a share before anything is written: not a viewer, a signed-in user, a loaded sheet, a person and a share above 0.00. */
public class ValidateShare {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ShareRequest request,
            net.officefloor.hq.app.setting.SettingRepository viewerRoles, ClaimRepository repository,
            Out<ValidShare> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        if (request.personId() == null) {
            throw new InvalidClaimException("Choose the person to share the claim with.");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (!text.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new InvalidClaimException("Enter the share as a percent with up to two decimals.");
        }
        BigDecimal share = new BigDecimal(text).setScale(2);
        if (share.signum() <= 0) {
            throw new InvalidClaimException("A share must be more than 0.00.");
        }
        if (share.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidClaimException("A claim's shares cannot total more than 100.00.");
        }
        body.set(new ValidShare(id, by, request.personId(), share));
    }
}
