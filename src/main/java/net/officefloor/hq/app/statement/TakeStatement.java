package net.officefloor.hq.app.statement;

import net.officefloor.hq.app.settings.Role;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rate.RateChain;
import net.officefloor.hq.app.rate.RateStore;
import net.officefloor.hq.app.settings.DatedSettings;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/statement: take the person's statement. Records
 * their due-total as it stands, binds every claim of theirs that counts (OPEN, PENDING or SETTLED, held or not, but not
 * OPEN ones deferred and not yet bound) to the
 * due it shows now, late charge and floor included (while bound, the claim shows and totals that
 * figure and its late charge no longer follows the sheet's today; a settled claim keeps its frozen figure), and unbinds those that do not count.
 *
 * <p>Taken as of a date (on or before the sheet's today), it works from the sheet as it stood at
 * the end of that date (see {@link SheetHistory}): the claims that counted then are bound to their
 * figures as they stood then, with that date standing in for the sheet's today in every figure;
 * every other claim of the person is unbound. The statement shows that date. A date after the
 * sheet's today, or one before the person was on the sheet, is refused.
 */
public class TakeStatement {

    static final Object LOCK = new Object();

    public void take(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody StatementRequest request, SheetStore sheets, PersonStore people, ClaimStore claims,
            RateStore rates, SettingsStore settings, StatementStore statements, SheetHistory history, Audit audit,
            Rollup rollup, ObjectResponse<StatementTaken> response)
            throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String rawAsOf = request == null || request.asOf() == null ? "" : request.asOf().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        LocalDate asOf = null;
        if (!rawAsOf.isEmpty()) {
            try {
                asOf = LocalDate.parse(rawAsOf);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a date as yyyy-mm-dd.");
            }
            if (asOf.isAfter(today))
                throw new InvalidPersonException("A statement cannot be taken as of a date after the sheet's today.");
        }
        synchronized (LOCK) {
            Person current = people.find(sheet, id);
            if (current == null) throw new InvalidPersonException("No such person on this sheet.");
            // The sheet the figures are worked from: as it stands now, or as it stood at the end of the date.
            LocalDate on = asOf == null ? today : asOf;
            Person person = current;
            List<Claim> theirs = claims.listOf(sheet, id);
            // the sheet's people and claims the figures go by: for the parts of others' shared claims held
            List<Claim> all;
            java.util.function.LongFunction<Person> owner;
            RateChain rateList;
            DatedSettings dated;
            LocalDate policy;
            long cut;
            if (asOf == null) {
                cut = rollup.cutTotals(sheet).getOrDefault(id, 0L);
                rateList = rates.chain(sheet);
                dated = settings.dated(sheet);
                policy = settings.policyDate(sheet);
                all = claims.list(sheet);
                owner = pid -> people.find(sheet, pid);
            } else {
                SheetHistory.State then = history.asOf(sheet, asOf);
                person = then == null ? null : then.person(id);
                if (person == null)
                    throw new InvalidPersonException("This person was not on the sheet on " + asOf + ".");
                theirs = then.claimsOf(id);
                all = then.claims();
                owner = then::person;
                final LocalDate thenOn = asOf;
                rateList = rates.chain(sheet, then.rates(), ancestor -> history.view(ancestor, thenOn).rates());
                dated = then.dated();
                policy = then.policyDate(asOf);
                cut = Rollup.cutTotalsAsOf(history.view(sheet, asOf), asOf).getOrDefault(id, 0L);
            }
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Map<Long, Long> bound = new LinkedHashMap<>();
            long sum = 0;
            int counted = 0;
            boolean figured = false;
            String latest = null;
            for (Claim c : theirs) {
                // A deferred OPEN claim counts in nothing, so a statement neither counts nor
                // binds it — unless an earlier statement already binds it.
                if (!Rollup.counts(c, person, on)) continue;
                counted++;
                latest = Rollup.later(latest, c.date());
                // The statement binds the claim's due as shown, late charge and floor included (a claim an
                // earlier statement binds shows its bound figure, so it stays as it is).
                Long cents = Dues.total(c, person.gradeOn(c.date()), rateList, dated, on, policy);
                if (cents != null) {
                    // the parts its holders hold of a shared claim count in theirs, not here
                    sum += Rollup.ownPart(c, cents, owner, rateList, dated, policy);
                    figured = true;
                }
                bound.put(c.id(), cents);
            }
            // the parts held of others' shared claims count in the due-total, as the rollup counts them
            for (Claim c : all) {
                if (c.personId() == id || c.shares() == null || c.shares().isEmpty()) continue;
                long part = 0;
                boolean holds = false;
                for (var sh : c.shares()) holds |= sh.personId() == id;
                if (!holds) continue;
                Person p = owner.apply(c.personId());
                if (p == null || !Rollup.counts(c, p, on)) continue;
                boolean has = false;
                for (var sh : c.shares()) {
                    if (sh.personId() != id) continue;
                    Long x = Rollup.part(c, sh, person, rateList, dated, policy);
                    if (x == null) continue;
                    part += x;
                    has = true;
                }
                if (!has) continue;
                sum += part;
                figured = true;
            }
            for (Claim c : claims.listOf(sheet, id)) {
                if (bound.containsKey(c.id())) claims.bind(sheet, c.id(), true, bound.get(c.id()));
                else if (c.stated()) claims.bind(sheet, c.id(), false, null);
            }
            boolean rated = Dues.rateOn(rateList, person.gradeOn(on.toString()), on.toString()) != null;
            String dueTotal = rated || figured ? money(Rollup.capped(sum, Rollup.capOn(dated, latest), cut)) : "n/a";
            statements.add(sheet, id, dueTotal, counted, on, user);
            if (asOf == null)
                audit.change("STATEMENT", sheet, user, "name=" + current.name(), "due-total=" + dueTotal,
                        "claims=" + counted);
            else
                audit.change("STATEMENT", sheet, user, "name=" + current.name(), "due-total=" + dueTotal,
                        "claims=" + counted, "asof=" + asOf);
            rollup.audit(sheet, user, before);
            response.send(new StatementTaken(statements.of(sheet, id), claims.listOf(sheet, id)));
        }
    }

    static String money(long cents) {
        long a = Math.abs(cents);
        return (cents < 0 ? "-" : "") + String.format("%d.%02d", a / 100, a % 100);
    }
}
