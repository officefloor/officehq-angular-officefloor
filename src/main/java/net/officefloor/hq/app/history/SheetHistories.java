package net.officefloor.hq.app.history;

import java.time.LocalDate;
import java.util.ArrayList;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonWatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.DelegationRepository;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import org.springframework.stereotype.Service;

/** Captures a sheet's state (see {@link SheetState}) and finds the state it stood in at the end of a day. */
@Service
public class SheetHistories {

    private final PersonRepository people;
    private final ClaimRepository claims;
    private final RateRepository rates;
    private final StatementRepository statements;
    private final PeriodRepository periods;
    private final SheetRoleRepository roles;
    private final PatronRepository patrons;
    private final PersonWatchRepository watches;
    private final DelegationRepository delegations;
    private final SheetHistoryRepository history;

    public SheetHistories(PersonRepository people, ClaimRepository claims, RateRepository rates,
            StatementRepository statements, PeriodRepository periods, SheetRoleRepository roles,
            PatronRepository patrons, PersonWatchRepository watches, DelegationRepository delegations,
            SheetHistoryRepository history) {
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.statements = statements;
        this.periods = periods;
        this.roles = roles;
        this.patrons = patrons;
        this.watches = watches;
        this.delegations = delegations;
        this.history = history;
    }

    /** The sheet's state now, as JSON. */
    public String capture(Sheet sheet) {
        String id = sheet.getId();
        SheetState state = new SheetState();
        state.sheet = sheet;
        state.rates = new ArrayList<>(rates.findBySheetId(id));
        state.people = new ArrayList<>(people.findBySheetIdOrderByIdAsc(id));
        state.claims = new ArrayList<>(claims.findBySheetIdOrderByListedDescIdDesc(id));
        state.statements = new ArrayList<>(statements.findBySheetIdOrderByIdAsc(id));
        state.periods = new ArrayList<>(periods.findBySheetIdOrderByFromAsc(id));
        state.roles = new ArrayList<>(roles.findBySheetIdOrderByUserAsc(id));
        state.patrons = new ArrayList<>(patrons.findBySheetIdOrderByIdAsc(id));
        state.watches = new ArrayList<>(watches.findBySheetIdOrderByIdAsc(id));
        state.delegations = new ArrayList<>(delegations.findBySheetIdOrderByIdAsc(id));
        return state.toJson();
    }

    /** Keep the sheet's state as it stands at the end of its today (called as its today moves on). */
    public void hold(Sheet sheet) {
        history.save(new SheetHistory(sheet.getId(), sheet.getToday(), capture(sheet)));
    }

    /** The sheet as it stood at the end of {@code date}: every change made while the sheet's today was on
     *  or before it, none made later (its state now when the date is on or after its today; an empty sheet
     *  when nothing was held by then), with the date standing in for the sheet's today. Detached: never
     *  saved. */
    public SheetState asOf(Sheet sheet, LocalDate date) {
        SheetState state;
        if (!date.isBefore(sheet.getToday())) {
            state = SheetState.restore(capture(sheet));
        } else {
            state = history.findFirstBySheetIdAndHeldOnLessThanEqualOrderByIdDesc(sheet.getId(), date)
                    .map(h -> SheetState.restore(h.getState()))
                    .orElseGet(() -> {
                        SheetState empty = new SheetState();
                        empty.sheet = new Sheet(sheet.getId(), date);
                        return empty;
                    });
        }
        state.sheet.setToday(date);
        return state;
    }
}
