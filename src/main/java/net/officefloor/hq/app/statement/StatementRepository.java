package net.officefloor.hq.app.statement;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StatementRepository extends JpaRepository<Statement, Long> {

    /** A sheet's statements, in the order they were taken. */
    List<Statement> findBySheetIdOrderByIdAsc(String sheetId);

    /** The person's last statement, if any was taken. */
    Optional<Statement> findFirstBySheetIdAndPersonIdOrderByIdDesc(String sheetId, Long personId);

    /** The person's statements, in the order they were taken. */
    List<Statement> findBySheetIdAndPersonIdOrderByIdAsc(String sheetId, Long personId);

    /** Give the receiving person (on the sheet {@code intoSheet}) the other person's statements as well
     *  as their own: the other's are taken before the receiver's, so the receiver's last statement stays
     *  theirs (or, having none, becomes the other's). Statements are kept in the order taken. */
    default void joinInto(String fromSheet, Long fromId, String intoSheet, Long intoId) {
        List<Statement> others = findBySheetIdAndPersonIdOrderByIdAsc(fromSheet, fromId);
        List<Statement> own = intoId.equals(fromId) && intoSheet.equals(fromSheet) ? List.of()
                : findBySheetIdAndPersonIdOrderByIdAsc(intoSheet, intoId);
        List<Statement> joined = new java.util.ArrayList<>();
        others.forEach(s -> joined.add(s.copyFor(intoSheet, intoId)));
        own.forEach(s -> joined.add(s.copyFor(intoSheet, intoId)));
        deleteAll(others);
        deleteAll(own);
        flush();
        saveAll(joined);
        flush();
    }
}
