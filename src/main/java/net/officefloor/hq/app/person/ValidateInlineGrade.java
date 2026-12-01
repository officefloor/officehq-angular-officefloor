package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a row's grade save before anything is written: a viewer is refused, and the grade must be A, B or C. */
public class ValidateInlineGrade {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid InlineGradeRequest request, Out<InlineGradeRequest> body)
            throws InvalidPersonException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        if (request.grade() == null || !ValidatePerson.GRADES.contains(request.grade().trim())) {
            throw new InvalidPersonException("The grade must be A, B or C.");
        }
        body.set(new InlineGradeRequest(request.user().trim(), request.grade().trim()));
    }
}
