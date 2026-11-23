package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonWatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetResponse;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Respond with the sheet as the store holds it now and how many periods the generate made. */
public class RespondWithGeneratePeriods {

    public void respond(@Val GeneratePeriodsResult result, @Val Sheet sheet, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            SheetRoleRepository roles, PatronRepository patrons, PersonWatchRepository watches, net.officefloor.hq.app.setting.DelegationRepository delegations,
            net.officefloor.hq.app.person.SheetTree tree, HttpServletRequest http, ObjectResponse<GeneratePeriodsResponse> response) {
        SheetResponse shown = SheetResponse.from(sheet, people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId()),
                claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()), rates.findInForce(sheet.getId()),
                statements.findBySheetIdOrderByIdAsc(sheet.getId()), periods.findBySheetIdOrderByFromAsc(sheet.getId()),
                roles.findBySheetIdOrderByUserAsc(sheet.getId()).stream()
                        .map(r -> new SheetResponse.RoleRow(r.getUser(), r.getRole())).toList(),
                patrons.findBySheetIdOrderByIdAsc(sheet.getId()))
                .forUser(Audit.user(http), watches, delegations)
                .withClashing(tree.clashingOn(sheet.getId()));
        response.send(new GeneratePeriodsResponse(shown, result.made()));
    }
}
