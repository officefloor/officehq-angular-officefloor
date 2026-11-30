package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

/**
 * Works out a statement of a person as of a date: the sheet as it stood at the end of the last change
 * made while its today was on or before that date (the claims, their statuses and what earlier
 * statements bound them to, the rates, the person's grades, holds and retirement, the settings), with
 * that date standing in for the sheet's today in every figure.
 */
@Repository
public class StatementAsOf {

    /** What the statement as of the date comes to: its due-total (two decimals or n/a) and each claim it binds, with its figure. */
    public record Result(String dueTotal, Map<Long, BigDecimal> bound) {
    }

    private record DatedRate(String grade, BigDecimal pct, LocalDate from, LocalDate to) {
    }

    private final JdbcTemplate jdbc;
    private final ClaimRepository claims;
    private final SettingRepository settings;
    private final net.officefloor.hq.app.pool.PoolRepository pools;

    public StatementAsOf(JdbcTemplate jdbc, ClaimRepository claims, SettingRepository settings,
            net.officefloor.hq.app.pool.PoolRepository pools) {
        this.pools = pools;
        this.jdbc = jdbc;
        this.claims = claims;
        this.settings = settings;
    }

    /** Whether the person was on the sheet at the end of the date (added while its today was on or before it). */
    public boolean existed(String sheetId, long personId, LocalDate date) {
        List<java.sql.Date> added = jdbc.queryForList("SELECT added_on FROM person WHERE sheet_id = ? AND id = ?",
                java.sql.Date.class, sheetId, personId);
        return !added.isEmpty() && (added.get(0) == null || !added.get(0).toLocalDate().isAfter(date));
    }

    /** A claim's due as it stood at the end of a date: present when the claim existed then; its due null for none (n/a). */
    public record ClaimDue(BigDecimal due) {
    }

    /**
     * The claim's due as it stood at the end of the date, that date standing in for the sheet's today (as the
     * as-of view works it out); null when the claim did not exist then.
     */
    public ClaimDue claimDue(Person person, long claimId, LocalDate date) {
        Setup s = setup(person, date);
        Claim claim = s.then().get(claimId);
        if (claim == null || claim.personId() != person.id()) return null;
        return new ClaimDue(s.figures().due(claim, s.figures().figure(claim)));
    }

    private record Setup(List<PersonGrade> grades, List<PersonHold> holds, LocalDate retiredFrom, Map<Long, Claim> then,
            Figures figures) {
    }

    /** The person's grades, holds and retirement, the claims and the figures as they stood at the end of the date. */
    private Setup setup(Person person, LocalDate date) {
        String sheetId = person.sheetId();
        java.sql.Date d = java.sql.Date.valueOf(date);

        // the person's grades, holds and retirement as they stood then
        Map<LocalDate, String> gradeByFrom = new LinkedHashMap<>();
        boolean[] beginning = { false };
        String[] beginningGrade = { null };
        jdbc.query("SELECT grade, from_date FROM person_grade_log WHERE sheet_id = ? AND person_id = ? AND made_on <= ? ORDER BY id",
                (RowCallbackHandler) rs -> {
                    LocalDate from = rs.getObject(2, LocalDate.class);
                    if (from == null) {
                        beginning[0] = true;
                        beginningGrade[0] = rs.getString(1);
                    } else {
                        gradeByFrom.put(from, rs.getString(1));
                    }
                }, sheetId, person.id(), d);
        List<PersonGrade> grades = new ArrayList<>();
        if (beginning[0]) grades.add(new PersonGrade(beginningGrade[0], null));
        gradeByFrom.forEach((from, g) -> grades.add(new PersonGrade(g, from)));
        if (grades.isEmpty()) grades.addAll(person.grades());

        List<PersonHold> holds = jdbc.query("SELECT from_date, to_date FROM person_hold WHERE sheet_id = ? AND person_id = ?"
                + " AND made_on <= ? ORDER BY id", (rs, n) -> new PersonHold(rs.getObject(1, LocalDate.class),
                        rs.getObject(2, LocalDate.class)), sheetId, person.id(), d);
        List<LocalDate> retired = jdbc.query("SELECT retired_from FROM person_retire_log WHERE sheet_id = ? AND person_id = ?"
                + " AND made_on <= ? ORDER BY id DESC FETCH FIRST 1 ROW ONLY", (rs, n) -> rs.getObject(1, LocalDate.class),
                sheetId, person.id(), d);
        LocalDate retiredFrom = retired.isEmpty() ? null : retired.get(0);

        // the rates as they stood then: the latest set of each grade and from-date
        Map<String, DatedRate> rateByKey = new LinkedHashMap<>();
        jdbc.query("SELECT grade, pct, from_date, to_date FROM rate_log WHERE sheet_id = ? AND made_on <= ? ORDER BY id",
                (RowCallbackHandler) rs -> {
                    DatedRate r = new DatedRate(rs.getString(1), rs.getBigDecimal(2), rs.getObject(3, LocalDate.class),
                            rs.getObject(4, LocalDate.class));
                    rateByKey.put(r.grade() + "|" + r.from(), r);
                }, sheetId, d);
        List<DatedRate> rates = new ArrayList<>(rateByKey.values());

        Map<Long, Claim> then = claims.asOf(sheetId, date);
        String policy = settings.settingAsOf(sheetId, SettingRepository.POLICY_DATE, date);
        LocalDate policyDate = policy == null || policy.isEmpty() ? date : LocalDate.parse(policy);
        Figures figures = new Figures(sheetId, date, grades, rates, then, policyDate);
        figures.rateLog = net.officefloor.hq.app.rate.RateRepository.log(jdbc, sheetId, date);
        figures.seqs = claims.addedSeqsOf(sheetId);
        return new Setup(grades, holds, retiredFrom, then, figures);
    }

    /** The statement of the person as of the date. */
    public Result take(Person person, LocalDate date) {
        String sheetId = person.sheetId();
        Setup s = setup(person, date);
        List<PersonGrade> grades = s.grades();
        List<PersonHold> holds = s.holds();
        LocalDate retiredFrom = s.retiredFrom();
        Map<Long, Claim> then = s.then();
        Figures figures = s.figures();

        String grade = Person.gradeOn(grades, date);
        if (grade == null) grade = person.grade();
        List<PersonHold> live = Person.liveHolds(holds, retiredFrom, date);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean fixed = false;
        Map<Long, BigDecimal> bound = new HashMap<>();
        LocalDate latest = null;
        for (Claim claim : then.values()) {
            if (claim.personId() != person.id() || !claim.countsLive(live, date)) continue;
            if (latest == null || claim.date().isAfter(latest)) latest = claim.date();
            BigDecimal figure = figures.figure(claim);
            BigDecimal due = figures.due(claim, figure);
            if (figure != null) total = total.add(due);
            if (claim.settledDue() != null || (claim.bound() && claim.statedDue() != null)) fixed = true;
            if (figure != null && !grade.equals(Person.gradeOn(grades, claim.date()))) fixed = true;
            if (figure != null && !claim.date().isAfter(date)) fixed = true;
            bound.put(claim.id(), due);
        }
        // the cap in force on the date of the person's latest claim that counts (none without one)
        String capValue = latest == null ? null : settings.settingOnAsOf(sheetId, SettingRepository.CAP, latest, date);
        BigDecimal cap = capValue == null || capValue.isEmpty() ? null : new BigDecimal(capValue).setScale(2);
        String dueTotal = fixed || figures.hasRateOn(grade, date)
                ? SettingRepository.capped(total.setScale(2), cap,
                        cap == null ? null : pools.cutTotals(sheetId, date).get(person.id())).toPlainString()
                : "n/a";
        return new Result(dueTotal, bound);
    }

    /** The figures of claims as they stood on the as-of date, that date standing in for the sheet's today. */
    private final class Figures {
        private final String sheetId;
        private final LocalDate today;
        private final List<PersonGrade> grades;
        private final List<DatedRate> rates;
        private final Map<Long, Claim> then;
        private final LocalDate policyDate;
        /** The sheet's rate log as it stood then, and when each claim was added: a forward-only rate saved after a claim does not apply to it. */
        private List<net.officefloor.hq.app.rate.RateRepository.LogEntry> rateLog;
        private Map<Long, Long> seqs = Map.of();

        Figures(String sheetId, LocalDate today, List<PersonGrade> grades, List<DatedRate> rates, Map<Long, Claim> then,
                LocalDate policyDate) {
            this.sheetId = sheetId;
            this.today = today;
            this.grades = grades;
            this.rates = rates;
            this.then = then;
            this.policyDate = policyDate;
        }

        /** The rate of the grade that applies on the date (the latest from-date on or before it); null for none. */
        private DatedRate rateOn(String grade, LocalDate date) {
            DatedRate best = null;
            for (DatedRate r : rates) {
                if (!r.grade().equals(grade) || (r.from() != null && r.from().isAfter(date))) continue;
                if (best == null || best.from() == null || (r.from() != null && r.from().isAfter(best.from()))) best = r;
            }
            return best;
        }

        boolean hasRateOn(String grade, LocalDate date) {
            DatedRate r = rateOn(grade, date);
            return r != null && (r.to() == null || !r.to().isBefore(date));
        }

        BigDecimal figure(Claim claim) {
            if (claim.settledDue() != null) return claim.settledDue();
            if (claim.bound()) return claim.statedDue();
            String grade = Person.gradeOn(grades, claim.date());
            if (grade == null) return null;
            var pct = net.officefloor.hq.app.rate.RateRepository.onDate(
                    net.officefloor.hq.app.rate.RateRepository.applying(rateLog, seqs.get(claim.id())), grade, claim.date());
            if (pct.isEmpty()) return null;
            return claim.amount().multiply(pct.get()).movePointLeft(2).setScale(2, rounding(claim));
        }

        BigDecimal due(Claim claim, BigDecimal figure) {
            // a bound claim's figure is its due as its statement showed it, late charge included
            if (figure == null || claim.settledDue() != null || claim.bound() || claim.isCorrection()) return figure;
            String floor = settings.settingOnAsOf(sheetId, SettingRepository.FLOOR, claim.date(), today);
            BigDecimal min = new BigDecimal(floor == null || floor.isEmpty() ? SettingRepository.DEFAULT_FLOOR : floor).setScale(2);
            BigDecimal floored = figure.max(min);
            return floored.add(lateCharge(claim, floored));
        }

        private BigDecimal lateCharge(Claim claim, BigDecimal figure) {
            BigDecimal zero = BigDecimal.ZERO.setScale(2);
            if (!claim.status().isOpen() || claim.isCorrection() || claim.deferredOn(today)) return zero;
            // a claim waived by then bears no late charge
            LocalDate waived = claims.waivedOn(sheetId, claim.id());
            if (waived != null && !waived.isAfter(today)) return zero;
            // counted from the due-by plus the grace days, in force on its date, of its person's grade then
            String grade = Person.gradeOn(grades, claim.date());
            String g = grade == null ? null
                    : settings.settingOnAsOf(sheetId, SettingRepository.gradeGraceKey(grade.trim()), claim.date(), today);
            LocalDate from = claim.dueBy().plusDays(g == null || g.isEmpty() ? 0 : Integer.parseInt(g));
            long days = ChronoUnit.DAYS.between(from, today);
            long periods = days > 0 ? days / 30 : 0;
            RoundingMode mode = rounding(claim);
            BigDecimal total = zero;
            for (long n = 1; n <= periods; n++) {
                String v = settings.settingOnAsOf(sheetId, SettingRepository.LATE_PCT, from.plusDays(30 * n), today);
                BigDecimal pct = new BigDecimal(v == null || v.isEmpty() ? SettingRepository.DEFAULT_LATE_PCT : v);
                if (pct.signum() == 0) continue;
                total = total.add(figure.add(total).multiply(pct).movePointLeft(2).setScale(2, mode));
            }
            return total;
        }

        private RoundingMode rounding(Claim claim) {
            LocalDate by = claim.date();
            if (claim.isCorrection() && claim.corrects() != null) {
                Claim corrected = null;
                for (Claim c : then.values()) {
                    if (c.personId() == claim.personId() && claim.corrects().equals(c.number())
                            && c.status() == net.officefloor.hq.app.claim.ClaimStatus.SETTLED
                            && (corrected == null || c.id() < corrected.id())) corrected = c;
                }
                if (corrected != null) by = corrected.date();
            }
            RoundingMode set = SettingRepository.roundingMode(
                    settings.settingOnAsOf(sheetId, SettingRepository.ROUNDING, by, today));
            if (set != null) return set;
            return by.isBefore(policyDate) ? RoundingMode.HALF_UP : RoundingMode.HALF_EVEN;
        }
    }
}
