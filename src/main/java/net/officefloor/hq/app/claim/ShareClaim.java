package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Share a claim with another person on the sheet: they hold a share (percent, two decimals, above 0.00)
 * of the claim's due; writes CLAIM_SHARED, then the figures it moved. The claim's own person, a person
 * already holding a share of it, shares totalling above 100.00, and a SETTLED, VOID or DELETED claim are
 * refused, writing nothing.
 */
public class ShareClaim {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public void share(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimShareRequest request, ClaimRepository claims, SettingRepository settings, Rollup rollup,
            Audit audit, ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid = ClaimIds.parse(claimId);
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        String status = claim.status();
        if (status.equals("SETTLED") || status.equals("VOID") || status.equals("DELETED"))
            throw new InvalidSheetException("A " + status + " claim cannot be shared.");
        String raw = request == null || request.share() == null ? "" : request.share().trim();
        if (!raw.matches("\\d{1,3}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter a share percent with at most two decimals.");
        BigDecimal share = new BigDecimal(raw).setScale(2);
        if (share.signum() <= 0) throw new InvalidSheetException("A share must be more than 0.00.");
        if (request.personId() == null) throw new InvalidSheetException("Choose a person to share with.");
        long pid = request.personId();
        String withName = claims.personName(id, pid);
        if (withName == null) throw new InvalidSheetException("No such person.");
        if (pid == claim.personId()) throw new InvalidSheetException("A claim cannot be shared with its own person.");
        BigDecimal total = share;
        for (ClaimResponse.ClaimShare s : claim.shares()) {
            if (s.personId() == pid) throw new InvalidSheetException(withName + " already holds a share of the claim.");
            total = total.add(new BigDecimal(s.share()));
        }
        if (total.compareTo(HUNDRED) > 0)
            throw new InvalidSheetException("The claim's shares would total " + total.toPlainString() + ", above 100.00.");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        claims.addShare(id, cid, pid, share);
        audit.record("CLAIM_SHARED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number())
                + " with=" + withName + " share=" + share.toPlainString());
        rollup.report(id, by, figuresBefore);
        response.send(claims.find(id, cid));
    }
}
