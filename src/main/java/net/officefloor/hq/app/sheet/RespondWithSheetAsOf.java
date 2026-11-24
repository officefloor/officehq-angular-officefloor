package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.history.SheetHistories;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonWatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.DelegationRepository;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.RequestParam;

/** Respond with the loaded sheet. With an as-of date ({@code asOf}, yyyy-MM-dd): the sheet as it stood
 *  at the end of that day, the date standing in for the sheet's today (see {@link SheetHistories#asOf});
 *  nothing is written. Without one: the sheet as the store holds it now (see {@link RespondWithSheet}). */
public class RespondWithSheetAsOf {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void respond(@Val Sheet sheet, @RequestParam(value = "asOf", required = false) String asOf,
            SheetHistories histories, PersonRepository people, ClaimRepository claims, RateRepository rates,
            StatementRepository statements, PeriodRepository periods, SheetRoleRepository roles,
            PatronRepository patrons, PersonWatchRepository watches, DelegationRepository delegations,
            net.officefloor.hq.app.person.SheetTree tree, HttpServletRequest http, ObjectResponse<SheetResponse> response) throws InvalidTodayException {
        if (asOf == null || asOf.isBlank()) {
            PreviewDate.required(http); // a preview date sent must be a real one
            new RespondWithSheet().respond(sheet, people, claims, rates, statements, periods, roles, patrons, watches,
                    delegations, tree, histories, http, response);
            return;
        }
        LocalDate date;
        try {
            date = LocalDate.parse(asOf.trim(), ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidTodayException("The as-of date must be a real date (yyyy-mm-dd).");
        }
        response.send(SheetResponse.of(histories.asOf(sheet, date), Audit.user(http))
                .withClashing(tree.clashingOn(sheet.getId())).withNotesOf(sheet, date));
    }
}
