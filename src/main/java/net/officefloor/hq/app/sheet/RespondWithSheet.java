package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Respond with the sheet as the store holds it now, its people in the order they were added and
 *  each person's claims newest first, with the sheet's rates and the dues they give, and each person's patrons and backing. */
public class RespondWithSheet {

    public void respond(@Val Sheet sheet, PersonRepository people, ClaimRepository claims, RateRepository rates,
            StatementRepository statements, PeriodRepository periods, SheetRoleRepository roles, PatronRepository patrons,
            ObjectResponse<SheetResponse> response) {
        response.send(SheetResponse.from(sheet, people.findBySheetIdOrderByIdAsc(sheet.getId()),
                claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()), rates.findBySheetId(sheet.getId()),
                statements.findBySheetIdOrderByIdAsc(sheet.getId()), periods.findBySheetIdOrderByFromAsc(sheet.getId()),
                roles.findBySheetIdOrderByUserAsc(sheet.getId()).stream()
                        .map(r -> new SheetResponse.RoleRow(r.getUser(), r.getRole())).toList(),
                patrons.findBySheetIdOrderByIdAsc(sheet.getId())));
    }
}
