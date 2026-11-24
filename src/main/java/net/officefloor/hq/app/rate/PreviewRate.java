package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Work out the preview: for each OPEN or PENDING claim not bound by a statement whose person is on
 *  the grade on the claim's date, its due as shown now against its due were the candidate percent
 *  the grade's rate on every date. Reads only: a sheet never loaded previews nothing. */
public class PreviewRate {

    public void preview(@PathVariable("sheetId") String sheetId, @Val RatePreviewInput input, SheetRepository sheets,
            PersonRepository people, ClaimRepository claims, RateRepository rates,
            net.officefloor.hq.app.history.SheetHistories histories, jakarta.servlet.http.HttpServletRequest http,
            ObjectResponse<RatePreviewResponse> response) {
        String id = sheetId.trim();
        Sheet sheet = sheets.findById(id).orElse(null);
        int count = 0;
        BigDecimal diff = BigDecimal.ZERO;
        if (sheet != null) {
            java.time.LocalDate previewDate = net.officefloor.hq.app.sheet.PreviewDate.of(http);
            List<Person> persons = people.findBySheetIdOrderByPositionAscIdAsc(id);
            List<Rate> sheetRates = rates.findInForce(id);
            List<Claim> listed = claims.findBySheetIdOrderByListedDescIdDesc(id);
            if (previewDate != null) {
                // the user's preview: the current records as if the sheet's today were that date
                net.officefloor.hq.app.history.SheetState state = histories.preview(sheet, previewDate);
                sheet = state.sheet;
                persons = state.people;
                sheetRates = state.rates;
                listed = state.claims;
            }
            Map<Long, Person> byId = persons.stream()
                    .collect(Collectors.toMap(Person::getId, Function.identity()));
            for (Claim claim : listed) {
                ClaimStatus status = claim.getStatus();
                if ((status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) || claim.isBound()) {
                    continue;
                }
                Person person = byId.get(claim.getPersonId());
                String grade = person == null ? null : person.gradeOn(claim.getDate());
                if (!input.grade().equals(grade)) {
                    continue;
                }
                BigDecimal now = ClaimResponse.shownDue(claim, Rate.pctFor(sheetRates, grade, claim), sheet, grade);
                BigDecimal then = ClaimResponse.shownDue(claim, input.pct(), sheet, grade);
                if (Objects.equals(now == null ? null : now.setScale(2), then == null ? null : then.setScale(2))) {
                    continue;
                }
                count++;
                diff = diff.add(then == null ? BigDecimal.ZERO : then).subtract(now == null ? BigDecimal.ZERO : now);
            }
        }
        response.send(new RatePreviewResponse(count, diff.setScale(2).toPlainString()));
    }
}
