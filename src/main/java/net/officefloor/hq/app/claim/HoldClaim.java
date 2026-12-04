package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/hold: toggle an OPEN or PENDING claim's hold — hold it
 * (CLAIM_HELD) or release it (CLAIM_RELEASED), naming the claim, then the roll-up — and answer with it. A held
 * claim counts in no live total unless bound by a statement, exactly as a held person's claims. Refused,
 * writing nothing, for a claim of any other status.
 */
public class HoldClaim {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimStore store, @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            Rollup rollup, ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim after = store.toggleHold(sheet, id);
        audit.record((after.held() ? "CLAIM_HELD" : "CLAIM_RELEASED") + " sheet=" + sheet + " by=" + by + " person="
                + store.personName(sheet, after.personId()) + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : ""));
        rollup.report(sheet, by, before);
        response.send(after);
    }
}
