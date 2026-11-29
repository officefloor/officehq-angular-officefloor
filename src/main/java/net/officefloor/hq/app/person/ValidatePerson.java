package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add or edit of a person before anything is written: a loaded sheet, a signed-in user,
 * a name that is not blank (stored without surrounding spaces) and a grade of A, B or C. Publishes the request for the later steps.
 */
public class ValidatePerson {

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PersonRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            PersonRepository repository, Out<PersonRequest> body) throws InvalidPersonException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidPersonException::new);
        body.set(PersonChecks.check(sheetId, request, repository));
    }
}
