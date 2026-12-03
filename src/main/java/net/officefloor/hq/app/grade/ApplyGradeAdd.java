package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Adds a grade to the sheet (GRADE_ADDED); a code that is already a grade of the sheet is refused. */
public class ApplyGradeAdd {
    public void apply(@PathVariable("sheetId") String sheetId, @Val GradeAddRequest request, SheetRepository sheets,
            GradeRepository grades, Audit audit, Out<GradesResponse> out)
            throws SheetNotFoundException, InvalidGradeException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        if (grades.isGrade(id, request.grade())) {
            throw new InvalidGradeException("The grade " + request.grade() + " already exists.");
        }
        grades.add(id, request.grade());
        audit.change("GRADE_ADDED", id, request.user(), "grade=" + request.grade());
        out.set(grades.list(id));
    }
}
