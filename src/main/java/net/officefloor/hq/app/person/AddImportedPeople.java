package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.Objects;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Takes each checked line, in order. A line naming a person on the sheet updates them as the person form edits
 * one: their grade recorded from the sheet's today (nothing when it is the grade already in force then), their
 * terms and contact set when the line gives them; PERSON_EDITED. Any other line adds a person exactly as the person
 * form adds one: PERSON_ADDED. Each is followed by the figures it moved (ROLLUP, TOTALS). How many were added and
 * updated goes on.
 */
public class AddImportedPeople {
    public PeopleImportResponse add(@Val ImportedPeople imported, @Val Sheet sheet, PersonRepository repository,
            SheetRepository sheets, Rollup rollup, HttpServletRequest request, Audit audit) {
        String user = AuditLine.user(request);
        RecordPersonAdded added = new RecordPersonAdded();
        RecordPersonEdited edited = new RecordPersonEdited();
        int addedCount = 0;
        int updatedCount = 0;
        for (ImportedPeople.Line line : imported.lines()) {
            PersonRequest p = line.person();
            Figures before = rollup.figures(sheet.id());
            if (line.existing() == null) {
                Person person = repository.insert(sheet.id(), p.name(), p.grade(), p.termsDays(), p.contactValue());
                added.record(person, request, audit);
                addedCount++;
            } else {
                Person was = repository.find(sheet.id(), line.existing().id());
                repository.update(was.id(), was.version(), was.name());
                LocalDate today = sheets.today(sheet.id());
                if (!p.grade().equals(was.gradeOn(today))) {
                    repository.setGrade(was.id(), p.grade(), today);
                }
                Integer terms = p.termsDays();
                if (terms != null && !Objects.equals(terms, was.terms())) {
                    repository.setTerms(was.id(), terms);
                }
                String contact = p.contactValue();
                if (contact != null && !Objects.equals(contact, was.contact())) {
                    repository.setContact(was.id(), contact);
                }
                edited.record(repository.find(sheet.id(), was.id()), was, request, audit);
                updatedCount++;
            }
            rollup.record(sheet.id(), user, before);
        }
        return new PeopleImportResponse(addedCount, updatedCount);
    }
}
