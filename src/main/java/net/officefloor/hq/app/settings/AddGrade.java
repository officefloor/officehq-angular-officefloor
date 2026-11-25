package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/grades: add a grade to the sheet, a code of one to three capital letters
 *  not yet one of its grades; anything else is refused. Writes GRADE_ADDED; returns the sheet's grades. */
public class AddGrade {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody GradeRetireRequest request,
            SheetStore sheets, SettingsStore settings, GradeStore store, Audit audit,
            ObjectResponse<List<Grade>> response) throws InvalidSettingException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSettingException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidSettingException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidSettingException(Role.ARCHIVED_REFUSED);
        if (sheets.today(sheet) == null) throw new InvalidSettingException("Load the sheet first.");
        if (!GradeStore.CODE.matcher(grade).matches())
            throw new InvalidSettingException("A grade is one to three capital letters.");
        if (!store.add(sheet, grade, user)) throw new InvalidSettingException("Grade " + grade + " already exists.");
        audit.change("GRADE_ADDED", sheet, user, "grade=" + grade);
        response.send(store.list(sheet));
    }
}
