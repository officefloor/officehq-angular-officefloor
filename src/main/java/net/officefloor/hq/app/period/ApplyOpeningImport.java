package net.officefloor.hq.app.period;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Every line is checked against the sheet (its person, its period) before anything is written; then, in paste
 * order, each adds its amount to the person's opening balance for the period (OPENING_SET).
 */
public class ApplyOpeningImport {
    private record Checked(OpeningLine line, PersonResponse person, PeriodResponse period) {
    }

    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidOpeningImport request, SheetRepository sheets,
            PersonRepository people, PeriodRepository periods, Audit audit, Out<OpeningsImported> out)
            throws SheetNotFoundException, InvalidPeriodException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        periods.lockSheet(id);
        List<Checked> checked = new ArrayList<>();
        for (OpeningLine line : request.lines()) {
            PersonResponse person = people.findByName(id, line.name()).orElseThrow(() -> ValidateOpeningImport
                    .refused(line.line(), "no one named " + line.name() + " is on the sheet."));
            PeriodResponse period = periods.lockByName(id, line.period()).orElseThrow(() -> ValidateOpeningImport
                    .refused(line.line(), "no period named " + line.period() + " is on the sheet."));
            checked.add(new Checked(line, person, period));
        }
        for (Checked c : checked) {
            periods.addOpening(id, c.period().name(), c.person().id(), c.line().amount());
            audit.change("OPENING_SET", id, request.user(), "name=" + c.person().name(),
                    "period=" + c.period().name(), "amount=" + c.line().amount().setScale(2).toPlainString());
        }
        out.set(new OpeningsImported(checked.size(), periods.list(id)));
    }
}
