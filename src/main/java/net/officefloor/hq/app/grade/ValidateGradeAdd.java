package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an addition of a grade before anything is written: a signed-in user, a loaded sheet, and a code
 * of one to three capital letters (surrounding spaces dropped) that is not yet one of the sheet's grades.
 * Publishes the checked addition.
 */
public class ValidateGradeAdd {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GradeAddRequest request,
            SettingRepository settings, GradeRepository repository, Out<ValidGradeAdd> add)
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
        if (!GradeRepository.CODE.matcher(grade).matches()) {
            throw new InvalidGradeException("Enter a grade of one to three capital letters.");
        }
        if (repository.exists(id, grade)) {
            throw new InvalidGradeException("Grade " + grade + " already exists.");
        }
        add.set(new ValidGradeAdd(by, id, grade));
    }
}
