package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the validated grade to the sheet (creating the sheet when never loaded) and publishes the sheet; refused when
 * it is already a grade of the sheet. The sheet's row is locked first, so two users adding the same grade at once
 * cannot both pass the check.
 */
public class ApplyGradeAdd {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidGradeAdd add,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidGradeException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        if (repository.isGrade(id, add.grade())) {
            throw new InvalidGradeException(add.grade() + " is already a grade");
        }
        repository.addGrade(id, add.grade());
        audit.gradeAdded(id, user, add.grade());
        sheet.set(repository.find(id));
    }
}
