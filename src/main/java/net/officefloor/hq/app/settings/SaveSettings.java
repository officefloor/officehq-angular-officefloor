package net.officefloor.hq.app.settings;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** PUT /api/sheets/{sheetId}/settings: save the clerk limit (blank: no limit), audit it and answer with the settings. */
public class SaveSettings {
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    public void save(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request,
            SettingsStore store, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, ObjectResponse<Settings> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String raw = request == null || request.clerkLimit() == null ? "" : request.clerkLimit().trim();
        BigDecimal limit = null;
        if (!raw.isEmpty()) {
            if (!AMOUNT.matcher(raw).matches()) {
                throw new InvalidSheetRequestException("Enter a clerk limit with up to two decimals, or leave it blank.");
            }
            limit = new BigDecimal(raw).setScale(2);
        }
        store.setClerkLimit(sheet, limit);
        audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + SignedInUser.name(user) + " key="
                + SettingsStore.CLERK_LIMIT + " value=" + (limit == null ? "" : limit.toPlainString()));
        response.send(store.load(sheet));
    }
}
