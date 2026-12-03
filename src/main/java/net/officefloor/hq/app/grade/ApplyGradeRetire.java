package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Retires a grade on the sheet (GRADE_RETIRED); a grade already retired is refused. */
public class ApplyGradeRetire {
    public void apply(@PathVariable("sheetId") String sheetId, @Val GradeRetireRequest request, SheetRepository sheets,
            GradeRepository grades, Audit audit, Out<GradesResponse> out)
            throws SheetNotFoundException, InvalidGradeException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        if (grades.isRetired(id, request.grade())) {
            throw new InvalidGradeException("The grade " + request.grade() + " is already retired.");
        }
        grades.retire(id, request.grade());
        audit.change("GRADE_RETIRED", id, request.user(), "grade=" + request.grade());
        out.set(grades.list(id));
    }
}
