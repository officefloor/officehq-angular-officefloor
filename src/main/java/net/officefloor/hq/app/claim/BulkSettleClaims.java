package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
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
 * Settle the selected claims together, all or nothing: when any of them cannot be settled by the user (any
 * refusal settling it alone would give; going to PENDING is not one), none is settled, every one counts as
 * refused and nothing is written. Otherwise each is settled in list order — people in their list positions, a
 * person's claims newest first — exactly as settling it alone would (one that goes to PENDING counts as
 * settled), followed by one BATCH_SETTLED line with the batch's count and the frozen figures of those
 * SETTLED added up. One that settles at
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
        // All or nothing: one claim the signed-in user cannot settle refuses them all, writing nothing.
        boolean refusedAny = refused > 0;
        for (ClaimResponse c : selected) {
            if (refusedAny) break;
            try {
                ChangeClaimStatus.check(id, by, c.id(), "settle", claims, periods, settings, audit, rollup, watches);
            } catch (InvalidSheetException e) {
                refusedAny = true;
            }
        }
        if (refusedAny) {
            response.send(new BulkSettleResponse(0, refused + selected.size(), claims.lastBatch(id)));
            return;
        }
        int settled = 0;
        Integer batch = null;
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (ClaimResponse c : selected) {
            try {
                ClaimResponse done = ChangeClaimStatus.apply(id, by, c.id(), "settle", claims, periods, settings, audit,
                        rollup, watches);
                settled++;
                if ("SETTLED".equals(done.status()) && done.settledDue() != null)
                    total = total.add(new BigDecimal(done.settledDue()));
                // The first claim it settles makes this bulk settle a batch.
                if (batch == null) batch = claims.nextBatch(id, by);
                claims.setBatch(id, c.id(), batch);
            } catch (InvalidSheetException e) {
                refused++;
            }
        }
        if (batch != null)
            audit.record("BATCH_SETTLED sheet=" + id + " by=" + by + " batch=" + batch + " count=" + settled
                    + " total=" + total.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        response.send(new BulkSettleResponse(settled, refused, claims.lastBatch(id)));
    }
}
