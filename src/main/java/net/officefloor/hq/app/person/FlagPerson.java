package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Flags the person with a reason until a date (blank = the sheet's today), replacing any flag they had; refused
 * (nothing written) for a user who is not a steward. Publishes the flag set; the person goes on.
 */
public class FlagPerson {
    public Person apply(@Val ValidFlag request, @Val Sheet sheet, @Val Person person, PersonRepository repository,
            SettingsRepository settings, HttpServletRequest http, Out<PersonFlag> flagged)
            throws InvalidPersonException {
        if (!"steward".equals(settings.role(sheet.id(), AuditLine.user(http)))) {
            throw new InvalidPersonException("Only a steward can flag a person.");
        }
        PersonFlag flag = new PersonFlag(request.reason(), request.untilOr(sheet.todayDate()));
        repository.setFlag(person.id(), flag);
        flagged.set(flag);
        return person;
    }
}
