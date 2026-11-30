package net.officefloor.hq.app.grade;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonChecks;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a merge of a grade before anything is written: a signed-in steward on a loaded sheet that is
 * not archived, two different grades of A, B or C, and every edit it makes allowed by the person form's
 * rules. Publishes the edits for everyone whose grade in force on the sheet's today is the merged grade,
 * in list order.
 */
public class ValidateGradeMerge {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GradeMergeRequest request,
            SettingRepository settings, GradeRepository grades, PersonRepository people, Out<ValidGradeMerge> merge)
            throws InvalidGradeException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String into = request == null || request.into() == null ? "" : request.into().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidGradeException("Sign in first.");
        }
        if (id.isEmpty() || !grades.sheetExists(id)) {
            throw new InvalidGradeException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidGradeException::new);
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidGradeException("Only a steward can merge a grade.");
        }
        if (!GradeRepository.GRADES.contains(from) || !GradeRepository.GRADES.contains(into)) {
            throw new InvalidGradeException("Choose grades of A, B or C.");
        }
        if (from.equals(into)) {
            throw new InvalidGradeException("Choose two different grades to merge.");
        }
        List<ValidGradeMerge.Edit> edits = new ArrayList<>();
        try {
            for (Person person : people.list(id)) {
                if (!from.equals(person.grade())) continue;
                // each change is checked exactly as the person form would check it, from the sheet's today
                PersonRequest checked = PersonChecks.check(id, new PersonRequest(by, person.name(), into,
                        person.version(), "", person.terms() == null ? "" : person.terms().toString(),
                        person.contact()), people);
                PersonChecks.refuseRetired(id, checked, person.grade(), people);
                edits.add(new ValidGradeMerge.Edit(person, checked));
            }
        } catch (InvalidPersonException ex) {
            throw new InvalidGradeException(ex.getMessage());
        }
        merge.set(new ValidGradeMerge(by, id, from, into, edits));
    }
}
