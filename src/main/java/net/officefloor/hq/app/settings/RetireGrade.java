package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/grades/retire: retire a grade of the sheet; an unknown grade or one already
 *  retired is refused. Writes GRADE_RETIRED; returns the sheet's grades. */
public class RetireGrade {
    public void retire(@PathVariable("sheetId") String sheetId, @RequestBody GradeRetireRequest request,
            SheetStore sheets, SettingsStore settings, GradeStore store, Audit audit,
            ObjectResponse<List<Grade>> response) throws InvalidSettingException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSettingException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidSettingException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidSettingException(Role.ARCHIVED_REFUSED);
        if (sheets.today(sheet) == null) throw new InvalidSettingException("Load the sheet first.");
        if (!GradeStore.GRADES.contains(grade)) throw new InvalidSettingException("Choose a grade: A, B or C.");
        if (!store.retire(sheet, grade, user)) throw new InvalidSettingException("Grade " + grade + " is already retired.");
        audit.change("GRADE_RETIRED", sheet, user, "grade=" + grade);
        response.send(store.list(sheet));
    }
}
