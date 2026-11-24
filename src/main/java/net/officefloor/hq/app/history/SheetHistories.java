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
    private final net.officefloor.hq.app.sheet.SheetRepository sheets;

    public SheetHistories(PersonRepository people, ClaimRepository claims, RateRepository rates,
            StatementRepository statements, PeriodRepository periods, SheetRoleRepository roles,
            PatronRepository patrons, PersonWatchRepository watches, DelegationRepository delegations,
            SheetHistoryRepository history, net.officefloor.hq.app.sheet.SheetRepository sheets) {
        this.sheets = sheets;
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
        state.people = new ArrayList<>(people.findBySheetIdOrderByPositionAscIdAsc(id));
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
     *  saved. The empty sheet inherits no rates; a held one inherits its ancestors' rates as each held
     *  them by then, an ancestor that held nothing by then standing in with the rates it holds now. */
    public SheetState asOf(Sheet sheet, LocalDate date) {
        SheetState state;
        boolean now = !date.isBefore(sheet.getToday());
        java.util.Optional<SheetHistory> held = now ? java.util.Optional.empty()
                : history.findFirstBySheetIdAndHeldOnLessThanEqualOrderByIdDesc(sheet.getId(), date);
        if (now) {
            state = SheetState.restore(capture(sheet));
        } else {
            state = held.map(h -> SheetState.restore(h.getState()))
                    .orElseGet(() -> {
                        SheetState empty = new SheetState();
                        empty.sheet = new Sheet(sheet.getId(), date);
                        return empty;
                    });
        }
        state.sheet.setToday(date);
        state.sheet.setParent(sheet.getParent()); // not dated: the parent now, whatever the date
        state.sheet.setClonedFrom(sheet.getClonedFrom()); // not dated either
        // on or after its today the sheet stands as it is now, inheriting the rates its ancestors hold now;
        // before it, a held state inherits its ancestors' rates as they stood then; the empty sheet none
        if (now) {
            state.rates.addAll(rates.findAncestorRates(sheet.getId()));
        } else if (held.isPresent()) {
            state.rates.addAll(ancestorRatesAsOf(sheet.getId(), date, true));
        }
        return state;
    }

    /** The sheet's current records with {@code date} standing in for its today (a user's preview date):
     *  whatever the date, nothing held is used, only what the store holds now, with the rates its ancestors
     *  hold now. Detached: never saved. */
    public SheetState preview(Sheet sheet, LocalDate date) {
        SheetState state = SheetState.restore(capture(sheet));
        state.sheet.setToday(date);
        state.sheet.setParent(sheet.getParent());
        state.sheet.setClonedFrom(sheet.getClonedFrom());
        state.rates.addAll(rates.findAncestorRates(sheet.getId()));
        return state;
    }

    /** The rates the sheet inherits (see {@link RateRepository#findAncestorRates}) as each sheet up the
     *  chain held them at the end of {@code date}. The chain is the one named now: a parent is not dated. */
    public java.util.List<net.officefloor.hq.app.rate.Rate> ancestorRatesAsOf(String sheetId, LocalDate date) {
        return ancestorRatesAsOf(sheetId, date, false);
    }

    /** As {@link #ancestorRatesAsOf(String, LocalDate)}; with {@code unheldAsNow} an ancestor that held
     *  nothing by the end of {@code date} stands in with the rates it holds now. */
    public java.util.List<net.officefloor.hq.app.rate.Rate> ancestorRatesAsOf(String sheetId, LocalDate date,
            boolean unheldAsNow) {
        java.util.List<net.officefloor.hq.app.rate.Rate> found = new ArrayList<>();
        int level = 0;
        for (String id : rates.findRateChain(sheetId)) {
            level++;
            Sheet ancestor = sheets.findById(id).orElse(null);
            if (ancestor == null) {
                continue;
            }
            java.util.List<net.officefloor.hq.app.rate.Rate> held;
            if (!date.isBefore(ancestor.getToday())) {
                held = rates.findBySheetId(id);
            } else {
                String ancestorId = id;
                held = history.findFirstBySheetIdAndHeldOnLessThanEqualOrderByIdDesc(id, date)
                        .map(h -> SheetState.restore(h.getState()).rates)
                        .orElseGet(() -> unheldAsNow ? rates.findBySheetId(ancestorId) : java.util.List.of());
            }
            for (net.officefloor.hq.app.rate.Rate r : held) {
                found.add(r.inherited(level));
            }
        }
        return found;
    }
}
