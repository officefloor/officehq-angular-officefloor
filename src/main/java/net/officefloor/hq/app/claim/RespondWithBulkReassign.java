package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetResponse;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Respond with the sheet as the store holds it now and how many claims the bulk move moved and refused. */
public class RespondWithBulkReassign {

    public void respond(@Val BulkReassignResult result, @Val Sheet sheet, PersonRepository people, ClaimRepository claims,
            RateRepository rates, StatementRepository statements, PeriodRepository periods, SheetRoleRepository roles,
            PatronRepository patrons, net.officefloor.hq.app.person.PersonWatchRepository watches, net.officefloor.hq.app.setting.DelegationRepository delegations,
            net.officefloor.hq.app.person.SheetTree tree, jakarta.servlet.http.HttpServletRequest http, ObjectResponse<BulkReassignResponse> response) {
        SheetResponse shown = SheetResponse.from(sheet, people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId()),
                claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()), rates.findInForce(sheet.getId()),
                statements.findBySheetIdOrderByIdAsc(sheet.getId()), periods.findBySheetIdOrderByFromAsc(sheet.getId()),
                roles.findBySheetIdOrderByUserAsc(sheet.getId()).stream()
                        .map(r -> new SheetResponse.RoleRow(r.getUser(), r.getRole())).toList(),
                patrons.findBySheetIdOrderByIdAsc(sheet.getId()))
                .forUser(net.officefloor.hq.app.Audit.user(http), watches, delegations)
                .withClashing(tree.clashingOn(sheet.getId()));
        response.send(new BulkReassignResponse(shown, result.reassigned(), result.refused()));
    }
}
