package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Merge a person into another (a steward only; not into themselves, and neither of them retired). The merged
 * person's claims move to the other (numbers and dates kept, listed after the other's claims in the order they were
 * added, each keeping any figure a statement bound); their name and aliases become aliases of the other; their patrons
 * are added to the other's and anyone naming them names the other instead (never themselves, no repeats); their pool
 * memberships move to the other (shares added where the other is already a member). Their statements join the other's
 * (the count becomes the other's plus theirs; the other's last statement stays, or, having none, becomes theirs). Their
 * holds, watchers and contact are dropped and they leave the sheet. PERSON_MERGED is written, then the rollup of the figures that moved.
 */
public class MergePerson {
    public void merge(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val MergeRequest request, SheetRepository sheets, PersonRepository people, SettingsRepository settings,
            Audit audit, Rollup rollup, net.officefloor.hq.app.plan.PlanRepository plans, Out<PersonResponse> merged)
            throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, request.user()))) {
            throw new InvalidPersonException("Only a steward can merge people.");
        }
        long intoId = request.intoId();
        if (intoId == pid) {
            throw new InvalidPersonException("A person cannot be merged into themselves.");
        }
        // lock in id order so two merges of the same pair cannot deadlock
        long first = Math.min(pid, intoId);
        long second = Math.max(pid, intoId);
        boolean firstThere = people.lock(id, first);
        boolean secondThere = people.lock(id, second);
        if (!(pid == first ? firstThere : secondThere)) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!(intoId == first ? firstThere : secondThere)) {
            throw new InvalidPersonException("That person is not on this sheet.");
        }
        PersonResponse from = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        PersonResponse into = people.find(id, intoId)
                .orElseThrow(() -> new InvalidPersonException("That person is not on this sheet."));
        if (from.retiredFrom() != null) {
            throw new InvalidPersonException(from.name() + " is retired and cannot be merged.");
        }
        if (into.retiredFrom() != null) {
            throw new InvalidPersonException(into.name() + " is retired and cannot be merged into.");
        }
        Rollup.Snapshot before = rollup.take(id);
        people.merge(id, pid, intoId, request.user());
        plans.movePerson(id, pid, intoId);
        audit.change("PERSON_MERGED", id, request.user(), "from=" + from.name(), "into=" + into.name());
        rollup.record(id, request.user(), before);
        merged.set(people.find(id, intoId).orElseThrow());
    }
}
