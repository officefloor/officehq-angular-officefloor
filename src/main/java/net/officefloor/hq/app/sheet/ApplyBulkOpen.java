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
        Set<Long> selected = new LinkedHashSet<>();
        if (request != null && request.claimIds() != null) {
            request.claimIds().stream().filter(c -> c != null).forEach(selected::add);
        }
        Sheet sheet = repository.find(id);
        int opened = 0;
        int refused = 0;
        if (sheet != null) {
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
                    sheet = ApplyClaimStatus.change(id, cid, new ClaimAction(ClaimAction.Kind.OPEN, null), user, audit, repository);
                    opened++;
                } catch (ClaimNotFoundException | InvalidClaimStatusException | ClosedPeriodException e) {
                    refused++;
                }
            }
            sheet = repository.find(id);
        } else {
            refused = selected.size();
        }
        result.set(new BulkOpenResult(sheet, opened, refused));
    }
}
