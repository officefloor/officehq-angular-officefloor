package net.officefloor.hq.app.grade;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

public class LoadGrades {
    public void load(@PathVariable("sheetId") String sheetId, GradeRepository grades, Out<GradesResponse> out) {
        out.set(grades.list(sheetId.trim()));
    }
}
