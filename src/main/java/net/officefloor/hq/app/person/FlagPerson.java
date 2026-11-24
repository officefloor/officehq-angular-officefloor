package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Flag the person with the reason until the date, replacing any flag. Only a steward flags. */
public class FlagPerson {

    public void flag(@Val FlagInput input, @Val Person person, @Val Sheet sheet, PersonRepository repository,
            SheetRoleRepository roles, HttpServletRequest http) throws InvalidPersonException {
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            throw new InvalidPersonException("Only a steward may flag a person.");
        }
        person.flag(input.reason(), input.until());
        repository.save(person);
    }
}
