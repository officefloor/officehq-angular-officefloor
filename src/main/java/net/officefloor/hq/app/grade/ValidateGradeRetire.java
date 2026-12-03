package net.officefloor.hq.app.grade;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a grade retirement before anything is written: a viewer is refused, and the grade must be one of the sheet's grades. */
public class ValidateGradeRetire {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, GradeRepository grades,
            @RequestBody @Valid GradeRetireRequest request, Out<GradeRetireRequest> body)
            throws InvalidGradeException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String grade = request.grade() == null ? "" : request.grade().trim();
        if (!grades.isGrade(sheetId, grade)) {
            throw new InvalidGradeException("The grade must be one of the sheet's grades.");
        }
        body.set(new GradeRetireRequest(request.user().trim(), grade));
    }
}
