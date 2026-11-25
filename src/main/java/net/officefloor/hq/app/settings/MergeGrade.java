package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonConflictException;
import net.officefloor.hq.app.person.PersonInput;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/grades/merge: a steward merges one grade into another. Every person whose grade in force on
 * the sheet's today is the merged grade is given the other from the sheet's today, in list order,
 * each exactly as the person form would edit them (PERSON_EDITED and the rollup lines); then, the merge being
 * retroactive, every grade record of theirs on the merged grade, whatever its date, becomes the other. The same grade twice, an unknown grade, or a user
 * who is not a steward is refused, writing nothing. Writes GRADE_MERGED first, and after the people's lines the
 * rollup lines of the merge as a whole.
 */
public class MergeGrade {
    public void merge(@PathVariable("sheetId") String sheetId, @RequestBody GradeMergeRequest request,
            SheetStore sheets, SettingsStore settings, GradeStore grades, PersonStore people, Audit audit, Rollup rollup,
            ObjectResponse<GradeMerged> response) throws InvalidSettingException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String into = request == null || request.into() == null ? "" : request.into().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSettingException("Sign in first.");
        if (settings.archived(sheet)) throw new InvalidSettingException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidSettingException("Load the sheet first.");
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidSettingException("Only a steward can merge grades.");
        if (!grades.exists(sheet, from) || !grades.exists(sheet, into))
            throw new InvalidSettingException("Choose two of the sheet's grades.");
        if (from.equals(into)) throw new InvalidSettingException("Choose two different grades to merge.");

        List<Person> moving = new ArrayList<>();
        for (Person p : people.list(sheet)) if (from.equals(p.grade())) moving.add(p);
        try {
            // Check every edit before anything is written.
            for (Person p : moving) people.checkGrade(sheet, p, input(p, into, user));
            Rollup.Snapshot beforeMerge = rollup.snapshot(sheet);
            audit.change("GRADE_MERGED", sheet, user, "from=" + from, "into=" + into);
            List<Person> changed = new ArrayList<>();
            for (Person p : moving) {
                Rollup.Snapshot before = rollup.snapshot(sheet);
                Person saved = people.update(sheet, p.id(), p.version(), input(p, into, user), today);
                if (saved == null) continue;
                audit.change("PERSON_EDITED", sheet, user, "name=" + saved.name(), "grade=" + saved.grade());
                rollup.audit(sheet, user, before);
                changed.add(saved);
            }
            // the merge is retroactive: every grade record of a moved person on the merged grade
            // becomes the other, so all their claims, whatever their date, use the other grade
            for (Person p : changed) people.regradeAll(sheet, p.id(), from, into, user);
            // then the figures the merge as a whole moved
            rollup.audit(sheet, user, beforeMerge);
            response.send(new GradeMerged(changed.size(), changed));
        } catch (InvalidPersonException | PersonConflictException e) {
            throw new InvalidSettingException(e.getMessage() == null ? "Could not merge the grade." : e.getMessage());
        }
    }

    private static PersonInput input(Person p, String grade, String user) throws InvalidPersonException {
        return PersonInput.of(new PersonRequest(p.name(), grade, user, p.version(), null,
                p.terms() == null ? null : String.valueOf(p.terms()), p.contact(), PersonInput.stored(p.tags())));
    }
}
