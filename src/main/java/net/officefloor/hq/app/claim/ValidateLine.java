package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a claim line before anything is written: not a viewer nor an archived sheet, a signed-in user, a
 * loaded sheet, a label, a whole quantity of at least 1 and a unit amount with at most two decimals.
 */
public class ValidateLine {

    private static final Pattern QTY = Pattern.compile("\\d{1,9}");

    private static final Pattern UNIT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody LineRequest request,
            SettingRepository viewerRoles, ClaimRepository repository, Out<ValidLine> body) throws InvalidClaimException {
        ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        String label = request.label() == null ? "" : request.label().trim();
        String qty = request.qty() == null ? "" : request.qty().trim();
        String unit = request.unit() == null ? "" : request.unit().trim();
        if (label.isEmpty()) {
            throw new InvalidClaimException("Enter the line's label.");
        }
        if (label.length() > 200) {
            throw new InvalidClaimException("A line's label is at most 200 characters.");
        }
        if (!QTY.matcher(qty).matches() || Integer.parseInt(qty) < 1) {
            throw new InvalidClaimException("Enter the quantity as a whole number of at least 1.");
        }
        if (!UNIT.matcher(unit).matches()) {
            throw new InvalidClaimException("Enter the unit amount with at most two decimals.");
        }
        body.set(new ValidLine(id, by, label, Integer.parseInt(qty), new BigDecimal(unit).setScale(2)));
    }
}
