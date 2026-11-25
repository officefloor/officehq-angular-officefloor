package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/settle-part: part-settle an OPEN claim. The amount is split off exactly
 * as the split does, and the new claim is settled at once by the user exactly as the settle does (PENDING when the
 * clerk limit says so). The four-eyes rules and the proof rule are judged on the original claim. A split or a settle
 * that would be refused refuses the whole action and writes nothing. Writes the split's records, then the settle's.
 * Responds with the original and the new claim.
 */
public class PartSettleClaim {

    public void settlePart(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimSplitRequest request, ClaimStore store, PeriodStore periods, SettingsStore settings,
            Audit audit, Rollup rollup, ObjectResponse<ClaimSplit> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String raw = request == null || request.amount() == null ? "" : request.amount().trim();
        ClaimSplit split = SplitClaim.perform(sheet, user, claimId, raw, store, periods, settings, audit, rollup,
                claim -> ClaimStatusChanger.checkPartSettle(sheet, user, claim, store, periods, settings, rollup));
        Claim settled = ClaimStatusChanger.settleSplit(sheet, user, split.claim().id(), store, periods, settings,
                audit, rollup);
        response.send(new ClaimSplit(store.find(sheet, split.original().id()), settled));
    }
}
