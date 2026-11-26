package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Save a sheet's settings: the clerk limit (0.00 or more, at most two decimals; blank = no limit). */
public class ApplySettings {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String text = request == null || request.clerkLimit() == null ? "" : request.clerkLimit().trim();
        BigDecimal limit = null;
        if (!text.isEmpty()) {
            if (!text.matches("\\d{1,12}(\\.\\d{1,2})?")) {
                throw new InvalidSheetException(
                        "The clerk limit must be a number of 0.00 or more with at most two decimals, or blank.");
            }
            limit = new BigDecimal(text).setScale(2);
        }
        store.ensure(id);
        store.setClerkLimit(id, limit);
        audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=clerk-limit",
                "value=" + (limit == null ? "" : limit.toPlainString())));
        sheet.set(SheetResponse.of(id, store));
    }
}
