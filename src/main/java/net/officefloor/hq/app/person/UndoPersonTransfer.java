package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.ClaimNumbering;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward undoes the transfer that brought the person to this sheet, on the same sheet-today they arrived: the
 * person is transferred back to the sheet they came from by exactly the transfer rules. Refused, changing nothing,
 * for a user who is not a steward, a person who did not arrive by transfer, or any later (or earlier) sheet-today.
 */
public class UndoPersonTransfer {
    public PersonTransferred apply(@Val Person person, HttpServletRequest http, SettingsRepository settings,
            SheetRepository sheets, PersonRepository repository, ClaimRepository claims, ClaimNumbering numbering,
            Rollup rollup) throws InvalidPersonException {
        String user = AuditLine.user(http);
        String sheet = person.sheetId();
        if (!"steward".equals(settings.role(sheet, user))) {
            throw new InvalidPersonException("Only a steward can undo a transfer.");
        }
        LocalDate arrived = repository.arrivedOn(person.id());
        if (person.originSheetId() == null || arrived == null) {
            throw new InvalidPersonException(person.name() + " did not arrive by transfer.");
        }
        if (!arrived.equals(sheets.today(sheet))) {
            throw new InvalidPersonException("A transfer can be undone only on the day " + person.name()
                    + " arrived (" + arrived + ").");
        }
        return new TransferPerson().apply(new ValidTransfer(person.originSheetId()), person, http, settings, sheets,
                repository, claims, numbering, rollup);
    }
}
