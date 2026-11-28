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
 * Settle the selected claims together. Each is settled in list order — people in the order added, a
 * person's claims newest first — exactly as settling it alone would (one that goes to PENDING counts
 * as settled); each that cannot be settled is left as it is and counted as refused. One that settles at
 * least one claim is the sheet's next settle batch, and each claim it settled carries the batch's number.
 */
public class BulkSettleClaims {
    public void settle(@PathVariable("sheetId") String sheetId, @RequestBody BulkSettleRequest request,
            ClaimRepository claims, PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup,
            WatchRepository watches, ObjectResponse<BulkSettleResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        List<ClaimResponse> selected = new ArrayList<>();
        int refused = BulkOpenClaims.inListOrder(id, request == null ? null : request.claimIds(), claims, selected);
        int settled = 0;
        Integer batch = null;
        for (ClaimResponse c : selected) {
            try {
                ChangeClaimStatus.apply(id, by, c.id(), "settle", claims, periods, settings, audit, rollup, watches);
                settled++;
                // The first claim it settles makes this bulk settle a batch.
                if (batch == null) batch = claims.nextBatch(id, by);
                claims.setBatch(id, c.id(), batch);
            } catch (InvalidSheetException e) {
                refused++;
            }
        }
        response.send(new BulkSettleResponse(settled, refused, claims.lastBatch(id)));
    }
}
