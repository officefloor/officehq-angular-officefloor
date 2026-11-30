package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyClaim {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidClaim request, SheetRepository sheets, ClaimRepository claims, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        LocalDate date = request.date() == null ? today : request.date();
        claim.set(claims.update(id, cid, request.amount(), date, request.note())
                .orElseThrow(() -> new ClaimNotFoundException(id, claimId)));
    }
}
