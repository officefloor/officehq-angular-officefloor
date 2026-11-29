package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an undo of a transfer before anything is written: a loaded sheet, a signed-in steward who is the
 * one that transferred the person here, on the sheet's today they arrived, and a sheet they came from that
 * is not archived. It goes on as a transfer back to that sheet.
 */
public class ValidateTransferUndo {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TransferUndoRequest request, SettingRepository settings, PersonRepository repository,
            Out<ValidTransfer> body) throws InvalidPersonException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPersonException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidPersonException("Only a steward can undo a transfer.");
        }
        long person;
        try {
            person = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("That person is not on this sheet.");
        }
        PersonRepository.Arrival arrival = repository.arrival(id, person);
        if (arrival == null || arrival.origin().equals(id)) {
            throw new InvalidPersonException("This person did not arrive by transfer.");
        }
        if (!by.equals(arrival.by())) {
            throw new InvalidPersonException("Only the steward who transferred this person here can undo it.");
        }
        if (!arrival.on().equals(repository.today(id))) {
            throw new InvalidPersonException("A transfer can only be undone on the day the person arrived.");
        }
        if (settings.isArchived(arrival.origin())) {
            throw new InvalidPersonException("Sheet " + arrival.origin() + " is archived: no one can be transferred to it.");
        }
        body.set(new ValidTransfer(id, by, arrival.origin()));
    }
}
