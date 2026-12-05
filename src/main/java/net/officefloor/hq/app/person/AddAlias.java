package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/**
 * Gives the person the alias: refused when it equals, as names are compared, any name or alias on the sheet.
 */
public class AddAlias {
    public AliasAdded apply(@Val ValidAlias request, @Val Person person, PersonRepository repository)
            throws InvalidPersonException {
        repository.lock(person.id());
        if (!repository.addAlias(person.sheetId(), person.id(), request.alias())) {
            throw new InvalidPersonException("The name \"" + request.alias() + "\" is already in use on this sheet.");
        }
        return new AliasAdded(repository.find(person.sheetId(), person.id()), request.alias());
    }
}
