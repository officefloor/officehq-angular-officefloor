package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Void the selected claims together, with one void reason. Each is voided in list order — people in their
 * list positions, a person's claims newest first — exactly as voiding it alone would (its CLAIM_VOIDED and
 * rollup lines); each that cannot be voided is left as it is and counted as refused.
 */
public class BulkVoidClaims {
    public void voidClaims(@PathVariable("sheetId") String sheetId, @RequestBody BulkVoidRequest request,
            ClaimRepository claims, PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup,
            WatchRepository watches, ObjectResponse<BulkVoidResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        String reason = request == null ? null : request.reason();
        List<ClaimResponse> selected = new ArrayList<>();
        int refused = BulkOpenClaims.inListOrder(id, request == null ? null : request.claimIds(), claims, selected);
        int voided = 0;
        for (ClaimResponse c : selected) {
            try {
                ChangeClaimStatus.apply(id, by, c.id(), "void", reason, claims, periods, settings, audit, rollup,
                        watches);
                voided++;
            } catch (InvalidSheetException e) {
                refused++;
            }
        }
        response.send(new BulkVoidResponse(voided, refused));
    }
}
