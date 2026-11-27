package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Start or stop watching a person as the signed-in user (a watch is per user). Starting a watch already held, or
 * stopping one not held, writes nothing. An unknown person, a missing user or a viewer is
 * refused.
 */
public class WatchPerson {
    public void watch(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody WatchRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long pid = Claims.id(personId, "No such person on this sheet.");
        String by = user == null ? "" : user.trim();
        if (by.isEmpty()) {
            throw new InvalidSheetException("Sign in to watch a person.");
        }
        if (request == null || request.on() == null) {
            throw new InvalidSheetException("Say whether to watch the person.");
        }
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        if (!store.hasPerson(id, pid)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        boolean on = request.on();
        if (on ? store.addWatch(id, pid, by) : store.removeWatch(id, pid, by)) {
            audit.record(AuditLines.line(on ? "PERSON_WATCHED" : "PERSON_UNWATCHED", id, user,
                    "name=" + store.personName(id, pid)));
        }
        sheet.set(SheetResponse.of(id, store));
    }
}
