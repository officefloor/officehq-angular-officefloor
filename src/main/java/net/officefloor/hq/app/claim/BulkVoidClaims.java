package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.voidreason.VoidReasonRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Voids each selected claim, in list order: people in the order they were added (by id), newest claim
 * first within a person. Each is voided by exactly the steps of voiding one claim (the viewer and void
 * reason checks, the closed-period check, {@link ApplyStatusChange} and {@link RecordStatusChanged}), so
 * it writes the same lines: its CLAIM_VOIDED line, then the figures it moved. A claim that cannot be
 * voided is left as it is and counted as refused.
 */
public class BulkVoidClaims {
    public void voidClaims(@Val ValidBulkVoid request, ClaimRepository repository, PeriodRepository periods,
            SettingRepository settings, VoidReasonRepository voidReasons, Audit audit, Rollup rollup,
            Out<BulkVoided> result) {
        List<Claim> found = new ArrayList<>();
        int refused = 0;
        for (long id : request.claimIds()) {
            var claim = repository.find(request.sheetId(), id);
            if (claim.isPresent()) found.add(claim.get());
            else refused++;
        }
        repository.sortInListOrder(request.sheetId(), found);
        List<ClaimResponse> voided = new ArrayList<>();
        // A viewer, or anyone on an archived sheet, changes nothing: every selected claim is refused.
        if (settings.isViewer(request.sheetId(), request.user()) || settings.isArchived(request.sheetId())) {
            result.set(new BulkVoided(0, refused + found.size(), voided));
            return;
        }
        // While the sheet has void reasons, a void needs one chosen from the list: without it, every claim is refused.
        String reason = null;
        List<String> reasons = voidReasons.reasons(request.sheetId());
        if (!reasons.isEmpty()) {
            reason = reasons.stream().filter(request.reason()::equals).findFirst().orElse(null);
            if (reason == null) {
                result.set(new BulkVoided(0, refused + found.size(), voided));
                return;
            }
        }
        ValidStatusChange change = new ValidStatusChange(request.sheetId(), request.user(),
                ClaimStatus.Action.VOID, reason);
        ApplyStatusChange apply = new ApplyStatusChange();
        RecordStatusChanged record = new RecordStatusChanged();
        for (Claim claim : found) {
            ClaimResponse[] changed = new ClaimResponse[1];
            Resettlement[] resettlement = new Resettlement[1];
            try {
                ClosedPeriods.refuse(periods, request.sheetId(), claim.dueBy());
                apply.apply(change, claim, repository, settings, voidReasons, null, null, value -> changed[0] = value,
                        value -> resettlement[0] = value);
            } catch (InvalidClaimException e) {
                refused++;
                continue;
            }
            record.record(change, changed[0], resettlement[0], repository, audit, rollup);
            voided.add(changed[0]);
        }
        result.set(new BulkVoided(voided.size(), refused, voided));
    }
}
