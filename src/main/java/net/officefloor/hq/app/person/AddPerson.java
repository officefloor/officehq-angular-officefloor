package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;

/** Adds the validated person to the end of the sheet's list; a name or contact already in use is refused. */
public class AddPerson {
    public void add(@PathVariable("sheetId") String sheetId, @Val PersonRequest request,
            PersonRepository repository, Out<Person> person) throws InvalidPersonException {
        String id = sheetId.trim();
        repository.lockTree(id); // names and aliases are checked one change after the other
        if (repository.takenInTree(id, request.name(), null)) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
        String contact = request.contact().isEmpty() ? null : request.contact();
        if (repository.contactTaken(id, contact, null)) {
            throw new InvalidPersonException(PersonNames.CONTACT_TAKEN);
        }
        Integer terms = request.terms().isEmpty() ? null : Integer.valueOf(request.terms());
        boolean dated = request.termsFrom() != null && !request.termsFrom().isEmpty();
        try {
            // terms with a from-date are recorded from that date; without one, from the beginning of time
            Person added = repository.insert(id, request.name(), request.grade(), dated ? null : terms, contact,
                    request.tags() == null || request.tags().isEmpty() ? null : request.tags(), request.user());
            if (dated) {
                repository.recordTerms(id, added.id(), terms, java.time.LocalDate.parse(request.termsFrom()), request.user());
                added = repository.find(id, added.id()).orElse(added);
            }
            person.set(added);
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
    }
}
