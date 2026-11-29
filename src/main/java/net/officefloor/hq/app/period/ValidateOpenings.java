package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks every line of an openings paste before anything is written: a person on the sheet by name or
 * alias (compared as names are), a period on the sheet by name, and an amount of two decimals, 0.00 or
 * more. A line is name,period,amount; blank lines are skipped. One bad line refuses the whole paste.
 */
public class ValidateOpenings {
    private static final java.util.regex.Pattern AMOUNT = java.util.regex.Pattern.compile("\\d+\\.\\d{2}");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody OpeningRequest request,
            SettingRepository settings, PersonRepository people, PeriodRepository periods,
            Out<ValidOpenings> body) throws InvalidPeriodException {
        String id = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (id.isEmpty() || user.isEmpty()) {
            throw new InvalidPeriodException("Sign in and load a sheet first.");
        }
        ViewerGuard.refuse(settings, id, user, InvalidPeriodException::new);
        String text = request.text() == null ? "" : request.text();
        List<Period> onSheet = periods.list(id);
        List<ValidOpenings.Line> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            String at = "Line " + (i + 1) + ": ";
            String[] f = raw[i].split(",", -1);
            if (f.length != 3) {
                throw new InvalidPeriodException(at + "Enter name,period,amount.");
            }
            String name = f[0].strip();
            String periodName = f[1].strip();
            String amount = f[2].strip();
            if (name.isEmpty()) {
                throw new InvalidPeriodException(at + "Enter a name.");
            }
            var person = people.findByName(id, name).orElse(null);
            if (person == null) {
                throw new InvalidPeriodException(at + name + " is not on this sheet.");
            }
            Period period = onSheet.stream().filter(p -> p.name().equals(periodName)).findFirst().orElse(null);
            if (period == null) {
                throw new InvalidPeriodException(at + "There is no period " + periodName + " on this sheet.");
            }
            if (!AMOUNT.matcher(amount).matches()) {
                throw new InvalidPeriodException(at + "Enter an amount of 0.00 or more with two decimals.");
            }
            lines.add(new ValidOpenings.Line(person, period, new BigDecimal(amount).setScale(2)));
        }
        if (lines.isEmpty()) {
            throw new InvalidPeriodException("Paste at least one line of name,period,amount.");
        }
        body.set(new ValidOpenings(id, user, List.copyOf(lines)));
    }
}
