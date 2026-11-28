package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Re-date the selected claims together. Each is re-dated in list order — people in their list
 * positions, a person's claims newest first — by the rules of re-dating one claim (who may, which
 * statuses, closed periods, retirement), with the same CLAIM_REDATED and rollup lines; each that
 * cannot be re-dated is left as it is and counted as refused.
 */
public class BulkRedateClaims {
    public void redate(@PathVariable("sheetId") String sheetId, @RequestBody BulkRedateRequest request,
            ClaimRepository claims, PeriodRepository periods, PersonRepository people, SettingRepository settings,
            Audit audit, Rollup rollup, ObjectResponse<BulkRedateResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        String date = request == null ? null : request.date();
        List<ClaimResponse> selected = new ArrayList<>();
        int refused = BulkOpenClaims.inListOrder(id, request == null ? null : request.claimIds(), claims, selected);
        int redated = 0;
        for (ClaimResponse c : selected) {
            try {
                settings.refuseViewer(id, by);
                RedateClaim.apply(id, by, c.id(), date, claims, periods, people, settings, audit, rollup);
                redated++;
            } catch (InvalidSheetException e) {
                refused++;
            }
        }
        response.send(new BulkRedateResponse(redated, refused));
    }
}
