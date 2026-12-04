package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/move: swap a person with the one above ("up") or below
 * ("down") in the list; the top person cannot move up nor the bottom one down. Audits the move with the
 * person's new position (counting from 1) and answers with the sheet's people in their new order.
 */
public class MovePerson {
    static final String NO_DIRECTION = "Move a person up or down.";

    public void move(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody(required = false) MoveRequest request, PersonStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<List<Person>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String direction = request == null || request.direction() == null ? "" : request.direction().trim();
        if (!direction.equals("up") && !direction.equals("down")) {
            throw new InvalidSheetRequestException(NO_DIRECTION);
        }
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        int position = store.move(sheet, id, direction.equals("up"));
        Person moved = store.find(sheet, id);
        audit.record("PERSON_MOVED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name=" + moved.name()
                + " position=" + position);
        response.send(store.list(sheet));
    }
}
