package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Start or stop watching the person as the acting user: PERSON_WATCHED / PERSON_UNWATCHED name=&lt;name&gt;.
 * Watching a person already watched (or stopping when not watching) is refused, changing nothing.
 */
public class ApplyWatch {
    public void apply(@PathVariable("personId") String personId, @Val WatchChange change,
            PersonRepository people, WatchRepository watches, Audit audit, Out<WatchResponse> out)
            throws PersonNotFoundException, InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (change.on()) {
            if (!watches.watch(id, change.user())) {
                throw new InvalidPersonException("You already watch " + person.name());
            }
        } else if (!watches.unwatch(id, change.user())) {
            throw new InvalidPersonException("You do not watch " + person.name());
        }
        audit.record((change.on() ? "PERSON_WATCHED" : "PERSON_UNWATCHED") + " sheet=" + change.sheetId()
                + " by=" + change.user() + " name=" + person.name());
        out.set(new WatchResponse(Long.toString(id), change.on()));
    }
}
