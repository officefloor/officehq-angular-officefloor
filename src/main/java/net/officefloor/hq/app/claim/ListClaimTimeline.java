package net.officefloor.hq.app.claim;

import java.math.RoundingMode;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with a claim's timeline: the audit lines about it, newest first, each as the file holds it —
 * those carrying its number, or for a claim with no number those naming its person, amount and date
 * together. A claim not on the sheet is refused.
 */
public class ListClaimTimeline {
    public void list(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimRepository repository, Audit audit, ObjectResponse<List<String>> response)
            throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        long id = ClaimIds.parse(claimId, "That claim is not on this sheet.");
        Claim claim = repository.find(sheet, id)
                .orElseThrow(() -> new InvalidClaimException("That claim is not on this sheet."));
        String number = claim.number() == null || claim.number().isBlank() ? null : claim.number();
        String person = repository.personName(sheet, claim.personId());
        String amount = claim.amount().setScale(2, RoundingMode.HALF_UP).toPlainString();
        response.send(audit.claimLines(sheet, number, person, amount, String.valueOf(claim.date())));
    }
}
