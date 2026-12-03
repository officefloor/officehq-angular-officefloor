package net.officefloor.hq.app.grade;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a grade merge before anything is written: only a steward may merge, both grades must be grades of the sheet, and
 * they must differ.
 */
public class ValidateGradeMerge {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, GradeRepository grades,
            @RequestBody @Valid GradeMergeRequest request, Out<GradeMergeRequest> body)
            throws InvalidGradeException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String id = sheetId == null ? "" : sheetId.trim();
        String user = request.user().trim();
        if (!SettingsRepository.STEWARD.equals(viewerSettings.roleOf(id, user))) {
            throw new InvalidGradeException("Only a steward can merge grades.");
        }
        String from = request.from() == null ? "" : request.from().trim();
        String into = request.into() == null ? "" : request.into().trim();
        if (!grades.isGrade(id, from) || !grades.isGrade(id, into)) {
            throw new InvalidGradeException("The grades must be grades of the sheet.");
        }
        if (from.equals(into)) {
            throw new InvalidGradeException("A grade cannot be merged into itself.");
        }
        body.set(new GradeMergeRequest(user, from, into));
    }
}
