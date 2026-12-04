package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/claims/bulk-settle: settle each selected claim by the signed-in user, in list
 * order (people in their list order, newest claim first within a person), by exactly the rules of
 * settling one claim. A claim that goes to PENDING counts as settled; one that cannot be settled is left as
 * it is and counted as refused. Each settled claim is audited as a single settle is.
 * All or nothing: when any selected claim would be refused, none is settled and every one counts as refused.
 * A bulk settle that settles at least one claim is a batch (audited BATCH_SETTLED after the claims' lines): each claim it settled carries the batch's number.
 */
public class BulkSettleClaims {
    public void settle(@PathVariable("sheetId") String sheetId, @RequestBody BulkSettleRequest request,
            ClaimStore store, PeriodStore periods, net.officefloor.hq.app.person.PersonStore people, net.officefloor.hq.app.sheet.SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            net.officefloor.hq.app.person.WatchStore watches,
            net.officefloor.hq.app.settings.SettingsStore settings,
            ObjectResponse<BulkSettleResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        Set<Long> ids = new LinkedHashSet<>();
        if (request != null && request.ids() != null) {
            for (Long id : request.ids()) {
                if (id != null) ids.add(id);
            }
        }
        if (settings.isViewer(sheet, by) || settings.isArchived(sheet)) {
            // a viewer, or anyone on an archived sheet, changes nothing: every selected claim is refused
            response.send(new BulkSettleResult(0, ids.size(), List.of(), null));
            return;
        }
        List<Claim> found = new ArrayList<>();
        int refused = 0;
        for (long id : ids) {
            Claim c = store.find(sheet, id);
            if (c == null) {
                refused++;
            } else {
                found.add(c);
            }
        }
        java.util.Map<Long, Integer> positions = people.positions(sheet);
        found.sort(Comparator.<Claim>comparingInt(c -> positions.getOrDefault(c.personId(), Integer.MAX_VALUE))
                .thenComparing(Comparator.comparingLong(Claim::listed).reversed()));
        ClaimStatus.Transition transition = ClaimStatus.transition("settle");
        // all or nothing: when any selected claim would be refused, none is settled and every one is refused
        boolean anyRefused = refused > 0;
        for (Claim c : found) {
            if (anyRefused) break;
            try {
                periods.refuseIfClosed(sheet, java.time.LocalDate.parse(c.dueBy()));
                store.checkStatus(sheet, c.id(), transition, by);
            } catch (InvalidSheetRequestException e) {
                anyRefused = true;
            }
        }
        if (anyRefused) {
            response.send(new BulkSettleResult(0, ids.size(), List.of(), null));
            return;
        }
        List<Claim> settled = new ArrayList<>();
        java.math.BigDecimal total = java.math.BigDecimal.ZERO.setScale(2);
        for (Claim c : found) {
            Rollup.Snapshot before;
            ClaimStore.Changed change;
            try {
                periods.refuseIfClosed(sheet, java.time.LocalDate.parse(c.dueBy()));
                before = rollup.snapshot(sheet);
                change = store.changeStatus(sheet, c.id(), transition, by);
            } catch (InvalidSheetRequestException e) {
                refused++;
                continue;
            }
            Claim changed = change.after();
            String person = store.personName(sheet, changed.personId());
            audit.record(ClaimAudit.statusLine(change.made().event(), sheet, by, person, changed, ""));
            if (ClaimStatus.SETTLED.equals(changed.status())) {
                Notify.watchers(audit, watches, sheet, by, person, changed);
            }
            rollup.report(sheet, by, before);
            settled.add(changed);
            if (ClaimStatus.SETTLED.equals(changed.status()) && changed.due() != null) {
                total = total.add(new java.math.BigDecimal(changed.due()));
            }
        }
        Integer batch = null;
        if (!settled.isEmpty()) {
            // a bulk settle that settles at least one claim is the sheet's next batch
            batch = sheets.nextBatch(sheet);
            settled = store.assignBatch(sheet, settled, batch);
            audit.record("BATCH_SETTLED sheet=" + sheet + " by=" + by + " batch=" + batch + " count="
                    + settled.size() + " total=" + total.setScale(2).toPlainString());
        }
        response.send(new BulkSettleResult(settled.size(), refused, settled, batch));
    }
}
