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
 * POST /api/sheets/{sheetId}/claims/bulk-void: void each selected claim, in list order (people in their list
 * order, newest claim first within a person), exactly as a single claim's void does: same rules, same
 * CLAIM_VOIDED line (with reversed= for a settled claim and reason= when the sheet has void reasons) and
 * rollup lines. One that cannot be voided is left as it is and counted as refused. While the sheet has void
 * reasons, a reason chosen from them is needed: without one every selected claim is refused.
 */
public class BulkVoidClaims {
    public void voidClaims(@PathVariable("sheetId") String sheetId, @RequestBody BulkVoidRequest request,
            ClaimStore store, PeriodStore periods, net.officefloor.hq.app.person.PersonStore people,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            net.officefloor.hq.app.voidreason.VoidReasonStore voidReasons,
            net.officefloor.hq.app.settings.SettingsStore settings,
            ObjectResponse<BulkVoidResult> response) throws InvalidSheetRequestException {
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
            response.send(new BulkVoidResult(0, ids.size(), List.of()));
            return;
        }
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        // while the sheet has void reasons, a void needs one chosen from them; with none, no reason is kept
        String voidReason = null;
        if (voidReasons.any(sheet)) {
            if (reason.isEmpty() || !voidReasons.has(sheet, reason)) {
                response.send(new BulkVoidResult(0, ids.size(), List.of()));
                return;
            }
            voidReason = reason;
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
        ClaimStatus.Transition transition = ClaimStatus.transition("void");
        List<Claim> voided = new ArrayList<>();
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
            String line = ClaimAudit.statusLine(change.made().event(), sheet, by, person, changed, reason);
            if (ClaimStatus.SETTLED.equals(change.before().status()) && ClaimStatus.VOID.equals(changed.status())) {
                // a voided settlement reverses its frozen figure
                line += " reversed=" + (change.before().due() != null ? change.before().due() : "n/a");
            }
            if (voidReason != null && ClaimStatus.VOID.equals(changed.status())) {
                voidReasons.voided(sheet, changed.id(), voidReason);
                line += " reason=" + voidReason;
            }
            audit.record(line);
            rollup.report(sheet, by, before);
            voided.add(changed);
        }
        response.send(new BulkVoidResult(voided.size(), refused, voided));
    }
}
