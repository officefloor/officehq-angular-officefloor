package net.officefloor.hq.app.rollup;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;

/** Follow a change, after its own lines, by one ROLLUP line per person whose claimed, due-total or
 *  overdue-total it moved (people in the order they were added; a person new to the sheet counts as moved), then a
 *  TOTALS line when the sheet's claimed-total, due-total or overdue-total moved. A change that moves no figure
 *  adds nothing. */
public class AuditRollup {

    public void audit(@Val RollupSnapshot before, @Val Sheet sheet, PersonRepository people, ClaimRepository claims,
            RateRepository rates, StatementRepository statements, Audit audit, HttpServletRequest http) {
        RollupSnapshot after = RollupSnapshot.of(sheet, people, claims, rates, statements);
        RollupLines.record(before, after, sheet, audit, Audit.user(http));
    }
}
