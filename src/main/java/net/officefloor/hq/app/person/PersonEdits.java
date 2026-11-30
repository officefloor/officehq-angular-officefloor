package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;

/** Makes a checked edit of a person exactly as the person form would, for actions that edit several people. */
public final class PersonEdits {
    private PersonEdits() {
    }

    /** Saves the edit, then records its PERSON_EDITED line and the figures it moved; the person as stored now. */
    public static PersonResponse edit(PersonRequest edit, Person person, PersonRepository repository, Audit audit,
            Rollup rollup) throws InvalidPersonException, PersonConflictException {
        PersonResponse[] edited = new PersonResponse[1];
        TermsChanged[] terms = new TermsChanged[1];
        new ApplyPerson().apply(edit, person, repository, value -> edited[0] = value, value -> terms[0] = value);
        new RecordPersonEdited().record(edit, person, edited[0], terms[0], audit, rollup);
        return edited[0];
    }
}
