package net.officefloor.hq.app.statement;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Take a statement of the person: record their due-total now and bind each of their counting claims
 *  to the figure it shows now (its late charge is never bound: it keeps following the sheet's today); a claim that does not count is left unbound (live again). */
public class TakeStatement {

    public void take(@Val Sheet sheet, @Val Person person, ClaimRepository claims, RateRepository rates,
            StatementRepository statements, Out<Statement> statementOut) {
        List<Claim> theirs = claims.findBySheetIdAndPersonIdOrderByIdDesc(sheet.getId(), person.getId());
        List<Rate> sheetRates = rates.findBySheetId(sheet.getId());
        String dueTotal = PersonResponse.from(person, theirs, sheetRates, sheet.getToday(), sheet.getFloor(),
                List.of(), List.of(), sheet.getTerms(), sheet.getLatePct(), sheet.policyDateInForce())
                .withCap(sheet.getCap()).dueTotal();
        int counting = 0;
        for (Claim claim : theirs) {
            if (claim.countsFor(person)) {
                counting++;
                claim.bind(ClaimResponse.figure(claim, Rate.pctOn(sheetRates, person.gradeOn(claim.getDate()), claim.getDate()),
                        sheet.getFloor(), sheet.policyDateInForce()));
            } else {
                claim.unbind();
            }
        }
        claims.saveAll(theirs);
        statementOut.set(statements.save(new Statement(sheet.getId(), person.getId(), sheet.getToday(), dueTotal,
                counting)));
    }
}
