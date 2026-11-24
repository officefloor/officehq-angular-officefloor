package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Part-settle an OPEN claim: split the amount off it exactly as a split does, then settle the new claim
 *  by the user exactly as a settle does (PENDING when the clerk limit says so). Everything either would
 *  refuse refuses the whole action and writes nothing; the four-eyes rules and the proof rule are judged
 *  on the original claim (the new claim's opener is the user, who may still settle it). */
public class ApplyPartSettle {

    public void apply(@Val SplitAmount amount, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, RateRepository rates, PeriodRepository periods, SheetRoleRepository roles,
            StatementRepository statements, ClaimNumbering numbering, HttpServletRequest http,
            Out<PartSettleMidway> midwayOut) throws InvalidClaimException {
        String user = Audit.user(http);
        ApplySplit.refuse(amount, claim, sheet, periods, roles, user);
        ApplyClaimAction.refuse(ClaimAction.SETTLE, claim, sheet, people, rates, user, periods, roles);
        Person person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "settled",
                ClosedPeriods.dueByFor(person, sheet, claim.getDate()));

        Claim split = ApplySplit.split(amount, claim, sheet, repository, people, rates, periods, numbering, user);
        repository.flush();
        String splitNumber = split.getNumber();
        RollupSnapshot afterSplit = RollupSnapshot.of(sheet, people, repository, rates, statements);
        ClaimNumber number = ApplyClaimAction.make(ClaimAction.SETTLE, split, sheet, repository, people, rates, user,
                periods, roles, numbering);
        midwayOut.set(new PartSettleMidway(split, number, afterSplit, splitNumber));
    }
}
