package net.officefloor.hq.app.sheet;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Opens each selected claim of the sheet that can be opened, in list order (people in their order, newest claim
 * first within a person), so they are numbered in that order; each that cannot be opened is left as it is and
 * counted as refused. Each opening writes the same audit records as opening the claim on its own.
 */
public class ApplyBulkOpen {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody BulkOpenRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<BulkOpenResult> result) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        BulkOutcome outcome = run(id, request == null ? null : request.claimIds(), ClaimAction.Kind.OPEN, user, audit,
                repository);
        result.set(new BulkOpenResult(outcome.sheet(), outcome.done(), outcome.refused()));
    }

    /** What a bulk action did: the sheet after it, how many selected claims went through and how many were refused. */
    record BulkOutcome(Sheet sheet, int done, int refused) {
    }

    /** Applies one action to each selected claim of the sheet, in list order (people in their order, newest claim
     *  first within a person), exactly as applying it to the claim on its own; a claim refused is left as it is. */
    static BulkOutcome run(String id, java.util.List<Long> claimIds, ClaimAction.Kind kind, String user,
            SheetAudit audit, SheetRepository repository) {
        Set<Long> selected = new LinkedHashSet<>();
        if (claimIds != null) {
            claimIds.stream().filter(c -> c != null).forEach(selected::add);
        }
        Sheet sheet = repository.find(id);
        int done = 0;
        int refused = 0;
        if (sheet != null && (repository.isViewer(id, user) || sheet.archived())) {
            refused = selected.size(); // a viewer, or anyone on an archived sheet, changes nothing
        } else if (sheet != null) {
            Set<Long> listed = new LinkedHashSet<>();
            for (Person p : sheet.people()) {
                for (Claim c : p.claims()) {
                    if (selected.contains(c.id())) {
                        listed.add(c.id());
                    }
                }
            }
            refused += selected.size() - listed.size(); // not a claim of this sheet
            java.util.List<Long> changed = new java.util.ArrayList<>();
            for (long cid : listed) {
                try {
                    ApplyClaimStatus.change(id, cid, new ClaimAction(kind, null), user, audit, repository);
                    changed.add(cid);
                    done++;
                } catch (ClaimNotFoundException | InvalidClaimStatusException | ClosedPeriodException e) {
                    refused++;
                }
            }
            if (kind == ClaimAction.Kind.SETTLE && !changed.isEmpty()) {
                repository.recordBatch(id, changed); // a bulk settle that settles any claim is a batch
            }
            sheet = repository.find(id);
        } else {
            refused = selected.size();
        }
        return new BulkOutcome(sheet, done, refused);
    }
}
