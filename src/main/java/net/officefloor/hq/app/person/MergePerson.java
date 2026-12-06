package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward merges the person into another on the sheet: the person's claims move to the other (numbers and dates
 * kept, listed after the other's in the order they were added, each keeping any figure a statement bound), their
 * name and aliases become the other's aliases, their patrons are added to the other's and anyone naming them as
 * patron names the other instead, and their pool memberships move to the other (shares added when already a
 * member); their statement count is added to the other's, whose last statement stays theirs (or, having
 * none, becomes the person's); their holds, watchers and contact are dropped and they leave the sheet. Refused, changing
 * nothing, for a user who is not a steward, the person themselves, someone not on the sheet, or either retired. The merge is kept so its
 * steward can undo it on the same sheet-today ({@link UndoPersonMerge}).
 */
public class MergePerson {
    public PersonMerged apply(@Val ValidMerge request, @Val Person person, HttpServletRequest http,
            SettingsRepository settings, PersonRepository repository, ClaimRepository claims,
            PersonMergeRepository merges, net.officefloor.hq.app.sheet.SheetRepository sheets)
            throws InvalidPersonException {
        if (!"steward".equals(settings.role(person.sheetId(), AuditLine.user(http)))) {
            throw new InvalidPersonException("Only a steward can merge people.");
        }
        Person into = repository.find(person.sheetId(), request.intoId());
        if (into == null) {
            throw new InvalidPersonException("The person to merge into is not on this sheet.");
        }
        if (into.id() == person.id()) {
            throw new InvalidPersonException("A person cannot be merged into themselves.");
        }
        if (person.retired()) {
            throw new InvalidPersonException(person.name() + " is retired and cannot be merged.");
        }
        if (into.retired()) {
            throw new InvalidPersonException(into.name() + " is retired; nobody can be merged into them.");
        }
        repository.lock(Math.min(person.id(), into.id()));
        repository.lock(Math.max(person.id(), into.id()));
        long kept = merges.keep(person, into, AuditLine.user(http), sheets.today(person.sheetId()));
        claims.moveAll(person.sheetId(), person.id(), into.id());
        repository.merge(person, into);
        merges.noteNameAlias(kept, person.sheetId(), into.id(), person.name());
        return new PersonMerged(person, repository.find(person.sheetId(), into.id()));
    }
}
