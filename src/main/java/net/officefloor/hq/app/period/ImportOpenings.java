package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Paste opening balances. Every line is checked first: its name a person on the sheet (by name or
 *  alias) and its period a period on the sheet; when any fails nothing is written. Then, in order, each
 *  line adds its amount to the person's opening balance for the period (part of their carried figure)
 *  and writes OPENING_SET name=&lt;name&gt; period=&lt;period&gt; amount=&lt;amount&gt;. */
public class ImportOpenings {

    public void importOpenings(@Val ImportedOpenings imported, @Val Sheet sheet, PersonRepository people,
            PeriodRepository periods, Audit audit, HttpServletRequest http, Out<ImportOpeningsResult> resultOut)
            throws InvalidPeriodException {
        periods.lockSheet(sheet.getId());
        List<Period> onSheet = periods.findBySheetIdOrderByFromAsc(sheet.getId());
        List<Person> persons = new ArrayList<>();
        List<Period> targets = new ArrayList<>();
        for (ImportedOpenings.Line line : imported.lines()) {
            Person person = people.findBySheetIdAndNameOrAlias(sheet.getId(), line.name()).orElse(null);
            if (person == null) {
                throw new InvalidPeriodException("Line " + line.number() + ": " + line.name() + " is not on the sheet.");
            }
            Period period = onSheet.stream().filter(p -> p.getName().equals(line.period())).findFirst().orElse(null);
            if (period == null) {
                throw new InvalidPeriodException("Line " + line.number() + ": " + line.period() + " is not a period on the sheet.");
            }
            persons.add(person);
            targets.add(period);
        }
        String user = Audit.user(http);
        for (int i = 0; i < imported.lines().size(); i++) {
            ImportedOpenings.Line line = imported.lines().get(i);
            Period period = targets.get(i);
            period.addOpening(persons.get(i).getId(), line.amount());
            periods.save(period);
            periods.flush();
            audit.change("OPENING_SET", sheet.getId(), user, "name=" + persons.get(i).getName(),
                    "period=" + period.getName(), "amount=" + line.amount().setScale(2).toPlainString());
        }
        resultOut.set(new ImportOpeningsResult(imported.lines().size()));
    }
}
