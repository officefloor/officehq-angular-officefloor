package net.officefloor.hq.app.rollup;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * GET /api/sheets/{sheetId}/dashboard: the steward's dashboard counts for the signed-in user; every count
 * null when the user's role (as it stood on the as-of date, when one is given) is not steward.
 */
public class LoadDashboard {
    public record DashboardResponse(Integer pending, Integer review, Integer overdue) {
    }

    public void load(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf, AsOfHistory history,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, SettingsStore settings,
            Rollup rollup, ObjectResponse<DashboardResponse> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String name = SignedInUser.name(user);
        response.send(history.read(sheet, asOf, () -> {
            if (!SettingsStore.STEWARD.equals(settings.role(sheet, name))) {
                return new DashboardResponse(null, null, null);
            }
            Rollup.Dashboard d = rollup.dashboard(sheet);
            return new DashboardResponse(d.pending(), d.review(), d.overdue());
        }));
    }
}
