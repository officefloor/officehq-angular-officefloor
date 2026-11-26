package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;

/** Adds the validated person to the sheet (creating the sheet when never loaded) and publishes the sheet. */
public class BuildPerson {
    public void build(@PathVariable("sheetId") String sheetId, @Val PersonRequest person, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        Sheet before = repository.find(id);
        if (repository.nameInUse(id, person.name(), null)) {
            throw new InvalidPersonException("That name is already in use on this sheet");
        }
        if (repository.nameInTree(id, person.name(), null)) {
            throw new InvalidPersonException("That name or alias is already in use on a sheet of this sheet's tree");
        }
        repository.checkGradeNotRetired(id, person.grade(), "");
        String contact = person.contact().isEmpty() ? null : person.contact();
        if (contact != null && repository.contactInUse(id, contact, null)) {
            throw new InvalidPersonException("That contact is already in use on this sheet");
        }
        try {
            repository.addPerson(id, person.name(), person.grade(), PersonTerms.of(person.terms()), contact);
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(repository.contactInUse(id, contact, null)
                    ? "That contact is already in use on this sheet" : "That name is already in use on this sheet");
        }
        Long added = repository.personIdByName(id, person.name());
        if (added != null) {
            repository.setPersonTags(id, added, tagList(person.tags()));
        }
        audit.personAdded(id, user, person.name(), person.grade(), PersonTerms.of(person.terms()), contact);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }

    /** The normalised tags (comma joined; blank for none) as a list. */
    static java.util.List<String> tagList(String tags) {
        return tags == null || tags.isEmpty() ? java.util.List.of() : java.util.List.of(tags.split(","));
    }
}
