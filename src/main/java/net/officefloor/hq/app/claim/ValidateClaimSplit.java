package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a split of a claim on a sheet that exists: an amount more than 0.00 with at most two decimals. */
public class ValidateClaimSplit {
    private static final Pattern AMOUNT = Pattern.compile("^(\\d{1,12}(\\.\\d{0,2})?|\\.\\d{1,2})$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimSplitRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<ClaimSplitChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        if (settings.isViewer(id, request.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String raw = request.amount() == null ? "" : request.amount().trim();
        if (raw.isEmpty()) {
            throw new InvalidClaimException("Type the amount to split off");
        }
        if (!AMOUNT.matcher(raw).matches()) {
            throw new InvalidClaimException("The amount to split off must be a number with at most two decimals");
        }
        BigDecimal amount = new BigDecimal(raw).setScale(2);
        if (amount.signum() <= 0) {
            throw new InvalidClaimException("The amount to split off must be more than 0.00");
        }
        out.set(new ClaimSplitChange(id, request.user().trim(), amount));
    }
}
