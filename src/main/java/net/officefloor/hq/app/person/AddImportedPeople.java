package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Adds each checked person, in order, exactly as the person form adds one: PERSON_ADDED, then the figures it moved
 * (ROLLUP, TOTALS). How many were added goes on.
 */
public class AddImportedPeople {
    public PeopleImportResponse add(@Val ImportedPeople imported, @Val Sheet sheet, PersonRepository repository,
            Rollup rollup, HttpServletRequest request, Audit audit) {
        String user = AuditLine.user(request);
        RecordPersonAdded recorder = new RecordPersonAdded();
        for (PersonRequest p : imported.people()) {
            Figures before = rollup.figures(sheet.id());
            Person person = repository.insert(sheet.id(), p.name(), p.grade(), p.termsDays(), p.contactValue());
            recorder.record(person, request, audit);
            rollup.record(sheet.id(), user, before);
        }
        return new PeopleImportResponse(imported.people().size());
    }
}
