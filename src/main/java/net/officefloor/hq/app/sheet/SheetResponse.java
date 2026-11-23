package net.officefloor.hq.app.sheet;

import java.util.List;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;

public record SheetResponse(String id, String today, List<PersonResponse> people) {

    public static SheetResponse from(Sheet sheet, List<Person> people) {
        return new SheetResponse(sheet.getId(), sheet.getToday().toString(),
                people.stream().map(PersonResponse::from).toList());
    }
}
