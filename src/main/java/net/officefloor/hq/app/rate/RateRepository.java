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

    /** The rates of the sheet's parent, its parent's parent, ... up to {@link #ANCESTOR_LEVELS} levels up,
     *  as detached copies marked with their level (see {@link Rate#pctOn}). */
    default List<Rate> findAncestorRates(String sheetId) {
        List<Rate> found = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        String id = sheetId;
        for (int level = 1; level <= ANCESTOR_LEVELS; level++) {
            id = findParentOf(id);
            if (id == null || !seen.add(id)) {
                break;
            }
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
