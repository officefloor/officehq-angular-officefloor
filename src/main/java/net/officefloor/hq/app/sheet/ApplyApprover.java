package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Sets the approver of a person of the sheet (a user name, trimmed; blank clears it), replacing any they had, and
 * publishes the sheet. Writes APPROVER_SET.
 */
public class ApplyApprover {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody ApproverRequest request, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user,
            SheetAudit audit, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (repository.today(id) == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        String approver = request == null || request.user() == null ? "" : request.user().trim();
        if (approver.contains(" ") || approver.length() > 200) {
            throw new InvalidPersonException("Enter an approver as a single user name");
        }
        repository.lockPerson(id, pid);
        repository.setApprover(id, pid, approver.isEmpty() ? null : approver);
        audit.approverSet(id, user, repository.personName(id, pid), approver);
        sheet.set(repository.find(id));
    }
}
