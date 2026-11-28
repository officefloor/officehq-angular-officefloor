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
 * Retire a grade: people already on it keep it, but it can no longer be chosen for a new person or in an
 * edit. A grade already retired, or not a grade, is refused and writes nothing.
 */
public class RetireGrade {
    public void retire(@PathVariable("sheetId") String sheetId, @RequestBody GradeRequest request,
            SheetRepository sheets, SettingRepository settings, GradeRepository grades, Audit audit,
            ObjectResponse<GradesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!grades.all(id).contains(grade)) throw new InvalidSheetException("Choose one of the sheet's grades.");
        if (grades.isRetired(id, grade)) throw new InvalidSheetException("Grade " + grade + " is already retired.");
        grades.retire(id, grade);
        audit.record("GRADE_RETIRED sheet=" + id + " by=" + by + " grade=" + grade);
        response.send(new GradesResponse(grades.all(id), grades.retired(id)));
    }
}
