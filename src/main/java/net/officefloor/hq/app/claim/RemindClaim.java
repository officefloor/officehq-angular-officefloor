package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/remind: remind an OPEN or PENDING claim, audit it (REMIND,
 * naming the claim like every claim line) and answer with it, its reminded date now the sheet's today.
 * Refused, writing nothing, for a claim in any other status or one already reminded on the sheet's today.
 */
public class RemindClaim {
    public void remind(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimStore store, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        Claim after = store.remind(sheet, id);
        audit.record("REMIND sheet=" + sheet + " by=" + by + " person=" + store.personName(sheet, after.personId())
                + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : ""));
        response.send(after);
    }
}
