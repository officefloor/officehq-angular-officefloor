package net.officefloor.hq.app.period;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/openings: every pasted line names a person on the sheet (by name or alias)
 * and a period on the sheet; all are checked first, and when any is refused nothing is written. Each
 * line then adds its amount to the person's opening figure for the period (which adds to their carried
 * figure for it), audited OPENING_SET in line order.
 */
public class ImportOpenings {
    public void importOpenings(@PathVariable("sheetId") String sheetId, @Val OpeningLines lines, PersonStore people,
            PeriodStore periods, @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<OpeningResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        java.util.Set<String> onSheet = new java.util.HashSet<>();
        for (Period p : periods.list(sheet)) {
            onSheet.add(p.name());
        }
        List<Person> matched = new ArrayList<>();
        for (OpeningLine line : lines.lines()) {
            Person person = people.findByName(sheet, line.name());
            if (person == null) {
                throw new InvalidSheetRequestException("Line " + line.number() + " (" + line.name() + "): "
                        + PersonStore.NO_PERSON);
            }
            if (!onSheet.contains(line.period())) {
                throw new InvalidSheetRequestException("Line " + line.number() + " (" + line.period()
                        + "): no such period on this sheet.");
            }
            matched.add(person);
        }
        for (int i = 0; i < matched.size(); i++) {
            OpeningLine line = lines.lines().get(i);
            Person person = matched.get(i);
            periods.addOpening(sheet, line.period(), person.id(), line.amount());
            audit.record("OPENING_SET sheet=" + sheet + " by=" + by + " name=" + person.name() + " period="
                    + line.period() + " amount=" + line.amount().toPlainString());
        }
        response.send(new OpeningResult(matched.size()));
    }
}
