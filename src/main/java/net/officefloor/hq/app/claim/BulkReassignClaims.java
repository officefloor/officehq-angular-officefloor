package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/claims/bulk-reassign: move each selected claim to the chosen person, in list
 * order (people in their list order, newest claim first within a person), by exactly the rules of
 * moving one claim (who may, which statuses, closed periods, retirement), each audited as a single move is
 * (CLAIM_REASSIGNED, then the roll-up). A claim that cannot be moved is left as it is and counted as refused.
 */
public class BulkReassignClaims {
    public void reassign(@PathVariable("sheetId") String sheetId, @RequestBody BulkReassignRequest request,
            ClaimStore store, PeriodStore periods, PersonStore people, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<BulkReassignResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (request == null || request.personId() == null) {
            throw new InvalidSheetRequestException("Choose the person to move the claims to.");
        }
        Set<Long> ids = new LinkedHashSet<>();
        if (request.ids() != null) {
            for (Long id : request.ids()) {
                if (id != null) ids.add(id);
            }
        }
        if (settings.isViewer(sheet, by) || settings.isArchived(sheet) || !settings.allowed(sheet, by, "reassign")) {
            // a user who may not move a claim changes nothing: every selected claim is refused
            response.send(new BulkReassignResult(0, ids.size(), List.of()));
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
        long to = request.personId();
        List<Claim> moved = new ArrayList<>();
        for (Claim c : found) {
            try {
                moved.add(ReassignClaim.moveOne(sheet, by, c.id(), to, true, store, periods, people, audit, rollup));
            } catch (InvalidSheetRequestException e) {
                refused++;
            }
        }
        response.send(new BulkReassignResult(moved.size(), refused, moved));
    }
}
