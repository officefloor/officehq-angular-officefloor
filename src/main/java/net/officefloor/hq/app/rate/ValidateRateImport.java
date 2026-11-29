package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks every line of a rate import before anything is written, by exactly the rate form's rules. A
 * line is grade,rate,from,to; the last two may be absent or blank. Blank lines are skipped. One bad
 * line refuses the whole import.
 */
public class ValidateRateImport {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RateImportRequest request,
            net.officefloor.hq.app.setting.SettingRepository viewerRoles, RateRepository repository,
            Out<ValidRateImport> body) throws InvalidRateException {
        String user = request == null ? null : request.user();
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, user, InvalidRateException::new);
        String text = request == null || request.text() == null ? "" : request.text();
        String id = sheetId == null ? "" : sheetId.trim();
        List<ValidRate> rates = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            String[] f = raw[i].split(",", -1);
            if (f.length > 4) {
                throw new InvalidRateException("Line " + (i + 1) + ": Enter grade,rate,from,to.");
            }
            RateRequest line = new RateRequest(user, f.length > 1 ? f[1] : "", f.length > 2 ? f[2] : "",
                    f.length > 3 ? f[3] : "");
            try {
                rates.add(ValidateRate.check(id, f[0], line, repository));
            } catch (InvalidRateException e) {
                throw new InvalidRateException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (rates.isEmpty()) {
            throw new InvalidRateException("Paste at least one line of grade,rate,from,to.");
        }
        body.set(new ValidRateImport(user == null ? null : user.trim(), id, List.copyOf(rates)));
    }
}
