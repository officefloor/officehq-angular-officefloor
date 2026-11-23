package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Start the signed-in user watching the person, or stop them when they already watch. */
public class ToggleWatch {

    public void toggle(@Val Person person, @Val Sheet sheet, PersonWatchRepository watches, HttpServletRequest http,
            Out<WatchChange> changeOut) throws InvalidPersonException {
        String user = Audit.user(http);
        if (user.isEmpty()) {
            throw new InvalidPersonException("Sign in to watch a person.");
        }
        var existing = watches.findByPersonIdAndUser(person.getId(), user);
        if (existing.isPresent()) {
            watches.delete(existing.get());
            changeOut.set(new WatchChange(false));
        } else {
            watches.save(new PersonWatch(sheet.getId(), person.getId(), user));
            changeOut.set(new WatchChange(true));
        }
    }
}
