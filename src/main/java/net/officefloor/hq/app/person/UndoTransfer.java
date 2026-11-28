package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * On the sheet a transfer brought a person to, a steward undoes it on the same sheet-today they arrived:
 * the person is transferred back to the sheet they came from by exactly the transfer rules and lines
 * ({@link TransferPerson#run}), then this sheet audits PERSON_TRANSFER_UNDONE and its figures. Refused (nothing
 * written) on any later day, for anyone but a steward, or for a person who did not arrive by transfer.
 * Responds with the person as they arrived back.
 */
public class UndoTransfer {
    public void undo(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TransferUndoRequest request, SheetRepository sheets, PersonRepository people,
            ClaimRepository claims, PeriodRepository periods, Audit audit, Rollup rollup,
            SettingRepository settings, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        java.time.LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can undo a transfer.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        PersonRepository.Arrival arrival = people.arrival(id, pid);
        if (arrival == null)
            throw new InvalidSheetException(person.name() + " did not arrive by transfer.");
        if (!arrival.on().equals(today))
            throw new InvalidSheetException("The transfer of " + person.name()
                    + " can only be undone on the day they arrived (" + arrival.on() + ").");
        Rollup.Snapshot before = rollup.snapshot(id);
        PersonResponse back = TransferPerson.run(id, by, personId, arrival.fromSheet(), sheets, people, claims, periods,
                audit, rollup, settings);
        audit.record("PERSON_TRANSFER_UNDONE sheet=" + id + " by=" + by + " name=" + person.name() + " to="
                + arrival.fromSheet());
        rollup.report(id, by, before);
        response.send(back);
    }
}
