package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Starts or stops the user watching the person. Only an actual change is recorded: watching a person
 * already watched (or stopping when not watching) writes nothing.
 */
public class ApplyWatch {
    public void apply(@Val ValidWatch request, @Val Person person, PersonRepository repository, Audit audit,
            Out<WatchResponse> response) {
        boolean changed = request.on()
                ? repository.watch(person.sheetId(), person.id(), request.user())
                : repository.unwatch(person.sheetId(), person.id(), request.user());
        if (changed) {
            audit.record((request.on() ? "PERSON_WATCHED" : "PERSON_UNWATCHED") + " sheet=" + person.sheetId()
                    + " by=" + request.user() + " name=" + person.name());
        }
        response.set(new WatchResponse(person.id(), request.on()));
    }
}
