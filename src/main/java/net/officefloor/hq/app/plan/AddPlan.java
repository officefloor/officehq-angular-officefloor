package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Add a plan to a person; an end before the start, or a sheet that is not a descendant, is refused. Audited as PLAN_ADDED. */
public class AddPlan {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidPlan request, SheetRepository sheets, PersonRepository people, PlanRepository plans, Audit audit, SettingsRepository settings,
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
        if (request.sheet() != null && !descendants(id, settings).contains(request.sheet())) {
            throw new InvalidPlanException("The sheet " + request.sheet() + " is not a descendant of this sheet.");
        }
        PlanResponse added = plans.add(id, pid, request.amount(), start, request.every(), request.day(), request.end(),
                request.sheet());
        List<String> fields = new ArrayList<>(List.of("name=" + name, "amount=" + added.amount(),
                "start=" + added.start(), added.day() != null ? "day=" + added.day() : "every=" + added.every(),
                "end=" + added.end()));
        if (added.sheet() != null) {
            fields.add("sheet=" + added.sheet());
        }
        audit.change("PLAN_ADDED", id, request.user(), fields.toArray(String[]::new));
        plan.set(added);
    }

    /** Every descendant of the sheet (its children, their children and so on), the sheet itself left out. */
    static Set<String> descendants(String id, SettingsRepository settings) {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>(List.of(id));
        while (!queue.isEmpty()) {
            for (String child : settings.children(queue.poll())) {
                if (!child.equals(id) && seen.add(child)) {
                    queue.add(child);
                }
            }
        }
        return seen;
    }
}
