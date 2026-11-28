package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Import rates, one per line as grade,rate,from,to (from and to may be absent or blank; blank lines
 * are skipped). Every line is checked with the rate form's rules first; one failing line refuses the
 * whole import and writes nothing. Otherwise each line is set in order exactly as the rate form would.
 */
public class ImportRates {
    public void importRates(@PathVariable("sheetId") String sheetId, @RequestBody ImportRatesRequest request,
            SheetRepository sheets, net.officefloor.hq.app.grade.GradeRepository grades, RateRepository rates, Audit audit, Rollup rollup, SettingRepository settings,
            ObjectResponse<ImportRatesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        String text = request == null || request.text() == null ? "" : request.text();

        List<String> known = grades.all(id);
        List<RateFields.Parsed> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            try {
                String[] f = raw[i].split(",", -1);
                if (f.length < 2 || f.length > 4)
                    throw new InvalidSheetException("Write the line as grade,rate,from,to.");
                lines.add(RateFields.parse(known, f[0], f[1], f.length > 2 ? f[2] : null, f.length > 3 ? f[3] : null));
            } catch (InvalidSheetException e) {
                throw new InvalidSheetException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) throw new InvalidSheetException("Paste at least one line of grade,rate,from,to.");

        List<RateResponse> set = new ArrayList<>();
        for (RateFields.Parsed line : lines) set.add(RateSetter.apply(id, by, line, sheets.today(id), rates, audit, rollup));
        response.send(new ImportRatesResponse(set.size(), set));
    }
}
