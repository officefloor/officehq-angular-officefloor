package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Re-date the selected claims together to one date. They are taken in list order (people in their list
 * positions, each person's claims newest first). Each one is re-dated as a single re-date would be, with its own
 * CLAIM_REDATED and rollup lines; one that cannot be re-dated (or is not on the sheet) is refused and left as it
 * is. A blank or malformed date refuses the whole action. Responds with the sheet and how many were re-dated and
 * refused.
 */
public class BulkRedateClaims {
    public void redate(@PathVariable("sheetId") String sheetId, @RequestBody BulkRedateRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<BulkRedateResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        LocalDate date = RedateClaim.date(new RedateRequest(request == null ? null : request.date()));
        Set<Long> selected = new HashSet<>();
        if (request != null && request.claimIds() != null) {
            for (Long cid : request.claimIds()) {
                if (cid != null) {
                    selected.add(cid);
                }
            }
        }
        if (Viewers.is(id, user, store) || Archives.is(id, store)) {
            response.send(new BulkRedateResponse(SheetResponse.of(id, store), 0, selected.size()));
            return;
        }
        store.ensure(id);
        int redated = 0;
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            for (ClaimResponse c : p.claims()) {
                if (!selected.contains(c.id())) {
                    continue;
                }
                Rollup before = Rollup.of(id, store);
                try {
                    RedateClaim.redate(id, c.id(), date, user, store, audit);
                } catch (InvalidSheetException refused) {
                    continue;
                }
                redated++;
                Rollup.record(before, id, user, store, audit);
            }
        }
        response.send(new BulkRedateResponse(SheetResponse.of(id, store), redated, selected.size() - redated));
    }
}
