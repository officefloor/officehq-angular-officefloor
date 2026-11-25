package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/rates/import: lines of grade,rate,from,to (from and to may be absent
 * or blank; blank lines are skipped). Every line is checked first with the rate form's rules; one
 * failing line refuses the whole import and nothing is written. Otherwise each line is set in order
 * exactly as the form sets it (replacing a rate with the same grade and from-date, writing RATE_SET).
 * Responds with the rates set, in order.
 */
public class ImportRates {
    public void importRates(@PathVariable("sheetId") String sheetId, @RequestBody RateImportRequest request,
            SheetStore sheets, net.officefloor.hq.app.settings.GradeStore grades, RateStore store, Audit audit, Rollup rollup, SettingsStore roles,
            ObjectResponse<List<Rate>> response) throws InvalidRateException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String text = request == null || request.text() == null ? "" : request.text();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidRateException("Sign in first.");
        if (sheets.today(sheet) == null) throw new InvalidRateException("Load the sheet first.");
        if (roles.viewer(sheet, user)) throw new InvalidRateException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidRateException(Role.ARCHIVED_REFUSED);

        List<RateInput> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r");
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            String[] f = raw[i].split(",", -1);
            try {
                if (f.length > 4) throw new InvalidRateException("Give at most grade,rate,from,to.");
                RateInput line = RateInput.of(new RateRequest(f[0], f.length > 1 ? f[1] : "",
                        f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : "", user));
                if (!grades.exists(sheet, line.grade())) throw new InvalidRateException("Choose one of the sheet's grades.");
                lines.add(line);
            } catch (InvalidRateException e) {
                throw new InvalidRateException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) throw new InvalidRateException("Paste at least one line of grade,rate,from,to.");

        List<Rate> set = new ArrayList<>();
        for (RateInput in : lines) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Rate saved = store.set(sheet, in);
            List<String> fields = new ArrayList<>();
            fields.add("grade=" + saved.grade());
            fields.add("rate=" + saved.rate());
            if (saved.from() != null) fields.add("from=" + saved.from());
            if (saved.to() != null) fields.add("to=" + saved.to());
            audit.change("RATE_SET", sheet, in.user(), fields.toArray(new String[0]));
            rollup.audit(sheet, in.user(), before);
            set.add(saved);
        }
        response.send(set);
    }
}
