package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a grade to retire on a sheet that exists: one of the grades, not already retired. */
public class ValidateGradeRetire {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GradeRetireRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<GradeRetireChange> out) throws InvalidSettingException {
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
        if (!settings.isGrade(id, grade)) {
            throw new InvalidSettingException("The grade must be one of the sheet's grades");
        }
        if (settings.isRetiredGrade(id, grade)) {
            throw new InvalidSettingException("The grade " + grade + " is already retired");
        }
        out.set(new GradeRetireChange(id, user, grade));
    }
}
