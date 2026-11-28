package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Remind an OPEN or PENDING claim: writes REMIND and marks the claim reminded on the sheet's today. A claim
 * may be reminded once per sheet's today; a second reminder that day, or a claim in any other status, is
 * refused, writing nothing. With an escalation gap set, a reminder at least that many days after the
 * claim's previous one also writes ESCALATE, once per claim ever.
 */
public class RemindClaim {
    public void remind(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLockRequest request, ClaimRepository claims, SettingRepository settings, Audit audit,
            ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!claim.status().equals("OPEN") && !claim.status().equals("PENDING"))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be reminded.");
        LocalDate today = claims.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        if (today.toString().equals(claim.reminded()))
            throw new InvalidSheetException("The claim was already reminded today (" + today + ").");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        Integer gap = settings.escalateAfter(id);
        boolean due = gap != null && claim.reminded() != null && !claim.reminded().isEmpty()
                && !LocalDate.parse(claim.reminded()).plusDays(gap).isAfter(today);
        if (!claims.remind(id, cid, today))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        audit.record("REMIND sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number()));
        if (due && claims.escalate(id, cid))
            audit.record("ESCALATE sheet=" + id + " by=" + by + " person=" + personName
                    + " amount=" + claim.amount() + " date=" + claim.date()
                    + (claim.number() == null ? "" : " number=" + claim.number()));
        response.send(claims.find(id, cid));
    }
}
