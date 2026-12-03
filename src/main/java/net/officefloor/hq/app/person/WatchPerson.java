package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/people/{personId}/watch: the signed-in user starts (on) or stops watching a
 * person, audited as PERSON_WATCHED or PERSON_UNWATCHED. Watching is the user's own: it changes nothing on
 * the sheet. Refused, writing nothing, for no such person or a change that would leave things as they are.
 */
public class WatchPerson {
    public void watch(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody WatchRequest request, PersonStore people, WatchStore watches,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<WatchState> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        if (request == null || request.on() == null) {
            throw new InvalidSheetRequestException("Choose to watch or stop watching.");
        }
        Person person = people.find(sheet, id);
        if (person == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        String by = SignedInUser.name(user);
        boolean on = request.on();
        if (on) {
            if (!watches.watch(sheet, id, by)) {
                throw new InvalidSheetRequestException("You already watch this person.");
            }
        } else if (!watches.unwatch(sheet, id, by)) {
            throw new InvalidSheetRequestException("You do not watch this person.");
        }
        audit.record((on ? "PERSON_WATCHED" : "PERSON_UNWATCHED") + " sheet=" + sheet + " by=" + by
                + " name=" + person.name());
        response.send(new WatchState(id, on));
    }
}
