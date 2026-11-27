package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Retire a grade on the sheet: it can no longer be chosen for a new person or in an edit (people already on it
 * keep it). An unknown grade, or one already retired, is refused and nothing changes. Writes GRADE_RETIRED grade=.
 */
public class RetireGrade {
    public void retire(@PathVariable("sheetId") String sheetId, @RequestBody GradeRetireRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!People.isGrade(store, id, grade)) {
            throw new InvalidSheetException("The grade must be one of the sheet's grades.");
        }
        store.ensure(id);
        if (!store.retireGrade(id, grade)) {
            throw new InvalidSheetException("The grade " + grade + " is already retired.");
        }
        audit.record(AuditLines.line("GRADE_RETIRED", id, user, "grade=" + grade));
        sheet.set(SheetResponse.of(id, store));
    }
}
