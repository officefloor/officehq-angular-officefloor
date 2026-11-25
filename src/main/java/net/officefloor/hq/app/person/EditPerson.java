package net.officefloor.hq.app.person;

import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/people/{personId}: change a person's name and record their grade from a date, refused when the
 *  person was saved by someone else since the editor loaded the version it sends. */
public class EditPerson {
    public void edit(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PersonRequest request, SheetStore sheets, PersonStore store, Audit audit, Rollup rollup, SettingsStore roles, ObjectResponse<Person> response)
            throws InvalidPersonException, PersonConflictException {
        PersonInput in = PersonInput.of(request);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        if (request.version() == null) throw new InvalidPersonException("Open the person's editor first.");
        String sheet = sheetId == null ? "" : sheetId.trim();
        if (roles.viewer(sheet, in.user())) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        java.time.LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person was = store.find(sheet, id);
        Person saved = store.update(sheet, id, request.version(), in, today, true);
        if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
        java.util.List<TermsFrom> had = was == null ? null : was.termsDated();
        java.util.List<String> fields = new java.util.ArrayList<>(
                java.util.List.of("name=" + saved.name(), "grade=" + saved.grade()));
        // terms= when the stored terms changed, or terms were entered other than those the row showed
        boolean termsEntered = was != null && in.termsFrom() == null && !java.util.Objects.equals(in.terms(), was.terms());
        if (!java.util.Objects.equals(had, saved.termsDated()) || termsEntered)
            fields.add("terms=" + (saved.terms() == null ? "" : saved.terms()));
        String hadContact = was == null ? null : was.contact();
        if (!java.util.Objects.equals(hadContact, in.contact()))
            fields.add("contact=" + (in.contact() == null ? "" : in.contact()));
        audit.change("PERSON_EDITED", sheet, in.user(), fields.toArray(String[]::new));
        rollup.audit(sheet, in.user(), before);
        response.send(saved);
    }
}
