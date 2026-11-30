package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a retirement of a grade before anything is written: a signed-in user, a loaded sheet, a grade
 * of A, B or C that is not already retired. Publishes the checked retirement.
 */
public class ValidateGradeRetire {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GradeRetireRequest request,
            SettingRepository settings, GradeRepository repository, Out<ValidGradeRetire> retire)
            throws InvalidGradeException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidGradeException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidGradeException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidGradeException::new);
        if (!GradeRepository.GRADES.contains(grade)) {
            throw new InvalidGradeException("Choose a grade of A, B or C.");
        }
        if (repository.isRetired(id, grade)) {
            throw new InvalidGradeException("Grade " + grade + " is already retired.");
        }
        retire.set(new ValidGradeRetire(by, id, grade));
    }
}
