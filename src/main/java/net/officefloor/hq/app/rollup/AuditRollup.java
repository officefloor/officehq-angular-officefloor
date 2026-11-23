package net.officefloor.hq.app.rollup;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;

/** Follow a change, after its own lines, by one ROLLUP line per person whose claimed or due-total it
 *  moved (people in the order they were added; a person new to the sheet counts as moved), then a
 *  TOTALS line when the sheet's claimed-total or due-total moved. A change that moves no figure
 *  adds nothing. */
public class AuditRollup {

    public void audit(@Val RollupSnapshot before, @Val Sheet sheet, PersonRepository people, ClaimRepository claims,
            RateRepository rates, StatementRepository statements, Audit audit, HttpServletRequest http) {
        RollupSnapshot after = RollupSnapshot.of(sheet, people, claims, rates, statements);
        String user = Audit.user(http);
        for (Map.Entry<Long, RollupSnapshot.Figures> entry : after.people().entrySet()) {
            RollupSnapshot.Figures now = entry.getValue();
            if (!now.sameFiguresAs(before.people().get(entry.getKey()))) {
                audit.change("ROLLUP", sheet.getId(), user, "person=" + now.name(), "claimed=" + now.claimed(),
                        "due-total=" + now.dueTotal());
            }
        }
        if (!after.claimedTotal().equals(before.claimedTotal()) || !after.dueTotal().equals(before.dueTotal())) {
            audit.change("TOTALS", sheet.getId(), user, "claimed-total=" + after.claimedTotal(),
                    "due-total=" + after.dueTotal());
        }
    }
}
