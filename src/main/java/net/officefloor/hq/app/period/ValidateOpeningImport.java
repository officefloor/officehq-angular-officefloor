package net.officefloor.hq.app.period;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks the shape of every pasted opening balance line: name,period,amount with an amount of 0.00 or more. */
public class ValidateOpeningImport {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid OpeningImportRequest request, Out<ValidOpeningImport> body)
            throws InvalidPeriodException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String text = request.text() == null ? "" : request.text();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        List<OpeningLine> lines = new ArrayList<>();
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].trim().isEmpty()) {
                continue;
            }
            lines.add(parse(i + 1, raw[i]));
        }
        if (lines.isEmpty()) {
            throw new InvalidPeriodException("Paste at least one line of name,period,amount.");
        }
        body.set(new ValidOpeningImport(request.user().trim(), List.copyOf(lines)));
    }

    private static OpeningLine parse(int n, String line) throws InvalidPeriodException {
        String[] f = line.split(",", -1);
        if (f.length != 3) {
            throw refused(n, "a line needs name,period,amount.");
        }
        String name = f[0].trim();
        String period = f[1].trim();
        String amount = f[2].trim();
        if (name.isEmpty()) {
            throw refused(n, "an opening balance needs the name of a person on the sheet.");
        }
        if (period.isEmpty()) {
            throw refused(n, "an opening balance needs a period on the sheet.");
        }
        if (!amount.matches("\\d{1,15}\\.\\d{2}")) {
            throw refused(n, "the amount must have two decimals and be 0.00 or more.");
        }
        return new OpeningLine(n, name, period, new BigDecimal(amount));
    }

    static InvalidPeriodException refused(int line, String message) {
        return new InvalidPeriodException("Line " + line + ": " + message);
    }
}
