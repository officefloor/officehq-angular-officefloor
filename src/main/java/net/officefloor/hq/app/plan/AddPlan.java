package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Add a plan to a person; an end before the start is refused. Audited as PLAN_ADDED. */
public class AddPlan {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidPlan request, SheetRepository sheets, PersonRepository people, PlanRepository plans, Audit audit,
            Out<PlanResponse> plan) throws SheetNotFoundException, PersonNotFoundException, InvalidPlanException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        String name = people.name(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        LocalDate start = request.start() == null ? today : request.start();
        if (request.end().isBefore(start)) {
            throw new InvalidPlanException("The plan's end must not be before its start.");
        }
        PlanResponse added = plans.add(id, pid, request.amount(), start, request.every(), request.day(), request.end());
        audit.change("PLAN_ADDED", id, request.user(), "name=" + name, "amount=" + added.amount(),
                "start=" + added.start(), added.day() != null ? "day=" + added.day() : "every=" + added.every(),
                "end=" + added.end());
        plan.set(added);
    }
}
