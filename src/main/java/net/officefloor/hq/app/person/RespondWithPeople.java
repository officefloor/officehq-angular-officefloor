package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.history.AsOfView;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.hq.app.history.SheetSnapshot;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the sheet's people in the order they were added, each watched or not by the signed-in user; at
 * the screen's as-of date, as they stood at the end of it.
 */
public class RespondWithPeople {
    public void respond(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            PersonRepository repository, WatchRepository watches, SheetHistory history,
            ObjectResponse<List<PersonResponse>> response) {
        String sheet = sheetId.trim();
        String user = AuditLine.user(request);
        LocalDate asOf = AsOfView.of(request);
        if (asOf != null) {
            SheetSnapshot then = history.asOfOrEmpty(sheet, asOf);
            Set<Long> watched = then.watchedBy(user);
            response.send(then.people().stream().map(p -> PersonResponse.from(p, watched.contains(p.id()))).toList());
            return;
        }
        Set<Long> watched = watches.watchedBy(sheet, user);
        response.send(repository.list(sheet).stream().map(p -> PersonResponse.from(p, watched.contains(p.id()))).toList());
    }
}
