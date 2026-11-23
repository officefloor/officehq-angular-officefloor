package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a grade to add to a sheet that exists: one to three capital letters, not yet one of its grades. */
public class ValidateGradeAdd {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GradeAddRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<GradeAddChange> out) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidSettingException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSettingException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isArchived(id)) {
            throw new InvalidSettingException(SettingsRepository.ARCHIVED_REFUSED);
        }
        if (settings.isViewer(id, user)) {
            throw new InvalidSettingException(SettingsRepository.VIEWER_REFUSED);
        }
        String grade = request.grade() == null ? "" : request.grade().trim();
        if (!SettingsRepository.GRADE_CODE.matcher(grade).matches()) {
            throw new InvalidSettingException("A grade is one to three capital letters");
        }
        if (settings.isGrade(id, grade)) {
            throw new InvalidSettingException("The grade " + grade + " is already a grade");
        }
        out.set(new GradeAddChange(id, user, grade));
    }
}
