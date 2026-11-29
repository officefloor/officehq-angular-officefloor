package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a split before anything is written: a loaded sheet, a signed-in user, an amount above 0.00. */
public class ValidateSplit {
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody SplitRequest request,
            net.officefloor.hq.app.setting.SettingRepository viewerRoles, ClaimRepository repository,
            Out<ValidSplit> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        if (amount.isEmpty()) {
            throw new InvalidClaimException("Enter the amount to split off.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidClaimException("Enter the amount to split off with at most two decimals.");
        }
        BigDecimal value = new BigDecimal(amount).setScale(2);
        if (value.signum() <= 0) {
            throw new InvalidClaimException("Split off an amount above 0.00.");
        }
        body.set(new ValidSplit(id, by, value));
    }
}
