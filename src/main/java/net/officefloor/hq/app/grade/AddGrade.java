package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a grade to the sheet: a code of one to three capital letters (surrounding spaces ignored) that is
 * not yet one of its grades. Anything else is refused and writes nothing.
 */
public class AddGrade {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody GradeRequest request,
            SheetRepository sheets, SettingRepository settings, GradeRepository grades, Audit audit,
            ObjectResponse<GradesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!grade.matches("[A-Z]{1,3}"))
            throw new InvalidSheetException("Enter the grade as one to three capital letters.");
        if (grades.all(id).contains(grade)) throw new InvalidSheetException("Grade " + grade + " already exists.");
        grades.add(id, grade);
        audit.record("GRADE_ADDED sheet=" + id + " by=" + by + " grade=" + grade);
        response.send(new GradesResponse(grades.all(id), grades.retired(id)));
    }
}
