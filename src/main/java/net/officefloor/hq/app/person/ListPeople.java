package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the people on the sheet, in the order they were added (as they stood on the as-of date, when given). */
public class ListPeople {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            PersonRepository repository, net.officefloor.hq.app.Rollup rollup, ObjectResponse<List<PersonResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        java.util.Set<Long> clashing = repository.clashing(id);
        java.util.Map<Long, String> origins = repository.origins(id);
        java.util.Map<Long, List<String>> snapshots = rollup.snapshots(id, date);
        java.util.Map<Long, List<String>> statements = repository.statementLines(id, date);
        java.util.Map<Long, PersonFlag> flags = repository.flags(id, date);
        java.util.Map<Long, String> approvers = repository.approvers(id, date);
        response.send((date == null ? repository.list(id) : repository.listAsOf(id, date)).stream()
                .map(p -> PersonResponse.from(p, clashing.contains(p.id()), origins.getOrDefault(p.id(), ""),
                        snapshots.getOrDefault(p.id(), List.of()), statements.getOrDefault(p.id(), List.of())).withFlag(flags.get(p.id())).withApprover(approvers.get(p.id()))).toList());
    }
}
