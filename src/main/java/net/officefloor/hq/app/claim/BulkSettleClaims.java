package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Settles each selected claim, in list order: people in the order they were added (by id), newest claim
 * first within a person. Each is settled by exactly the steps of settling one claim (the closed-period
 * check, {@link ApplyStatusChange} and {@link RecordStatusChanged}), so it writes the same lines; a claim
 * a clerk leaves PENDING counts as settled. A claim that cannot be settled is left as it is and counted
 * as refused.
 */
public class BulkSettleClaims {
    public void settle(@Val ValidBulkSettle request, ClaimRepository repository, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup, Out<BulkSettled> result) {
        List<Claim> found = new ArrayList<>();
        int refused = 0;
        for (long id : request.claimIds()) {
            var claim = repository.find(request.sheetId(), id);
            if (claim.isPresent()) found.add(claim.get());
            else refused++;
        }
        found.sort(Comparator.comparingLong(Claim::personId).thenComparing(Claim::id, Comparator.reverseOrder()));
        ValidStatusChange change = new ValidStatusChange(request.sheetId(), request.user(),
                ClaimStatus.Action.SETTLE, null);
        ApplyStatusChange apply = new ApplyStatusChange();
        RecordStatusChanged record = new RecordStatusChanged();
        List<ClaimResponse> settled = new ArrayList<>();
        // A viewer, or anyone on an archived sheet, changes nothing: every selected claim is refused.
        if (settings.isReadOnly(request.sheetId(), request.user())) {
            result.set(new BulkSettled(0, refused + found.size(), settled));
            return;
        }
        for (Claim claim : found) {
            ClaimResponse[] changed = new ClaimResponse[1];
            try {
                ClosedPeriods.refuse(periods, request.sheetId(), claim.dueBy());
                apply.apply(change, claim, repository, settings, null, value -> changed[0] = value, value -> { });
            } catch (InvalidClaimException e) {
                refused++;
                continue;
            }
            record.record(change, changed[0], null, repository, audit, rollup);
            settled.add(changed[0]);
        }
        result.set(new BulkSettled(settled.size(), refused, settled));
    }
}
