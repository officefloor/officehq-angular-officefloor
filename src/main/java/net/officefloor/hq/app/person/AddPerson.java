package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Add a person to the sheet. A refused add writes nothing. */
public class AddPerson {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PersonRequest request,
            SheetRepository sheets, PersonRepository people, net.officefloor.hq.app.grade.GradeRepository grades,  Audit audit, Rollup rollup,
            net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String name = PersonFields.name(request);
        String grade = PersonFields.grade(request, grades.all(id));
        Integer terms = PersonFields.terms(request);
        java.time.LocalDate termsFrom = PersonFields.termsFrom(request);
        String contact = PersonFields.contact(request);
        java.util.List<String> tags = net.officefloor.hq.app.claim.ClaimFields.tags(request == null ? null : request.tags());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        grades.requireChoosable(id, grade);
        PersonFields.unique(people, id, name, null);
        PersonFields.uniqueContact(people, id, contact, null);
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        long personId = people.add(id, name, grade, termsFrom == null ? terms : null, contact);
        if (termsFrom != null) people.recordTerms(id, personId, termsFrom, terms);
        if (!tags.isEmpty()) people.setTags(id, personId, tags);
        audit.record("PERSON_ADDED sheet=" + id + " by=" + by + " name=" + name + " grade=" + grade
                + (terms == null ? "" : " terms=" + terms)
                + (contact == null ? "" : " contact=" + contact));
        rollup.report(id, by, figuresBefore);
        PersonResponse added = people.find(id, personId);
        response.send(added != null ? added : new PersonResponse(personId, name, grade, 1));
    }
}
