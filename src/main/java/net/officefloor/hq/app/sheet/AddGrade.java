package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a grade to the sheet: a code of one to three capital letters (surrounding spaces ignored) that is not yet one
 * of its grades. Anything else is refused and nothing changes. The new grade can then be chosen wherever a grade
 * can, and shows in the summary, the rates and the rate calendar. Writes GRADE_ADDED grade=.
 */
public class AddGrade {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody GradeAddRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!grade.matches("[A-Z]{1,3}")) {
            throw new InvalidSheetException("A grade must be one to three capital letters.");
        }
        store.ensure(id);
        if (!store.addGrade(id, grade)) {
            throw new InvalidSheetException("The grade " + grade + " is already a grade.");
        }
        audit.record(AuditLines.line("GRADE_ADDED", id, user, "grade=" + grade));
        sheet.set(SheetResponse.of(id, store));
    }
}
