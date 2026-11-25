package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/openings/import: lines of name,period,amount (blank lines skipped). The
 * name is a person on the sheet by name or alias (ignoring case), the period a period on the sheet,
 * the amount two decimals, 0.00 or more. Every line is checked first; one failing line refuses the
 * whole paste and nothing is written. Otherwise each line, in order, adds its amount to the person's
 * opening balance for the period (and so to their carried figure for it), writing OPENING_SET.
 * Responds with how many lines went through and the sheet's periods now.
 */
public class ImportOpenings {

    private static final Pattern AMOUNT = Pattern.compile("\\d{1,12}\\.\\d{2}");

    private record Line(Person person, Period period, BigDecimal amount) {
    }

    public void importOpenings(@PathVariable("sheetId") String sheetId, @RequestBody OpeningImportRequest request,
            SheetStore sheets, PeriodStore store, PersonStore people, Audit audit, SettingsStore roles,
            ObjectResponse<ImportedOpenings> response) throws InvalidPeriodException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String text = request == null || request.text() == null ? "" : request.text();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPeriodException("Sign in first.");
        if (sheets.today(sheet) == null) throw new InvalidPeriodException("Load the sheet first.");
        if (roles.viewer(sheet, user)) throw new InvalidPeriodException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPeriodException(Role.ARCHIVED_REFUSED);

        List<Line> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r");
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            String prefix = "Line " + (i + 1) + ": ";
            String[] f = raw[i].split(",", -1);
            if (f.length != 3) throw new InvalidPeriodException(prefix + "Give name,period,amount.");
            String name = f[0].trim();
            String periodName = f[1].trim();
            String amount = f[2].trim();
            if (name.isEmpty()) throw new InvalidPeriodException(prefix + "Give a name.");
            Person person = people.findByName(sheet, name);
            if (person == null) throw new InvalidPeriodException(prefix + "No one on this sheet is called " + name + ".");
            if (periodName.isEmpty()) throw new InvalidPeriodException(prefix + "Give a period.");
            Period period = store.find(sheet, periodName);
            if (period == null) throw new InvalidPeriodException(prefix + "There is no period " + periodName + " on this sheet.");
            if (!AMOUNT.matcher(amount).matches())
                throw new InvalidPeriodException(prefix + "The amount must have two decimals and be 0.00 or more.");
            lines.add(new Line(person, period, new BigDecimal(amount)));
        }
        if (lines.isEmpty()) throw new InvalidPeriodException("Paste at least one line of name,period,amount.");

        for (Line l : lines) {
            store.addOpening(sheet, l.period().name(), l.person().id(), l.amount().movePointRight(2).longValueExact(), user);
            audit.change("OPENING_SET", sheet, user, "name=" + l.person().name(), "period=" + l.period().name(),
                    "amount=" + l.amount().toPlainString());
        }
        response.send(new ImportedOpenings(lines.size(), store.list(sheet)));
    }
}
