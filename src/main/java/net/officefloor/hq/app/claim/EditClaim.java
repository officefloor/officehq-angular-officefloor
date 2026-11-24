package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/claims/{claimId}: change a claim's amount, date and note. */
public class EditClaim {
    public void edit(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimRequest request, SheetStore sheets, ClaimStore store, Audit audit,
            ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        ClaimInput in = ClaimInput.of(request, today);
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        Claim saved = store.update(sheet, id, in);
        if (saved == null) throw new InvalidClaimException("No such claim on this sheet.");
        audit.change("CLAIM_EDITED", sheet, in.user(), "person=" + store.personName(sheet, saved.personId()),
                "amount=" + saved.amount(), "date=" + saved.date());
        response.send(saved);
    }
}
