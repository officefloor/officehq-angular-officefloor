package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/import: add every imported person, in order, each exactly as the
 * person form would (audited and rolled up the same). Every name and contact is checked against the
 * sheet first: when any is taken, nothing is written.
 */
public class ImportPeople {
    public void importPeople(@PathVariable("sheetId") String sheetId, @Val ImportLines lines, PersonStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<ImportResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        List<PersonFields> people = lines.people();
        for (int i = 0; i < people.size(); i++) {
            try {
                store.checkAddable(sheet, people.get(i));
            } catch (InvalidSheetRequestException e) {
                throw new InvalidSheetRequestException("Person " + (i + 1) + " (" + people.get(i).name() + "): "
                        + e.getMessage());
            }
        }
        List<Person> added = new ArrayList<>();
        for (PersonFields fields : people) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person p = store.add(sheet, fields);
            audit.record("PERSON_ADDED sheet=" + sheet + " by=" + by + " name=" + p.name() + " grade=" + p.grade()
                    + (p.terms() == null ? "" : " terms=" + p.terms())
                    + (p.contact() == null ? "" : " contact=" + p.contact()));
            rollup.report(sheet, by, before);
            added.add(p);
        }
        response.send(new ImportResult(added.size(), added));
    }
}
