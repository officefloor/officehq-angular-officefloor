package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Merges a person of the sheet into another (a steward only; not into themselves, and neither of them retired) and
 * publishes the sheet. The merged person's claims move to the other (numbers and dates kept, listed after the other's
 * in the order they were added, each keeping any figure a statement bound); their name and aliases become aliases of
 * the other; their patrons are added to the other's and anyone naming them as patron names the other instead (never
 * themselves, no repeats); their pool memberships move to the other (shares added where the other is a member). Their
 * statements are added to the other's count, the other's last statement staying theirs (or, having none, becoming
 * the merged person's). Their holds, watchers and contact are dropped and they leave the sheet. The merge is recorded so it can be undone
 * (see {@link ApplyMergeUndo}).
 */
public class ApplyMerge {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidMerge merge, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, PersonMergeRepository merges, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (repository.today(id) == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidPersonException("Only a steward may merge people");
        }
        long into = merge.intoId();
        if (!repository.personExists(id, into)) {
            throw new InvalidPersonException("No such person on this sheet to merge into");
        }
        if (into == pid) {
            throw new InvalidPersonException("A person cannot be merged into themselves");
        }
        if (repository.retiredFrom(id, pid) != null || repository.retiredFrom(id, into) != null) {
            throw new InvalidPersonException("A retired person cannot be merged, nor merged into");
        }
        Sheet before = repository.find(id);
        String fromName = repository.personName(id, pid);
        String intoName = repository.personName(id, into);
        merges.record(id, pid, into, by, repository.today(id), fromName, !repository.aliasInUse(id, fromName));
        repository.mergePerson(id, pid, into);
        audit.personMerged(id, user, fromName, intoName);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
