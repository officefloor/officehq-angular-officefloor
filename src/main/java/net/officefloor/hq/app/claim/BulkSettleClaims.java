package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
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
 * as refused. All or nothing: when any selected claim would be refused, none is settled and every one counts
 * as refused; otherwise, after the claims' own lines, one BATCH_SETTLED line totals the frozen figures settled.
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
        repository.sortInListOrder(request.sheetId(), found);
        ValidStatusChange change = new ValidStatusChange(request.sheetId(), request.user(),
                ClaimStatus.Action.SETTLE, null);
        ApplyStatusChange apply = new ApplyStatusChange();
        RecordStatusChanged record = new RecordStatusChanged();
        List<ClaimResponse> settled = new ArrayList<>();
        // A viewer, or anyone on an archived sheet, changes nothing: every selected claim is refused.
        if (settings.isReadOnly(request.sheetId(), request.user())) {
            result.set(new BulkSettled(0, refused + found.size(), settled, repository.lastBatch(request.sheetId())));
            return;
        }
        // All or nothing: if any selected claim would be refused (a missing claim included), none is settled.
        boolean anyRefused = refused > 0;
        for (Claim claim : found) {
            if (anyRefused) break;
            try {
                ClosedPeriods.refuse(periods, request.sheetId(), claim.dueBy());
                ApplyStatusChange.refuse(change, claim, repository, settings);
            } catch (InvalidClaimException e) {
                anyRefused = true;
            }
        }
        if (anyRefused) {
            result.set(new BulkSettled(0, request.claimIds().size(), settled, repository.lastBatch(request.sheetId())));
            return;
        }
        for (Claim claim : found) {
            ClaimResponse[] changed = new ClaimResponse[1];
            try {
                apply.apply(change, claim, repository, settings, null, null, null, value -> changed[0] = value, value -> { });
            } catch (InvalidClaimException e) {
                refused++;
                continue;
            }
            record.record(change, changed[0], null, repository, audit, rollup);
            settled.add(changed[0]);
        }
        // Settling at least one claim makes the bulk settle the sheet's next batch; each claim it settled shows its number.
        if (!settled.isEmpty()) {
            int batch = repository.nextBatch(request.sheetId());
            settled.replaceAll(c -> {
                repository.setBatch(request.sheetId(), c.id(), batch);
                return c.withBatch(batch);
            });
            BigDecimal total = BigDecimal.ZERO;
            for (ClaimResponse c : settled) {
                if (ClaimStatus.SETTLED.name().equals(c.status()) && c.settledDue() != null && !"n/a".equals(c.settledDue())) {
                    total = total.add(new BigDecimal(c.settledDue()));
                }
            }
            audit.record("BATCH_SETTLED sheet=" + request.sheetId() + " by=" + request.user() + " batch=" + batch
                    + " count=" + settled.size() + " total=" + total.setScale(2, RoundingMode.HALF_UP).toPlainString());
        }
        result.set(new BulkSettled(settled.size(), refused, settled, repository.lastBatch(request.sheetId())));
    }
}
