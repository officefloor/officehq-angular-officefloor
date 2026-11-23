package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;

/** Record the transfer, once written: PERSON_TRANSFERRED to= on this sheet, and on the other sheet
 *  PERSON_TRANSFERRED from= (then PERSON_MERGED when merged) followed by that sheet's rollup lines. (This sheet's rollup lines follow
 *  in the next step.) */
public class AuditPersonTransferred {

    public void audit(@Val Transfer transfer, @Val Sheet sheet, PersonRepository people, ClaimRepository claims,
            RateRepository rates, StatementRepository statements, Audit audit, HttpServletRequest http) {
        people.flush(); // a refused write fails here, before anything is audited
        String user = Audit.user(http);
        Sheet to = transfer.to();
        audit.change("PERSON_TRANSFERRED", sheet.getId(), user, "name=" + transfer.name(), "to=" + to.getId());
        audit.change("PERSON_TRANSFERRED", to.getId(), user, "name=" + transfer.name(), "from=" + sheet.getId());
        if (transfer.mergedInto() != null) {
            audit.change("PERSON_MERGED", to.getId(), user, "from=" + transfer.name(), "into=" + transfer.mergedInto());
        }
        RollupSnapshot after = RollupSnapshot.of(to, people, claims, rates, statements);
        RollupLines.record(transfer.toBefore(), after, to, audit, user);
    }
}
