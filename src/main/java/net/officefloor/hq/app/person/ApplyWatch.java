package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Starts (PERSON_WATCHED name=) or stops (PERSON_UNWATCHED name=) the signed-in user watching the person; a watch
 * that is already as asked writes nothing. The person goes on.
 */
public class ApplyWatch {
    public Person apply(@RequestBody(required = false) WatchRequest body, @Val Person person,
            HttpServletRequest request, WatchRepository watches, Audit audit) throws InvalidPersonException {
        String user = AuditLine.user(request);
        if (user.isEmpty()) {
            throw new InvalidPersonException("Sign in to watch a person.");
        }
        boolean on = body == null || body.watched() == null || body.watched();
        if (on ? watches.watch(person.sheetId(), person.id(), user) : watches.unwatch(person.id(), user)) {
            audit.record(AuditLine.of(on ? "PERSON_WATCHED" : "PERSON_UNWATCHED", person.sheetId(), user,
                    "name=" + person.name()));
        }
        return person;
    }
}
