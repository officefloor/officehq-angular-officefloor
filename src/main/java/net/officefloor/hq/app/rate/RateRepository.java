package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RateRepository extends JpaRepository<Rate, Long> {

    List<Rate> findBySheetId(String sheetId);

    /** How many sheets up a sheet's rates are inherited from when it has none in force. */
    int ANCESTOR_LEVELS = 3;

    @org.springframework.data.jpa.repository.Query(value = "SELECT parent FROM sheet WHERE id = :id", nativeQuery = true)
    String findParentOf(@org.springframework.data.repository.query.Param("id") String sheetId);

    @org.springframework.data.jpa.repository.Query(value = "SELECT cloned_from FROM sheet WHERE id = :id", nativeQuery = true)
    String findClonedFromOf(@org.springframework.data.repository.query.Param("id") String sheetId);

    /** The sheets whose rates stand in for {@code sheetId}'s, nearest first: its parent, its parent's
     *  parent, ... up to {@link #ANCESTOR_LEVELS} levels up; then, when it was cloned, the sheet it was
     *  cloned from followed by that sheet's own chain (its parents, then its source, and so on). */
    default List<String> findRateChain(String sheetId) {
        List<String> chain = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        String from = sheetId;
        while (from != null) {
            String id = from;
            for (int level = 1; level <= ANCESTOR_LEVELS; level++) {
                id = findParentOf(id);
                if (id == null || !seen.add(id)) {
                    break;
                }
                chain.add(id);
            }
            String source = findClonedFromOf(from);
            if (source == null || !seen.add(source)) {
                break;
            }
            chain.add(source);
            from = source;
        }
        return chain;
    }

    /** The rates of the sheets of {@link #findRateChain}, as detached copies marked with their level
     *  (nearest 1; see {@link Rate#pctOn}). */
    default List<Rate> findAncestorRates(String sheetId) {
        List<Rate> found = new java.util.ArrayList<>();
        int level = 0;
        for (String id : findRateChain(sheetId)) {
            level++;
            for (Rate r : findBySheetId(id)) {
                found.add(r.inherited(level));
            }
        }
        return found;
    }

    /** The sheet's own rates, followed by those it inherits (see {@link #findAncestorRates}). */
    default List<Rate> findInForce(String sheetId) {
        List<Rate> all = new java.util.ArrayList<>(findBySheetId(sheetId));
        all.addAll(findAncestorRates(sheetId));
        return all;
    }

    List<Rate> findBySheetIdAndGrade(String sheetId, String grade);

    /** The grade's rate with this from-date (null: the one with no from-date). */
    default Optional<Rate> findRate(String sheetId, String grade, LocalDate from) {
        return findBySheetIdAndGrade(sheetId, grade).stream()
                .filter(r -> Objects.equals(r.getFrom(), from)).findFirst();
    }
}
