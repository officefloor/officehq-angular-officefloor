package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Edit a person on a sheet. A blank name, an unknown grade or an unknown person is refused. */
public class ApplyPerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PersonRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String name = People.name(request);
        String grade = People.grade(request);
        java.time.LocalDate from = People.gradeFrom(request);
        long pid;
        try {
            pid = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        String gradeToday = store.updatePerson(id, pid, name, grade, from, request.version());
        if (gradeToday == null) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        audit.record(AuditLines.line("PERSON_EDITED", id, user, "name=" + name, "grade=" + gradeToday));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
