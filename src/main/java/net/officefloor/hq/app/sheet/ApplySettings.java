package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Save a sheet's settings: the clerk limit (0.00 or more, at most two decimals; blank = no limit) and the floor
 * (0.00 or more, at most two decimals). Only the settings sent are changed; both are checked before either is
 * saved. A floor change moves live dues, so its rollup is audited.
 */
public class ApplySettings {
    private static final String AMOUNT = "\\d{1,12}(\\.\\d{1,2})?";

    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String limitText = request == null || request.clerkLimit() == null ? null : request.clerkLimit().trim();
        String floorText = request == null || request.floor() == null ? null : request.floor().trim();
        BigDecimal limit = null;
        if (limitText != null && !limitText.isEmpty()) {
            if (!limitText.matches(AMOUNT)) {
                throw new InvalidSheetException(
                        "The clerk limit must be a number of 0.00 or more with at most two decimals, or blank.");
            }
            limit = new BigDecimal(limitText).setScale(2);
        }
        BigDecimal floor = null;
        if (floorText != null) {
            if (!floorText.matches(AMOUNT)) {
                throw new InvalidSheetException("The floor must be a number of 0.00 or more with at most two decimals.");
            }
            floor = new BigDecimal(floorText).setScale(2);
        }
        store.ensure(id);
        if (limitText != null) {
            store.setClerkLimit(id, limit);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=clerk-limit",
                    "value=" + (limit == null ? "" : limit.toPlainString())));
        }
        if (floor != null) {
            Rollup before = Rollup.of(id, store);
            store.setFloor(id, floor);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=floor", "value=" + floor.toPlainString()));
            Rollup.record(before, id, user, store, audit);
        }
        sheet.set(SheetResponse.of(id, store));
    }
}
