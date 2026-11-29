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
 * Moves each selected claim to the chosen person, in list order: people in the order they were added (by
 * id), newest claim first within a person. Each is moved by the rules of moving one claim (who may, the
 * closed-period check, {@link ApplyReassign} and {@link RecordClaimReassigned}), so it writes the same
 * lines. A claim that cannot move is left as it is and counted as refused.
 */
public class BulkReassignClaims {
    public void reassign(@Val ValidBulkReassign request, ClaimRepository repository, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup, Out<BulkReassigned> result) {
        List<Claim> found = new ArrayList<>();
        int refused = 0;
        for (long id : request.claimIds()) {
            var claim = repository.find(request.sheetId(), id);
            if (claim.isPresent()) found.add(claim.get());
            else refused++;
        }
        repository.sortInListOrder(request.sheetId(), found);
        List<ClaimResponse> moved = new ArrayList<>();
        // A viewer, anyone on an archived sheet, or a role that may not move claims changes nothing.
        if (settings.isReadOnly(request.sheetId(), request.user())
                || !settings.allows(request.sheetId(), request.user(), "reassign")) {
            result.set(new BulkReassigned(0, refused + found.size(), moved));
            return;
        }
        ValidReassign move = new ValidReassign(request.sheetId(), request.user(), request.toPersonId());
        RecordClaimReassigned record = new RecordClaimReassigned();
        for (Claim claim : found) {
            ClaimResponse[] changed = new ClaimResponse[1];
            Reassignment[] names = new Reassignment[1];
            try {
                ClosedPeriods.refuse(periods, request.sheetId(), claim.dueBy());
                ApplyReassign.move(move, claim, repository, value -> changed[0] = value, value -> names[0] = value);
            } catch (InvalidClaimException e) {
                refused++;
                continue;
            }
            record.record(move, changed[0], names[0], repository, audit, rollup);
            moved.add(changed[0]);
        }
        result.set(new BulkReassigned(moved.size(), refused, moved));
    }
}
