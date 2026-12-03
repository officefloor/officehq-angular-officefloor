package net.officefloor.hq.app.grade;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a new grade before anything is written: a viewer is refused, and the code must be one to three capital letters. */
public class ValidateGradeAdd {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid GradeAddRequest request, Out<GradeAddRequest> body)
            throws InvalidGradeException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String grade = request.grade() == null ? "" : request.grade().trim();
        if (!GradeRepository.CODE.matcher(grade).matches()) {
            throw new InvalidGradeException("A grade's code must be one to three capital letters.");
        }
        body.set(new GradeAddRequest(request.user().trim(), grade));
    }
}
