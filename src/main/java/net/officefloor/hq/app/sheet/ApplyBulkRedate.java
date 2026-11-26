package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Re-dates each selected claim of the sheet to the given date, in list order (people in their order, newest claim
 * first within a person), by exactly the rules of re-dating one claim; each that cannot be re-dated is left as it is
 * and counted as refused. Each re-date writes the same audit records as re-dating the claim on its own. A missing or
 * malformed date refuses the whole request (a 400) and changes nothing.
 */
public class ApplyBulkRedate {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody BulkRedateRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<BulkRedateResult> result)
            throws InvalidSheetIdException, InvalidClaimStatusException {
        String id = SheetIds.valid(sheetId);
        LocalDate date = ValidateRedate.parse(request == null ? null : request.date());
        Set<Long> selected = new LinkedHashSet<>();
        if (request != null && request.claimIds() != null) {
            request.claimIds().stream().filter(c -> c != null).forEach(selected::add);
        }
        Sheet sheet = repository.find(id);
        int done = 0;
        int refused = 0;
        if (sheet == null || repository.isViewer(id, user) || sheet.archived()) {
            refused = selected.size(); // a viewer or an archived sheet: nothing changes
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
                    ApplyRedate.redate(id, cid, date, user, audit, repository);
                    done++;
                } catch (ClaimNotFoundException | InvalidClaimStatusException | ClosedPeriodException e) {
                    refused++;
                }
            }
            sheet = repository.find(id);
        }
        result.set(new BulkRedateResult(sheet, done, refused));
    }
}
