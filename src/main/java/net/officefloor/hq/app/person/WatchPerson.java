package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Start or stop watching a person as the signed-in user. Asking for the state already held changes
 * nothing and writes no audit line.
 */
public class WatchPerson {
    public void watch(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val WatchRequest request, PersonRepository people, Audit audit, Out<WatchedResponse> watched)
            throws PersonNotFoundException {
        String id = sheetId.trim();
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        String name = people.name(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        boolean on = request.watch();
        if (on != people.watches(id, pid, request.user())) {
            if (on) {
                people.addWatch(id, pid, request.user());
            } else {
                people.removeWatch(id, pid, request.user());
            }
            audit.change(on ? "PERSON_WATCHED" : "PERSON_UNWATCHED", id, request.user(), "name=" + name);
        }
        watched.set(new WatchedResponse(pid, request.user(), on));
    }
}
