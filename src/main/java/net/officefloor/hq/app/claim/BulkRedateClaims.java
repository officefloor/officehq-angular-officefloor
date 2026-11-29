package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Re-dates each selected claim, in list order: people in the order they were added (by id), newest claim
 * first within a person. Each is re-dated by the rules of re-dating one claim (only a steward, the
 * closed-period and retirement checks of {@link LoadClaimForRedate}, {@link ApplyRedate} and
 * {@link RecordClaimRedated}), so it writes the same lines. A claim that cannot be re-dated is left as it
 * is and counted as refused.
 */
public class BulkRedateClaims {
    public void redate(@Val ValidBulkRedate request, ClaimRepository repository, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup, Out<BulkRedated> result) {
        List<Claim> found = new ArrayList<>();
        int refused = 0;
        for (long id : request.claimIds()) {
            var claim = repository.find(request.sheetId(), id);
            if (claim.isPresent()) found.add(claim.get());
            else refused++;
        }
        repository.sortInListOrder(request.sheetId(), found);
        List<ClaimResponse> redated = new ArrayList<>();
        // A viewer, anyone on an archived sheet, or anyone but a steward changes nothing.
        if (settings.isReadOnly(request.sheetId(), request.user())
                || !SettingRepository.STEWARD.equals(settings.roleOf(request.sheetId(), request.user()))) {
            result.set(new BulkRedated(0, refused + found.size(), redated));
            return;
        }
        ValidRedate redate = new ValidRedate(request.sheetId(), request.user(), request.date());
        RecordClaimRedated record = new RecordClaimRedated();
        for (Claim claim : found) {
            ClaimResponse[] changed = new ClaimResponse[1];
            Redating[] dates = new Redating[1];
            try {
                LoadClaimForRedate.refuse(redate, claim, repository, periods);
                ApplyRedate.redate(redate, claim, repository, value -> changed[0] = value, value -> dates[0] = value);
            } catch (InvalidClaimException e) {
                refused++;
                continue;
            }
            record.record(redate, changed[0], dates[0], repository, audit, rollup);
            redated.add(changed[0]);
        }
        result.set(new BulkRedated(redated.size(), refused, redated));
    }
}
