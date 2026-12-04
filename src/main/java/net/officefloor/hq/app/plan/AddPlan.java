package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/people/{personId}/plans: add a plan to a person, audit it and answer with it. */
public class AddPlan {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PlanFields fields, PlanStore store, PersonStore people, ClaimStore claims,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Plan> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Person person = people.find(sheet, id(personId));
        if (person == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        LocalDate start = fields.start() != null ? fields.start() : claims.today(sheet);
        if (fields.end().isBefore(start)) {
            throw new InvalidSheetRequestException("The end date cannot be before the start date.");
        }
        String target = fields.sheet();
        if (target != null && (target.length() > 200 || !store.descendants(sheet).contains(target))) {
            throw new InvalidSheetRequestException("The plan's sheet must be a descendant of this sheet.");
        }
        Plan added = store.add(sheet, person.id(), new PlanFields(fields.amount(), start, fields.every(), fields.day(), fields.end(), target));
        audit.record("PLAN_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name=" + person.name()
                + " amount=" + added.amount() + " start=" + added.start()
                + (added.day() != null ? " day=" + added.day() : " every=" + added.every()) + " end=" + added.end()
                + (added.sheet() != null ? " sheet=" + added.sheet() : ""));
        response.send(added);
    }

    private static long id(String raw) throws InvalidSheetRequestException {
        try {
            return Long.parseLong(raw == null ? "" : raw.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
    }
}
