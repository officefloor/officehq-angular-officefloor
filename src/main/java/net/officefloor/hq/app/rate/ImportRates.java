package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Set every imported rate in order exactly as the rate form would: each adds a new version of the
 *  grade's rate for its from-date, is written as RATE_SET, then followed by the figures it moved. */
public class ImportRates {

    public void importRates(@Val ImportedRates imported, @Val Sheet sheet, RateRepository rates,
            RateVersionRepository versions, PersonRepository people,
            ClaimRepository claims, StatementRepository statements, Audit audit, HttpServletRequest http,
            Out<ImportRatesResult> resultOut) throws InvalidRateException {
        for (RateInput input : imported.lines()) {
            RateRules.requireGrade(sheet, input.grade()); // refused as a whole before anything is written
        }
        String user = Audit.user(http);
        for (RateInput input : imported.lines()) {
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            RateRules.set(input, sheet, rates, versions, claims);
            rates.flush();
            RateRules.record(input, sheet, audit, user);
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
        }
        resultOut.set(new ImportRatesResult(imported.lines().size()));
    }
}
