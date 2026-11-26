package net.officefloor.hq.app.sheet;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Moves each selected claim of the sheet to the chosen person, in list order (people in their order, newest claim
 * first within a person), by exactly the rules of moving one claim; each that cannot be moved is left as it is and
 * counted as refused. Each move writes the same audit records as moving the claim on its own.
 */
public class ApplyBulkReassign {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody BulkReassignRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<BulkReassignResult> result) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        Set<Long> selected = new LinkedHashSet<>();
        if (request != null && request.claimIds() != null) {
            request.claimIds().stream().filter(c -> c != null).forEach(selected::add);
        }
        Long toId = request == null ? null : request.personId();
        Sheet sheet = repository.find(id);
        int done = 0;
        int refused = 0;
        if (sheet == null || toId == null || repository.isViewer(id, user) || sheet.archived()) {
            refused = selected.size(); // no person chosen, a viewer, or an archived sheet: nothing changes
        } else {
            Set<Long> listed = new LinkedHashSet<>();
            for (Person p : sheet.people()) {
                for (Claim c : p.claims()) {
                    if (selected.contains(c.id())) {
                        listed.add(c.id());
                    }
                }
            }
            refused += selected.size() - listed.size(); // not a claim of this sheet
            for (long cid : listed) {
                try {
                    ApplyReassign.move(id, cid, toId, true, user, audit, repository);
                    done++;
                } catch (ClaimNotFoundException | InvalidClaimStatusException | ClosedPeriodException e) {
                    refused++;
                }
            }
            sheet = repository.find(id);
        }
        result.set(new BulkReassignResult(sheet, done, refused));
    }
}
