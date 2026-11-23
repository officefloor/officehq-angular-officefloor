package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A steward merges a person into another: the merged person's claims, name and aliases, patrons, patron namings and
 * pool memberships, crew lead and crew memberships move to the other (the claims keep the figure a statement bound them to; the other's statement count
 * becomes their own plus the merged person's, their last statement staying theirs or, having none, becoming the merged
 * person's), and the merged person leaves the sheet (their holds, watchers and contact are dropped). Refused for anyone but a steward, for the person themselves, and when either is retired.
 */
public class ApplyMerge {
    public void apply(@PathVariable("personId") String personId, @Val MergeChange change, PersonRepository people,
            SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup, Out<Person> personOut)
            throws PersonNotFoundException, InvalidPersonException {
        String sheetId = change.sheetId();
        long id = parse(personId);
        if (id < 0) throw new PersonNotFoundException(personId);
        Person from = people.find(sheetId, id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (settings.roleOf(sheetId, change.user()) != Role.STEWARD) {
            throw new InvalidPersonException("Only a steward may merge people");
        }
        long intoId = parse(change.intoId());
        Person into = intoId < 0 ? null : people.find(sheetId, intoId).orElse(null);
        if (into == null) {
            throw new InvalidPersonException("Choose a person on this sheet to merge into");
        }
        if (into.id() == from.id()) {
            throw new InvalidPersonException(from.name() + " cannot be merged into themselves");
        }
        if (from.retired() || into.retired()) {
            throw new InvalidPersonException("A retired person cannot be merged");
        }
        Rollup.Snapshot before = rollup.snapshot(sheetId);
        people.mergeLogged(sheetId, from, into, change.user(), sheets.find(sheetId).orElseThrow().today());
        audit.record("PERSON_MERGED sheet=" + sheetId + " by=" + change.user()
                + " from=" + from.name() + " into=" + into.name());
        rollup.record(sheetId, change.user(), before);
        personOut.set(people.find(sheetId, into.id()).orElseThrow());
    }

    private static long parse(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
