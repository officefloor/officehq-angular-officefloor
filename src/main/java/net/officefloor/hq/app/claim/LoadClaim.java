package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Fetch a claim on the sheet by id. */
public class LoadClaim {

    public void load(@PathVariable("claimId") String claimId, @Val Sheet sheet, ClaimRepository repository,
            Out<Claim> claimOut) throws ClaimNotFoundException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException("No such claim on this sheet.");
        }
        claimOut.set(repository.findByIdAndSheetId(id, sheet.getId())
                .orElseThrow(() -> new ClaimNotFoundException("No such claim on this sheet.")));
    }
}
