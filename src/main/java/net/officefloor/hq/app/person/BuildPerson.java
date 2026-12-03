package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class BuildPerson {
    public void build(@PathVariable("sheetId") String sheetId, @Val PersonRequest request,
            SheetRepository sheets, PersonRepository people, net.officefloor.hq.app.grade.GradeRepository grades, Audit audit, Rollup rollup, Out<PersonResponse> person)
            throws SheetNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        if (grades.isRetired(id, request.grade())) {
            throw new InvalidPersonException(net.officefloor.hq.app.grade.GradeRepository.refusal(request.grade()));
        }
        if (people.nameTaken(id, request.name(), null)) {
            throw InvalidPersonException.nameInUse();
        }
        if (people.contactInUse(id, request.contact(), null)) {
            throw InvalidPersonException.contactInUse();
        }
        person.set(add(id, request, people, audit, rollup));
    }

    /** Add a checked person to the sheet as the form does: stored, audited PERSON_ADDED and rolled up. */
    static PersonResponse add(String id, PersonRequest request, PersonRepository people, Audit audit, Rollup rollup) {
        Rollup.Snapshot before = rollup.take(id);
        Integer terms = request.terms() == null ? null : Integer.valueOf(request.terms());
        PersonResponse added = people.add(id, request.name(), request.grade(), terms);
        if (request.contact() != null) {
            people.setContact(id, added.id(), request.contact());
            added = people.find(id, added.id()).orElseThrow();
        }
        if (request.tags() != null) {
            people.setTags(id, added.id(), request.tags());
            added = people.find(id, added.id()).orElseThrow();
        }
        java.util.List<String> fields = new java.util.ArrayList<>();
        fields.add("name=" + added.name());
        fields.add("grade=" + added.grade());
        if (terms != null) {
            fields.add("terms=" + terms);
        }
        if (request.contact() != null) {
            fields.add("contact=" + request.contact());
        }
        audit.change("PERSON_ADDED", id, request.user().trim(), fields.toArray(String[]::new));
        rollup.record(id, request.user().trim(), before);
        return added;
    }
}
