package net.officefloor.hq.app.rate;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the rate; refuses a to-date before the from-date, a from- or to-date that is not a date (yyyy-mm-dd), or a grade the sheet does not have, or a percent that is not 0 or more with up to two decimals. */
public class ValidateRate {
    public void validate(@PathVariable("sheetId") String sheetId, net.officefloor.hq.app.grade.GradeRepository grades, @PathVariable("grade") String grade, @RequestBody RateRequest request,
            Out<ValidRate> body) throws InvalidRateException {
        body.set(RateRules.check(grade, request, g -> grades.isGrade(sheetId, g)));
    }
}
