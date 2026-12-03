package net.officefloor.hq.app.rate;

import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks every pasted line (grade,rate[,from[,to]]; blank lines are skipped) with the rate form's
 * rules before anything is set; the first that fails refuses the whole import.
 */
public class ValidateRateImport {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, net.officefloor.hq.app.grade.GradeRepository grades,
            @RequestBody @Valid RateImportRequest request, Out<ValidRateImport> body)
            throws InvalidRateException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String user = request.user().trim();
        String text = request.text() == null ? "" : request.text();
        List<String> sheetGrades = grades.grades(sheetId);
        List<ValidRate> out = new ArrayList<>();
        int lineNo = 0;
        for (String line : text.split("\\r?\\n", -1)) {
            lineNo++;
            if (line.isBlank()) {
                continue;
            }
            String[] f = line.split(",", -1);
            if (f.length < 2 || f.length > 4) {
                throw new InvalidRateException("Line " + lineNo + ": expected grade,rate[,from[,to]].");
            }
            try {
                out.add(ValidateRate.check(sheetGrades, user, f[0], f[1], f.length > 2 ? f[2] : null, f.length > 3 ? f[3] : null));
            } catch (InvalidRateException e) {
                throw new InvalidRateException("Line " + lineNo + ": " + e.getMessage());
            }
        }
        if (out.isEmpty()) {
            throw new InvalidRateException("Paste at least one line of grade,rate[,from[,to]].");
        }
        body.set(new ValidRateImport(user, out));
    }
}
