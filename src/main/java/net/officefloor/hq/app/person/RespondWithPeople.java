package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's people in the order they were added, each watched or not by the signed-in user. */
public class RespondWithPeople {
    public void respond(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            PersonRepository repository, WatchRepository watches, ObjectResponse<List<PersonResponse>> response) {
        String sheet = sheetId.trim();
        Set<Long> watched = watches.watchedBy(sheet, AuditLine.user(request));
        response.send(repository.list(sheet).stream().map(p -> PersonResponse.from(p, watched.contains(p.id()))).toList());
    }
}
