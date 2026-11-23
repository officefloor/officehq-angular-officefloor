package net.officefloor.hq.app.setting;

import java.util.List;
import java.util.Set;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's grades, in order, each with whether it is retired. */
public class ListGrades {
    public void list(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ObjectResponse<List<GradeResponse>> response) {
        response.send(grades(repository, sheetId == null ? "" : sheetId.trim()));
    }

    static List<GradeResponse> grades(SettingsRepository repository, String sheetId) {
        Set<String> retired = repository.retiredGrades(sheetId);
        return repository.grades(sheetId).stream().map(g -> new GradeResponse(g, retired.contains(g))).toList();
    }
}
