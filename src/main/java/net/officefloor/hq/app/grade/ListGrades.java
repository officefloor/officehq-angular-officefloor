package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's grades, each with whether it is retired. */
public class ListGrades {
    public void list(@PathVariable("sheetId") String sheetId, GradeRepository repository,
            ObjectResponse<List<GradeResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim()));
    }
}
