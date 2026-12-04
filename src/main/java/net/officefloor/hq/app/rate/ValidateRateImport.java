package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import net.officefloor.hq.app.sheet.SheetIds;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Split a rate import into its lines (blank lines skipped) and check each by the rate form's rules.
 * Nothing is written here.
 */
public class ValidateRateImport {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RateImportRequest request,
            net.officefloor.hq.app.grade.GradeStore grades, Out<RateImportLines> lines)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String text = request == null || request.text() == null ? "" : request.text();
        String[] raw = text.split("\r?\n|\r", -1);
        List<RateFields> checked = new ArrayList<>();
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] parts = line.split(",", -1);
            if (parts.length < 2 || parts.length > 4) {
                throw new InvalidSheetRequestException("Line " + number + ": enter grade,rate,from,to.");
            }
            try {
                RateFields line_ = RateRules.check(new RateRequest(parts[0], parts[1],
                        parts.length > 2 ? parts[2] : "", parts.length > 3 ? parts[3] : ""));
                grades.refuseUnknown(sheet, line_.grade());
                checked.add(line_);
            } catch (InvalidSheetRequestException e) {
                throw new InvalidSheetRequestException("Line " + number + ": " + e.getMessage());
            }
        }
        if (checked.isEmpty()) {
            throw new InvalidSheetRequestException("Paste at least one line of grade,rate,from,to.");
        }
        lines.set(new RateImportLines(checked));
    }
}
