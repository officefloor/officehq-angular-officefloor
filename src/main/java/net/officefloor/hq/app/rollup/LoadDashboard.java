package net.officefloor.hq.app.rollup;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.consolidated.SheetTree;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * GET /api/sheets/{sheetId}/dashboard: the steward's dashboard counts for the signed-in user; every count
 * taken over the sheet and all its descendants (each counted as that sheet shows it); every count
 * null when the user's role (as it stood on the as-of date, when one is given) is not steward.
 */
public class LoadDashboard {
    public record DashboardResponse(Integer pending, Integer review, Integer overdue) {
    }

    public void load(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf,
            @RequestHeader(name = AsOfHistory.PREVIEW_HEADER, required = false) String preview, AsOfHistory history,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, SettingsStore settings,
            Rollup rollup, ObjectResponse<DashboardResponse> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String name = SignedInUser.name(user);
        // the tree as it is now (the parent links are kept outside the sheets' history)
        java.util.List<String> tree = SheetTree.descendants(settings, sheet);
        response.send(history.readTree(sheet, tree, asOf, preview, () -> {
            if (!SettingsStore.STEWARD.equals(settings.role(sheet, name))) {
                return new DashboardResponse(null, null, null);
            }
            Rollup.Dashboard d = rollup.dashboard(sheet);
            int pending = d.pending();
            int review = d.review();
            int overdue = d.overdue();
            for (String child : tree) {
                Rollup.Dashboard c = rollup.dashboard(child);
                pending += c.pending();
                review += c.review();
                overdue += c.overdue();
            }
            return new DashboardResponse(pending, review, overdue);
        }));
    }
}
