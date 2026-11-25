package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/people/bulk-grade: give the selected people a grade from a date together, by the signed-in
 * user. They are taken in list order (the order they were added), each exactly as the person form would edit them —
 * keeping their name and terms — with the same PERSON_EDITED and rollup audit lines. A viewer changes no one (0).
 */
public class BulkGradePeople {
    public void grade(@PathVariable("sheetId") String sheetId, @RequestBody BulkGradeRequest request, SheetStore sheets,
            PersonStore store, SettingsStore roles, Audit audit, Rollup rollup, ObjectResponse<BulkGraded> response)
            throws InvalidPersonException, PersonConflictException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        Set<Long> selected = new HashSet<>();
        if (request.personIds() != null) for (Long id : request.personIds()) if (id != null) selected.add(id);
        if (selected.isEmpty()) throw new InvalidPersonException("Select the people to grade.");
        // A viewer may change no one: every selected person is skipped and nothing is written.
        if (roles.viewer(sheet, user)) {
            response.send(new BulkGraded(0, List.of()));
            return;
        }
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        java.time.LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        // Validate the grade and from-date once, before anything is written.
        PersonInput.of(new PersonRequest("x", request.grade(), user, null, request.gradeFrom(), null, null, null));
        List<Person> ordered = new ArrayList<>();
        for (Person p : store.list(sheet)) if (selected.contains(p.id())) ordered.add(p);
        if (ordered.size() != selected.size()) throw new InvalidPersonException("No such person on this sheet.");
        for (Person p : ordered)
            store.checkGrade(sheet, p, PersonInput.of(new PersonRequest(p.name(), request.grade(), user, null,
                    request.gradeFrom(), null, null, null)));
        List<Person> changed = new ArrayList<>();
        for (Person p : ordered) {
            PersonInput in = PersonInput.of(new PersonRequest(p.name(), request.grade(), user, p.version(),
                    request.gradeFrom(), p.terms() == null ? null : String.valueOf(p.terms()), p.contact(),
                    PersonInput.stored(p.tags())));
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person saved = store.update(sheet, p.id(), p.version(), in, today);
            if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
            audit.change("PERSON_EDITED", sheet, user, "name=" + saved.name(), "grade=" + saved.grade());
            rollup.audit(sheet, user, before);
            changed.add(saved);
        }
        response.send(new BulkGraded(changed.size(), changed));
    }
}
