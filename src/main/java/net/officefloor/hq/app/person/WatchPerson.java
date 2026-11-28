package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Start or stop watching a person, for the signed-in user only. Asking for the state the user is
 * already in changes nothing and writes nothing. A viewer may not watch, and nobody may on an archived sheet.
 */
public class WatchPerson {
    public void watch(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody WatchRequest request, PersonRepository people, WatchRepository watches, Audit audit,
            net.officefloor.hq.app.setting.SettingRepository settings,
            ObjectResponse<WatchResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        boolean on = request != null && Boolean.TRUE.equals(request.on());
        boolean now = watches.watches(id, pid, by);
        if (on && !now) {
            watches.watch(id, pid, by);
            audit.record("PERSON_WATCHED sheet=" + id + " by=" + by + " name=" + person.name());
        } else if (!on && now) {
            watches.unwatch(id, pid, by);
            audit.record("PERSON_UNWATCHED sheet=" + id + " by=" + by + " name=" + person.name());
        }
        response.send(new WatchResponse(pid, on));
    }

}
