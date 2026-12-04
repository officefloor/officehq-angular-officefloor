package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/shares: share a claim with another person on the sheet, who then
 * holds the given percent (two decimals, more than 0.00) of its due; audits it (CLAIM_SHARED naming the claim,
 * ending with=&lt;person&gt; share=&lt;share&gt;, then the roll-up) and answers with the claim. Refused, writing
 * nothing, for the claim's own person, a person already holding a share, shares totalling more than 100.00, or a
 * SETTLED, VOID or DELETED claim.
 */
public class ShareClaim {
    public void share(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ShareRequest request, ClaimStore store, PersonStore people,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        String who = request == null || request.personId() == null ? "" : request.personId().trim();
        if (who.isEmpty()) {
            throw new InvalidSheetRequestException("Choose the person to share the claim with.");
        }
        long personId = Ids.parse(who, "No such person on this sheet.");
        Person holder = people.find(sheet, personId);
        if (holder == null) {
            throw new InvalidSheetRequestException("No such person on this sheet.");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (!text.matches("\\d{1,3}\\.\\d{2}")) {
            throw new InvalidSheetRequestException("A share is a percent with two decimals.");
        }
        BigDecimal share = new BigDecimal(text);
        if (share.signum() <= 0) {
            throw new InvalidSheetRequestException("A share must be more than 0.00.");
        }
        if (share.compareTo(new BigDecimal("100.00")) > 0) {
            throw new InvalidSheetRequestException("A claim's shares cannot total more than 100.00.");
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim after = store.share(sheet, id, personId, share);
        audit.record("CLAIM_SHARED sheet=" + sheet + " by=" + by + " person="
                + store.personName(sheet, after.personId()) + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : "") + " with=" + holder.name()
                + " share=" + share.setScale(2).toPlainString());
        rollup.report(sheet, by, before);
        response.send(after);
    }
}
