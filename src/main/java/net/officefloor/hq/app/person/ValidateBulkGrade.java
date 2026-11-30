package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a bulk grade before anything is written, by the person form's rules: a loaded sheet, a
 * signed-in user, a sheet not archived, a grade of A, B or C, a well-formed from-date, and at least one
 * selected person, each on the sheet. Publishes the people in list order; none for a viewer, who
 * grades no one.
 */
public class ValidateBulkGrade {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkGradeRequest request,
            SettingRepository settings, PersonRepository repository, Out<ValidBulkGrade> body)
            throws InvalidPersonException {
        if (settings.isArchived(sheetId)) {
            throw new InvalidPersonException(ViewerGuard.ARCHIVED);
        }
        // A viewer changes no one: as with the other bulk actions, every selected person is refused and none counted.
        boolean viewer = settings.isViewer(sheetId, request == null ? null : request.user());
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        if (request != null && request.personIds() != null) {
            for (Long id : request.personIds()) {
                if (id != null) ids.add(id);
            }
        }
        String id = sheetId == null ? "" : sheetId.trim();
        List<Person> people = new ArrayList<>();
        PersonRequest checked = null;
        for (long personId : ids) {
            Person person = repository.find(id, personId)
                    .orElseThrow(() -> new InvalidPersonException("That person is not on this sheet."));
            // each change is checked exactly as the person form would check it
            checked = PersonChecks.check(id, new PersonRequest(request.user(), person.name(), request.grade(),
                    person.version(), request.from(), person.terms() == null ? "" : person.terms().toString(),
                    person.contact()),
                    repository);
            PersonChecks.refuseRetired(id, checked, person.grade(), repository);
            people.add(person);
        }
        if (people.isEmpty()) {
            // still give the sign-in and sheet refusals first
            PersonChecks.check(id, new PersonRequest(request == null ? null : request.user(), "x",
                    request == null ? null : request.grade(), null, request == null ? null : request.from(), "", null),
                    repository);
            throw new InvalidPersonException("Select the people to grade.");
        }
        java.util.Map<Long, Integer> order = repository.listOrder(id);
        people.sort(Comparator.comparingInt((Person p) -> order.getOrDefault(p.id(), Integer.MAX_VALUE))
                .thenComparingLong(Person::id));
        body.set(new ValidBulkGrade(id, checked.user(), checked.grade(), checked.gradeFrom(), viewer ? List.of() : people));
    }
}
