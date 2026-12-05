package net.officefloor.hq.app.opening;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the pasted lines (name,period,amount; blank lines are skipped) and checks every one: the name is a person on
 * the sheet by name or alias, the period one on the sheet, the amount two decimals, 0.00 or more. Throws on the first
 * line that fails, or when there is no line, so nothing is written; otherwise publishes the checked lines in order.
 */
public class ValidateOpeningImport {
    private static final Pattern AMOUNT = Pattern.compile("\\d+\\.\\d{2}");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody OpeningImportRequest request,
            PersonRepository people, PeriodRepository periods, Out<CheckedOpenings> checked)
            throws InvalidOpeningException {
        String sheet = sheetId.trim();
        String text = request == null || request.text() == null ? "" : request.text();
        List<Period> sheetPeriods = periods.list(sheet);
        List<CheckedOpenings.Line> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) continue;
            String at = "Line " + (i + 1) + ": ";
            String[] f = line.split(",", -1);
            if (f.length != 3) throw new InvalidOpeningException(at + "give name,period,amount.");
            String name = f[0].trim();
            Person person = name.isEmpty() ? null : people.findByName(sheet, name);
            if (person == null) throw new InvalidOpeningException(at + "no person \"" + name + "\" on the sheet.");
            String periodName = f[1].trim();
            Period period = sheetPeriods.stream().filter(p -> p.name().equals(periodName)).findFirst()
                    .or(() -> sheetPeriods.stream().filter(p -> p.name().equalsIgnoreCase(periodName)).findFirst())
                    .orElse(null);
            if (period == null) throw new InvalidOpeningException(at + "no period \"" + periodName + "\" on the sheet.");
            String amount = f[2].trim();
            if (!AMOUNT.matcher(amount).matches()) {
                throw new InvalidOpeningException(at + "the amount must have two decimals and be 0.00 or more.");
            }
            long cents;
            try {
                cents = Math.addExact(Math.multiplyExact(Long.parseLong(amount.substring(0, amount.length() - 3)), 100L),
                        Long.parseLong(amount.substring(amount.length() - 2)));
            } catch (ArithmeticException | NumberFormatException e) {
                throw new InvalidOpeningException(at + "the amount is too large.");
            }
            lines.add(new CheckedOpenings.Line(person, period, cents));
        }
        if (lines.isEmpty()) throw new InvalidOpeningException("Paste at least one line of name,period,amount.");
        checked.set(new CheckedOpenings(lines));
    }
}
