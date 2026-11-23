package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Re-settle a SETTLED claim: fix it again at the figure it would show today as an open claim bound
 *  by no statement (today's rates and grades, the floor in force on its date, and its late charge as of the sheet's
 *  today, per 30-day boundary), and log a SETTLED line for it. Only a steward re-settles; any other status, or a claim whose
 *  due-by falls in a closed period, is refused and nothing is written. */
public class ApplyResettle {

    public void apply(@Val Claim claim, @Val Sheet sheet, ClaimRepository repository, PersonRepository people,
            RateRepository rates, SheetRoleRepository roles, PeriodRepository periods, HttpServletRequest http,
            Out<Resettlement> resettlementOut) throws InvalidClaimException {
        String user = Audit.user(http);
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), user))) {
            throw new InvalidClaimException("Only a steward can re-settle a claim.");
        }
        ClaimStatus status = claim.getStatus();
        if (status != ClaimStatus.SETTLED) {
            throw new InvalidClaimException("A " + status + " claim cannot be re-settled.");
        }
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "re-settled", ClaimResponse.dueBy(claim, sheet));
        Person person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        BigDecimal pct = null;
        String grade = null;
        if (person != null) {
            grade = person.gradeOn(claim.getDate());
            pct = Rate.pctOn(rates.findBySheetIdAndGrade(sheet.getId(), grade), grade, claim.getDate());
        }
        BigDecimal fresh = openDue(claim, pct, sheet, grade);
        BigDecimal old = claim.getSettledDue();
        claim.setSettledDue(fresh);
        ClaimLog.record(claim, sheet, person, rates, user);
        repository.save(claim);
        resettlementOut.set(new Resettlement(shown(old), shown(fresh)));
    }

    /** The due the claim would show today as an open claim bound by no statement; null with no rate. */
    static BigDecimal openDue(Claim claim, BigDecimal pct, Sheet sheet, String grade) {
        java.math.RoundingMode mode = claim.roundingMode(sheet.policyDateInForce());
        BigDecimal figure = ClaimResponse.liveDue(claim.getAmount(), pct, null, mode);
        if (figure == null || claim.isCorrection()) {
            return figure;
        }
        BigDecimal floor = sheet.floorOn(claim.getDate());
        java.time.LocalDate dueBy = ClaimResponse.graceDueBy(claim, sheet, grade);
        if (sheet.getToday() == null || !dueBy.isBefore(sheet.getToday())) {
            return ClaimResponse.floored(figure, floor);
        }
        return ClaimResponse.floored(figure.add(ClaimResponse.chargeByBoundary(figure, dueBy, sheet, mode)), floor);
    }

    private static String shown(BigDecimal due) {
        return due == null ? "n/a" : due.setScale(2).toPlainString();
    }
}
