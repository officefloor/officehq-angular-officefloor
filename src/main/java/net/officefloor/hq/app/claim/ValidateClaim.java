package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a claim's amount, date and note on a sheet that exists. */
public class ValidateClaim {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<ClaimChange> out) throws InvalidClaimException {
        if (settings.isViewer(sheetId, request == null ? null : request.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        out.set(ClaimRules.check(sheetId, request, sheets));
    }
}
