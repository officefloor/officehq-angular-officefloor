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
 * POST /api/sheets/{sheetId}/claims/bulk-open: open each selected claim that can be opened, in list
 * order (people in their list order, newest claim first within a person), so they are
 * numbered in that order. Each that cannot be opened (no such claim, not a draft, dated in a closed
 * period) is left as it is and counted as refused. Each opened claim is audited as a single open is.
 */
public class BulkOpenClaims {
    public void open(@PathVariable("sheetId") String sheetId, @RequestBody BulkOpenRequest request,
            ClaimStore store, PeriodStore periods, net.officefloor.hq.app.person.PersonStore people,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            net.officefloor.hq.app.settings.SettingsStore settings,
            ObjectResponse<BulkOpenResult> response) throws InvalidSheetRequestException {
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
            response.send(new BulkOpenResult(0, ids.size(), List.of()));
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
        ClaimStatus.Transition transition = ClaimStatus.transition("open");
        List<Claim> opened = new ArrayList<>();
        for (Claim c : found) {
            Rollup.Snapshot before;
            Claim changed;
            ClaimStatus.Transition made;
            try {
                periods.refuseIfClosed(sheet, java.time.LocalDate.parse(c.dueBy()));
                if (ClaimStatus.DRAFT.equals(c.status())) {
                    periods.refuseIfCapped(sheet, c.personId(), java.time.LocalDate.parse(c.dueBy()));
                    settings.refuseIfAtMaxOpen(sheet, c.personId());
                }
                before = rollup.snapshot(sheet);
                ClaimStore.Changed change = store.changeStatus(sheet, c.id(), transition, by);
                changed = change.after();
                made = change.made();
            } catch (InvalidSheetRequestException e) {
                refused++;
                continue;
            }
            String number = changed.number();
            // a claim that went to REVIEW counts as opened
            audit.record(made.event() + " sheet=" + sheet + " by=" + by + " person="
                    + store.personName(sheet, changed.personId()) + " amount=" + changed.amount() + " date="
                    + changed.date() + (number != null ? " number=" + number : ""));
            rollup.report(sheet, by, before);
            opened.add(changed);
        }
        response.send(new BulkOpenResult(opened.size(), refused, opened));
    }
}
