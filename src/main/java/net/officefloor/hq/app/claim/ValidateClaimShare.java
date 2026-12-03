package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a share: a person is chosen and the share is a figure of at most two decimals above 0.00 and at most 100.00. */
public class ValidateClaimShare {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid ClaimShareRequest request, Out<ClaimShareChange> body)
            throws ViewerRefusedException, InvalidClaimException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        if (request.personId() == null) {
            throw new InvalidClaimException("Choose a person to share the claim with.");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (!text.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new InvalidClaimException("A share must be a percent with at most two decimals.");
        }
        BigDecimal share = new BigDecimal(text).setScale(2);
        if (share.signum() <= 0 || share.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidClaimException("A share must be more than 0.00 and at most 100.00.");
        }
        body.set(new ClaimShareChange(request.user().trim(), request.personId(), share));
    }
}
