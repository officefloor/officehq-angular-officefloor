package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a bulk hold before anything is written, by the row hold's rules: a sheet not archived, a
 * signed-in user, a loaded sheet, a from-date as yyyy-mm-dd (blank for the sheet's today), an optional
 * to-date not before it, and at least one selected person, each on the sheet. Publishes the people in
 * list order; none for a viewer, who holds no one.
 */
public class ValidateBulkHold {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkHoldRequest request,
            SettingRepository settings, PersonRepository repository, Out<ValidBulkHold> body)
            throws InvalidPersonException {
        if (settings.isArchived(sheetId)) {
            throw new InvalidPersonException(ViewerGuard.ARCHIVED);
        }
        // A viewer changes no one: as with the other bulk actions, every selected person is refused and none counted.
        boolean viewer = settings.isViewer(sheetId, request == null ? null : request.user());
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        String toText = request == null || request.to() == null ? "" : request.to().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        LocalDate from = fromText.isEmpty() ? repository.today(id) : parse(fromText);
        LocalDate to = toText.isEmpty() ? null : parse(toText);
        if (to != null && to.isBefore(from)) {
            throw new InvalidPersonException("The hold cannot end before it starts.");
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        if (request.personIds() != null) {
            for (Long personId : request.personIds()) {
                if (personId != null) ids.add(personId);
            }
        }
        List<Person> people = new ArrayList<>();
        for (long personId : ids) {
            people.add(repository.find(id, personId)
                    .orElseThrow(() -> new InvalidPersonException("That person is not on this sheet.")));
        }
        if (people.isEmpty()) {
            throw new InvalidPersonException("Select the people to hold.");
        }
        Map<Long, Integer> order = repository.listOrder(id);
        people.sort(Comparator.comparingInt((Person p) -> order.getOrDefault(p.id(), Integer.MAX_VALUE))
                .thenComparingLong(Person::id));
        body.set(new ValidBulkHold(new ValidHold(id, by, from, to), viewer ? List.of() : people));
    }

    private static LocalDate parse(String text) throws InvalidPersonException {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException("Enter the date as yyyy-mm-dd.");
        }
    }
}
