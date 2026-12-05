package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with the person as it is after a change, watched or not by the signed-in user. */
public class RespondWithPerson {
    public void respond(@Parameter Person person, HttpServletRequest request, WatchRepository watches,
            ObjectResponse<PersonResponse> response) {
        response.send(PersonResponse.from(person, watches.isWatching(person.id(), AuditLine.user(request))));
    }
}
