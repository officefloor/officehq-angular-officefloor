package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * One change: every person is checked against the sheet (and its tree) before any is added, so a refused import
 * stores nothing and audits nothing. Then each line is applied in order: a line naming a person on the sheet (by name or
 * alias) edits them as the person form does, any other adds a person as the form adds them.
 */
public class BuildImportPeople {
    public void build(@PathVariable("sheetId") String sheetId, @Val ValidImportPeople request, SheetRepository sheets,
            PersonRepository people, net.officefloor.hq.app.grade.GradeRepository grades, Audit audit, Rollup rollup, Out<ImportedPeople> out)
            throws SheetNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        // each line is matched (by name or alias, as names are compared) to a person on the sheet: an update
        List<PersonResponse> matched = new ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (PersonRequest p : request.people()) {
            PersonResponse stored = people.findByName(id, p.name()).orElse(null);
            matched.add(stored);
            if (grades.isRetired(id, p.grade()) && (stored == null || !p.grade().equals(stored.grade()))) {
                throw new InvalidPersonException(p.name() + ": " + net.officefloor.hq.app.grade.GradeRepository.refusal(p.grade()));
            }
            if (stored == null) {
                if (people.nameTaken(id, p.name(), null)) {
                    throw new InvalidPersonException(p.name() + ": " + InvalidPersonException.nameInUse().getMessage());
                }
                if (people.contactInUse(id, p.contact(), null)) {
                    throw new InvalidPersonException(p.name() + ": " + InvalidPersonException.contactInUse().getMessage());
                }
                continue;
            }
            if (!seen.add(stored.id())) {
                throw new InvalidPersonException(p.name() + ": " + stored.name() + " is named more than once in the paste.");
            }
            if (people.usedInTree(id, stored.name())) {
                throw new InvalidPersonException(p.name() + ": " + InvalidPersonException.nameInUse().getMessage());
            }
            for (String alias : stored.aliases()) {
                if (people.usedInTree(id, alias)) {
                    throw new InvalidPersonException(p.name() + ": the alias " + alias
                            + " is already a name or alias in this sheet's tree.");
                }
            }
            if (people.contactInUse(id, p.contact(), stored.id())) {
                throw new InvalidPersonException(p.name() + ": " + InvalidPersonException.contactInUse().getMessage());
            }
        }
        List<PersonResponse> done = new ArrayList<>();
        int added = 0;
        int updated = 0;
        for (int i = 0; i < request.people().size(); i++) {
            PersonRequest p = request.people().get(i);
            PersonResponse stored = matched.get(i);
            if (stored == null) {
                done.add(BuildPerson.add(id, p, people, audit, rollup));
                added++;
                continue;
            }
            // re-read: an earlier line of this paste may have changed what is stored
            PersonResponse now = people.find(id, stored.id()).orElseThrow();
            PersonRequest edit = new PersonRequest(p.user(), now.name(), p.grade(), null, null,
                    p.terms() != null ? p.terms() : (now.terms() == null ? null : String.valueOf(now.terms())),
                    p.contact() != null ? p.contact() : now.contact(), now.tags());
            ApplyPerson.edit(id, now.id(), now, edit, people, sheets, audit, rollup);
            done.add(people.find(id, now.id()).orElseThrow());
            updated++;
        }
        out.set(new ImportedPeople(added, updated, List.copyOf(done)));
    }
}
