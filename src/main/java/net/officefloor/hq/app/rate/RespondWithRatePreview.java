package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.GradeFrom;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Dues;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Works out, without saving anything, how many OPEN and PENDING claims of people on the grade (the
 * grade in force on the claim's date) would show a different due were the candidate rate the grade's
 * rate on every date, and the sum of new due minus current due.
 */
public class RespondWithRatePreview {
    public void respond(@PathVariable("sheetId") String sheetId, @Val ValidRatePreview preview,
            SheetRepository sheets, PersonRepository people, ClaimRepository claims, RateRepository rates,
            SettingsRepository settings, ObjectResponse<RatePreviewResponse> response) {
        String id = sheetId.trim();
        List<RateResponse> current = rates.effective(id);
        List<RateResponse> candidate = new ArrayList<>();
        for (RateResponse r : current) {
            if (r.depth() > 0 || !r.grade().equals(preview.grade())) {
                candidate.add(r);
            }
        }
        candidate.add(new RateResponse(preview.grade(), preview.rate().toPlainString(), null, null, null));
        var floors = settings.floors(id);
        var late = settings.late(id, sheets.today(id).orElse(null));
        var numbered = claims.numberDates(id);
        Dues now = new Dues(current, floors, late, numbered);
        Dues then = new Dues(candidate, floors, late, numbered);
        int count = 0;
        BigDecimal diff = BigDecimal.ZERO.setScale(2);
        List<ClaimResponse> all = claims.list(id);
        for (PersonResponse p : people.list(id)) {
            for (ClaimResponse c : all) {
                if (c.personId() != p.id() || !Dues.open(c)
                        || !preview.grade().equals(GradeFrom.on(p.grades(), c.date()))) {
                    continue;
                }
                BigDecimal was = now.due(c, p.grades());
                BigDecimal will = then.due(c, p.grades());
                if (Objects.equals(was, will) || (was != null && will != null && was.compareTo(will) == 0)) {
                    continue;
                }
                count++;
                diff = diff.add(will == null ? BigDecimal.ZERO : will).subtract(was == null ? BigDecimal.ZERO : was);
            }
        }
        response.send(new RatePreviewResponse(count, diff.setScale(2).toPlainString()));
    }
}
