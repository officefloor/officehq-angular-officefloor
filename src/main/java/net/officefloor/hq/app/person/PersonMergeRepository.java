package net.officefloor.hq.app.person;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PersonMergeRepository extends JpaRepository<PersonMerge, Long> {

    /** The last merge into the person on the sheet, if any. */
    Optional<PersonMerge> findFirstBySheetIdAndIntoIdOrderByIdDesc(String sheetId, Long intoId);

    /** The name of a person, hidden or not (null when there is no such person). */
    @Query(value = "SELECT name FROM person WHERE id = :id", nativeQuery = true)
    String nameOf(@Param("id") Long id);

    /** Show a merged (hidden) person again: they are hidden from every load while merged. */
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE person SET merged_into = NULL WHERE id = :id", nativeQuery = true)
    int unhide(@Param("id") Long id);
}
