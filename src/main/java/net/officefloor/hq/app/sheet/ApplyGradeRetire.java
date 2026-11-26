package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Retires the validated grade on the sheet (creating the sheet when never loaded) and publishes the sheet; refused
 * when the grade is already retired. People on the grade keep it; it can no longer be chosen for a new person or in
 * an edit.
 */
public class ApplyGradeRetire {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidGradeRetire retire,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidGradeException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        if (repository.isGradeRetired(id, retire.grade())) {
            throw new InvalidGradeException("Grade " + retire.grade() + " is already retired");
        }
        repository.retireGrade(id, retire.grade());
        audit.gradeRetired(id, user, retire.grade());
        sheet.set(repository.find(id));
    }
}
