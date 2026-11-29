package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;

/** Adds the alias to the loaded person: refused when it equals, as names are compared, any name or alias on the sheet. */
public class AddAlias {
    public void add(@Val ValidAlias request, @Val Person person, PersonRepository repository,
            Out<AliasesResponse> response) throws InvalidPersonException {
        repository.lockSheet(request.sheetId());
        if (repository.nameOrAliasTaken(request.sheetId(), request.alias(), null)) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
        try {
            repository.addAlias(request.sheetId(), person.id(), request.alias(), request.user());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
        response.set(new AliasesResponse(person.id(), person.name(), request.alias(),
                repository.aliases(request.sheetId(), person.id())));
    }
}
