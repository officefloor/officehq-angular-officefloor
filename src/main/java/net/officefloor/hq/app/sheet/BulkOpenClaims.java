package net.officefloor.hq.app.sheet;

import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Open the selected claims together. They are taken in list order (people in the order they were added, each
 * person's claims newest first), so they are numbered in that order. Each one is opened as a single open would
 * be, with its own audit lines; one that cannot be opened (or is not on the sheet) is refused and left as it
 * is. Responds with the sheet and how many were opened and refused.
 */
public class BulkOpenClaims {
    public void open(@PathVariable("sheetId") String sheetId, @RequestBody BulkOpenRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<BulkOpenResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Set<Long> selected = new HashSet<>();
        if (request != null && request.claimIds() != null) {
            for (Long cid : request.claimIds()) {
                if (cid != null) {
                    selected.add(cid);
                }
            }
        }
        if (Viewers.is(id, user, store) || Archives.is(id, store)) {
            response.send(new BulkOpenResponse(SheetResponse.of(id, store), 0, selected.size()));
            return;
        }
        store.ensure(id);
        int opened = 0;
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            for (ClaimResponse c : p.claims()) {
                if (!selected.contains(c.id())) {
                    continue;
                }
                Rollup before = Rollup.of(id, store);
                try {
                    ApplyClaimStatus.open(id, c.id(), user, store, audit);
                } catch (InvalidSheetException refused) {
                    continue;
                }
                opened++;
                Rollup.record(before, id, user, store, audit);
            }
        }
        response.send(new BulkOpenResponse(SheetResponse.of(id, store), opened, selected.size() - opened));
    }
}
