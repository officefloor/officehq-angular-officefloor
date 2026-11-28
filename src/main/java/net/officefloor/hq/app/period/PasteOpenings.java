package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Paste opening balances, one per line as name,period,amount: a person on the sheet by name or alias, a
 * period on the sheet, and an amount of two decimals, 0.00 or more. Every line is checked before anything
 * is written: one failing line refuses the whole paste. Each line then adds its amount to the person's
 * opening balance for the period (part of their carried figure for it), writing OPENING_SET, in paste order.
 */
public class PasteOpenings {

    private record Line(PersonResponse person, String period, BigDecimal amount) {
    }

    public void paste(@PathVariable("sheetId") String sheetId, @RequestBody PasteOpeningsRequest request,
            SheetRepository sheets, PeriodRepository periods, PersonRepository people, SettingRepository settings,
            Audit audit, ObjectResponse<PasteOpeningsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        periods.lockSheet(id);
        String text = request == null || request.text() == null ? "" : request.text();

        List<Line> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            try {
                lines.add(check(id, raw[i], periods, people));
            } catch (InvalidSheetException e) {
                throw new InvalidSheetException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) throw new InvalidSheetException("Paste at least one line of name,period,amount.");

        for (Line line : lines) {
            periods.addOpening(id, line.period(), line.person().id(), line.amount());
            audit.record("OPENING_SET sheet=" + id + " by=" + by + " name=" + line.person().name() + " period="
                    + line.period() + " amount=" + line.amount().toPlainString());
        }
        response.send(new PasteOpeningsResponse(lines.size()));
    }

    private static Line check(String sheetId, String line, PeriodRepository periods, PersonRepository people)
            throws InvalidSheetException {
        String[] f = line.split(",", -1);
        if (f.length != 3) throw new InvalidSheetException("Write the line as name,period,amount.");
        String name = f[0].trim();
        if (name.isEmpty()) throw new InvalidSheetException("Enter a name.");
        PersonResponse person = people.findByName(sheetId, name);
        if (person == null) throw new InvalidSheetException(name + " is not on the sheet.");
        String periodName = f[1].trim();
        if (periodName.isEmpty()) throw new InvalidSheetException("Enter a period.");
        PeriodResponse period = periods.find(sheetId, periodName);
        if (period == null) throw new InvalidSheetException("Period " + periodName + " is not on the sheet.");
        String amount = f[2].trim();
        if (!amount.matches("\\d+\\.\\d{2}"))
            throw new InvalidSheetException("Enter an amount of two decimals, 0.00 or more.");
        BigDecimal value = new BigDecimal(amount);
        if (value.precision() - value.scale() > 12) throw new InvalidSheetException("The amount is too large.");
        return new Line(person, period.name(), value);
    }
}
