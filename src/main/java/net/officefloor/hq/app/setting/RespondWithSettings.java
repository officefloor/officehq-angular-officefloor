package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.history.AsOfView;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the sheet's settings: its clerk limit and the roles it assigns; at the screen's as-of date, as
 * they stood at the end of it, each figure the one in force on that date.
 */
public class RespondWithSettings {
    public void respond(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            SettingsRepository repository, SheetHistory history, net.officefloor.hq.app.sheet.SheetRepository sheets, ObjectResponse<SettingsResponse> response) {
        String sheet = sheetId.trim();
        LocalDate asOf = AsOfView.of(request);
        response.send((asOf != null
                ? SettingsResponse.of(history.asOfOrEmpty(sheet, asOf), asOf, repository.grades(sheet))
                        .withFiscalStartMonth(repository.fiscalStartMonth(sheet)) // not dated: the sheet's own
                        .withProofKinds(String.join(",", repository.proofKinds(sheet)))
                        .withDefaultGrade(repository.defaultGrade(sheet))
                        .withScoreThresholds(repository.scoreMid(sheet), repository.scoreHigh(sheet))
                        .withScoreLog(repository.scoreLog(sheet))
                        .withMaxOpen(repository.maxOpen(sheet))
                : SettingsResponse.of(sheet, repository)).withParent(sheets.parent(sheet)));
    }
}
