package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a grade to retire: one of the sheet's grades. */
public class ValidateGradeRetire {

    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, @RequestBody GradeRetireRequest request,
            SheetRepository repository, Out<ValidGradeRetire> retire)
            throws InvalidGradeException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!repository.isGrade(sheetId, grade)) {
            throw new InvalidGradeException("Choose one of the sheet's grades");
        }
        retire.set(new ValidGradeRetire(grade));
    }
}
