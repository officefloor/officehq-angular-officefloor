package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a line for a claim of a sheet that exists: refused for a viewer, an archived sheet, an empty label,
 *  a quantity that is not a whole number of at least 1, or a unit amount with more than two decimals. */
public class ValidateClaimLine {
    private static final Pattern QTY = Pattern.compile("^\\d{1,6}$");
    private static final Pattern UNIT = Pattern.compile("^(\\d{1,10}(\\.\\d{0,2})?|\\.\\d{1,2})$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimLineRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<ClaimLineChange> out) throws InvalidClaimException {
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
        String label = request.label() == null ? "" : request.label().trim();
        if (label.isEmpty()) {
            throw new InvalidClaimException("A line needs a label");
        }
        if (label.length() > 250 || label.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidClaimException("A line's label is at most 250 characters on one line");
        }
        String qty = request.qty() == null ? "" : request.qty().trim();
        if (!QTY.matcher(qty).matches() || Integer.parseInt(qty) < 1) {
            throw new InvalidClaimException("A line's quantity must be a whole number of at least 1");
        }
        String unit = request.unit() == null ? "" : request.unit().trim();
        if (!UNIT.matcher(unit).matches()) {
            throw new InvalidClaimException("A line's unit amount must be a number with at most two decimals");
        }
        out.set(new ClaimLineChange(id, request.user().trim(), label, Integer.parseInt(qty), new BigDecimal(unit).setScale(2)));
    }
}
