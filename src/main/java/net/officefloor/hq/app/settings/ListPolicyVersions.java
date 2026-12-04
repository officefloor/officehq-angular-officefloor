package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * GET /api/sheets/{sheetId}/policy-versions: the sheet's policy versions, oldest first, one line each as
 * {@code <version> <from or start> <key>=<value> <count of claims whose policy version it is>}.
 */
public class ListPolicyVersions {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf,
            @RequestHeader(name = AsOfHistory.PREVIEW_HEADER, required = false) String preview, AsOfHistory history,
            SettingsStore store, ObjectResponse<List<String>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(history.read(sheet, asOf, preview, () -> store.policyLines(sheet)));
    }
}
