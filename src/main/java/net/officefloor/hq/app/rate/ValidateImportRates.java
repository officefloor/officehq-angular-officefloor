package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and check pasted lines of grade,rate,from,to (the last two may be absent or blank), each by the
 * rate form's rules. Blank lines are skipped; a paste with no line is refused.
 */
public class ValidateImportRates {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ImportRatesRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<ImportRatesChange> out) throws InvalidRateException {
        String user = request == null ? null : request.user();
        String text = request == null || request.text() == null ? "" : request.text();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        List<RateChange> rates = new ArrayList<>();
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] f = raw[i].split(",", -1);
            if (f.length < 2 || f.length > 4) {
                throw new InvalidRateException("Line " + number + ": give grade,rate,from,to");
            }
            try {
                rates.add(RateRules.check(sheetId, f[0], new RateRequest(user, f[1], f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : ""),
                        settings, sheets));
            } catch (InvalidRateException e) {
                throw new InvalidRateException("Line " + number + ": " + e.getMessage());
            }
        }
        if (rates.isEmpty()) {
            throw new InvalidRateException("Paste at least one line of grade,rate,from,to");
        }
        out.set(new ImportRatesChange(List.copyOf(rates)));
    }
}
