package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Swap a person with the one above (up) or below (down) them in the list. The top person cannot move up nor the
 * bottom one down; that, an unknown person, a viewer or an archived sheet is refused and nothing changes.
 */
public class MovePerson {
    public void move(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody MoveRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long pid = Claims.id(personId, "No such person on this sheet.");
        String direction = request == null || request.direction() == null ? "" : request.direction().trim();
        if (!direction.equals("up") && !direction.equals("down")) {
            throw new InvalidSheetException("Say whether to move the person up or down.");
        }
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        int position = store.movePerson(id, pid, direction.equals("up"));
        audit.record(AuditLines.line("PERSON_MOVED", id, user, "name=" + store.personName(id, pid),
                "position=" + position));
        sheet.set(SheetResponse.of(id, store));
    }
}
