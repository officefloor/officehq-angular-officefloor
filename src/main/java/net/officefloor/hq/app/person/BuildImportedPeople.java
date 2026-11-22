package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Upsert the imported people. A line whose name matches a person on the sheet (by name or alias, as
 * names are compared) updates that person as the person form would: their grade from the sheet's
 * today, and their terms and contact when the line gives them. Every other line adds a person. Every
 * line is checked first, so one refused line changes nothing; then each is applied in paste order.
 */
public class BuildImportedPeople {
    public void build(@Val ImportPeopleChange change, PersonRepository repository, NameTree tree, SheetRepository sheets,
            Audit audit, Rollup rollup, Out<ImportPeopleResponse> out) throws InvalidPersonException, PersonConflictException {
        List<Person> matches = new ArrayList<>();
        Set<Long> matched = new HashSet<>();
        int number = 0;
        for (PersonChange p : change.people()) {
            number++;
            Optional<Person> existing = repository.findByNameOrAlias(p.sheetId(), p.name());
            try {
                if (existing.isPresent()) {
                    Person current = existing.get();
                    if (!matched.add(current.id())) {
                        throw new InvalidPersonException("the person " + current.name() + " is given twice in the paste");
                    }
                    if (repository.contactTaken(p.sheetId(), p.contact(), current.id())) {
                        throw new InvalidPersonException("The contact " + p.contact() + " is already on this sheet");
                    }
                } else {
                    BuildPerson.checkFree(p, repository, tree);
                }
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException("Line " + number + ": " + e.getMessage());
            }
            matches.add(existing.orElse(null));
        }
        int added = 0;
        int updated = 0;
        for (int i = 0; i < change.people().size(); i++) {
            PersonChange p = change.people().get(i);
            Person current = matches.get(i);
            if (current == null) {
                BuildPerson.add(p, repository, audit, rollup);
                added++;
            } else {
                PersonChange edit = new PersonChange(p.sheetId(), p.user(), current.name(), p.grade(), null, null,
                        p.terms() != null ? p.terms() : current.terms(),
                        p.contact() != null ? p.contact() : current.contact());
                ApplyPerson.edit(edit, current.id(), current, repository, sheets, audit, rollup);
                updated++;
            }
        }
        out.set(new ImportPeopleResponse(added, updated));
    }
}
