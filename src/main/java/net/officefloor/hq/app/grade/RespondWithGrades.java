package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with every grade, in order, and whether it is retired on the sheet. */
public class RespondWithGrades {
    public void respond(@PathVariable("sheetId") String sheetId, GradeRepository grades,
            ObjectResponse<List<GradeResponse>> response) {
        List<String> retired = grades.retired(sheetId.trim());
        response.send(ValidateGradeRetire.GRADES.stream().map(g -> new GradeResponse(g, retired.contains(g))).toList());
    }
}
