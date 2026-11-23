package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the moved claim in the audit file (once the change is written), named like every claim line
 *  (with its new person, and its number when it has one), then who it moved from and to. */
public class AuditClaimReassigned {

    public void audit(@Val Claim claim, @Val Reassignment moved, @Val Sheet sheet, ClaimRepository repository,
            Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        List<String> fields = new ArrayList<>(List.of("person=" + moved.to(),
                "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate()));
        if (claim.getNumber() != null) {
            fields.add("number=" + claim.getNumber());
        }
        fields.add("from=" + moved.from());
        fields.add("to=" + moved.to());
        audit.change("CLAIM_REASSIGNED", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
    }
}
