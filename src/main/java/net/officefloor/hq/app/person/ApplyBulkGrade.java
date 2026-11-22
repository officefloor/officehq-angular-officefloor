package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Give each selected person, in list order, the grade from the from-date exactly as the person form
 * would (keeping their name and terms), each with its PERSON_EDITED and rollup lines. A selected
 * person not on the sheet refuses the whole change before anything is written. A viewer can change
 * nobody: their bulk grade changes no one and reports 0 changed.
 */
public class ApplyBulkGrade {
    public void apply(@Val BulkGradeChange change, PersonRepository repository, SheetRepository sheets, SettingsRepository settings, Audit audit,
            Rollup rollup, Out<BulkGradeResponse> out) throws PersonNotFoundException, PersonConflictException {
        List<Person> selected = repository.list(change.sheetId()).stream()
                .filter(p -> change.personIds().contains(p.id())).toList();
        if (selected.size() != change.personIds().size()) {
            throw new PersonNotFoundException(change.personIds().stream()
                    .filter(id -> selected.stream().noneMatch(p -> p.id() == id)).findFirst().orElseThrow().toString());
        }
        if (settings.isViewer(change.sheetId(), change.user())) {
            out.set(new BulkGradeResponse(0));
            return;
        }
        int changed = 0;
        for (Person p : selected) {
            Person current = repository.find(change.sheetId(), p.id()).orElseThrow();
            PersonChange edit = new PersonChange(change.sheetId(), change.user(), current.name(), change.grade(),
                    change.gradeFrom(), null, current.terms(), current.contact());
            ApplyPerson.edit(edit, p.id(), current, repository, sheets, audit, rollup);
            changed++;
        }
        out.set(new BulkGradeResponse(changed));
    }
}
