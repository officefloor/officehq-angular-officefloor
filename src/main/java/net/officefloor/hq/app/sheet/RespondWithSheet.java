package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonWatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Respond with the sheet as the store holds it now, its people in list order (by position) and
 *  each person's claims newest first, with the sheet's rates and the dues they give, each person's patrons and backing,
 *  and the people the signed-in user watches. With the user's preview date (see {@link PreviewDate}) every
 *  figure is worked out as if the sheet's today were that date; nothing is written for it. */
public class RespondWithSheet {

    public void respond(@Val Sheet sheet, PersonRepository people, ClaimRepository claims, RateRepository rates,
            StatementRepository statements, PeriodRepository periods, SheetRoleRepository roles, PatronRepository patrons,
            PersonWatchRepository watches, net.officefloor.hq.app.setting.DelegationRepository delegations, net.officefloor.hq.app.person.SheetTree tree, net.officefloor.hq.app.history.SheetHistories histories, HttpServletRequest http, ObjectResponse<SheetResponse> response) {
        java.time.LocalDate preview = PreviewDate.of(http);
        if (preview != null) {
            // the user's preview: the current records shown as if the sheet's today were that date
            response.send(SheetResponse.of(histories.preview(sheet, preview), Audit.user(http))
                    .withNotesOf(sheet, null).withClashing(tree.clashingOn(sheet.getId()))
                    .withToday(sheet.getToday().toString()));
            return;
        }
        response.send(SheetResponse.from(sheet, people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId()),
                claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()), rates.findInForce(sheet.getId()),
                statements.findBySheetIdOrderByIdAsc(sheet.getId()), periods.findBySheetIdOrderByFromAsc(sheet.getId()),
                roles.findBySheetIdOrderByUserAsc(sheet.getId()).stream()
                        .map(r -> new SheetResponse.RoleRow(r.getUser(), r.getRole())).toList(),
                patrons.findBySheetIdOrderByIdAsc(sheet.getId()))
                .forUser(Audit.user(http), watches, delegations)
                .withClashing(tree.clashingOn(sheet.getId())));
    }
}
