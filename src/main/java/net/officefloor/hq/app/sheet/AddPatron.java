package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Name another person on the sheet as a person's patron. Refused, changing nothing, when either is not on
 * the sheet, when the patron is the person themselves, or when they are already a patron of the person.
 */
public class AddPatron {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PatronRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        if (request == null || request.patronId() == null) {
            throw new InvalidSheetException("Choose a patron.");
        }
        long patron = request.patronId();
        store.ensure(id);
        store.addPatron(id, pid, patron);
        audit.record(AuditLines.line("PATRON_ADDED", id, user, "name=" + store.personName(id, pid),
                "patron=" + store.personName(id, patron)));
        sheet.set(SheetResponse.of(id, store));
    }
}
