package net.officefloor.hq.app.note;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.history.AsOfView;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the sheet's notes, newest first (none for a sheet never used); at the screen's as-of date, only
 * those added while the sheet's today was on or before it.
 */
public class RespondWithNotes {
    public void respond(@PathVariable("sheetId") String sheetId, HttpServletRequest request, NoteRepository repository,
            ObjectResponse<List<NoteResponse>> response) {
        LocalDate asOf = AsOfView.of(request);
        response.send(repository.list(sheetId.trim(), asOf).stream().map(NoteResponse::from).toList());
    }
}
