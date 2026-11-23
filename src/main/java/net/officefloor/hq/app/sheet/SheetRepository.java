package net.officefloor.hq.app.sheet;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SheetRepository extends JpaRepository<Sheet, String> {

    /** The sheets naming {@code parent} as their parent: its children. */
    java.util.List<Sheet> findByParentOrderByIdAsc(String parent);

    /** Increment the sheet's last claim number. The row stays locked until the transaction ends, so
     *  concurrent openings on the sheet take their numbers one after the other. */
    @Modifying
    @Query(value = "UPDATE sheet SET last_claim_number = last_claim_number + 1 WHERE id = :id", nativeQuery = true)
    int incrementLastClaimNumber(@Param("id") String id);

    @Query(value = "SELECT last_claim_number FROM sheet WHERE id = :id", nativeQuery = true)
    long lastClaimNumber(@Param("id") String id);

    /** Lock the sheets' rows, in id order, until the transaction ends. */
    @Query(value = "SELECT id FROM sheet WHERE id IN (:ids) ORDER BY id FOR UPDATE", nativeQuery = true)
    java.util.List<String> lockSheets(@Param("ids") java.util.Collection<String> ids);

    /** The highest last claim number among the sheets. */
    @Query(value = "SELECT COALESCE(MAX(last_claim_number), 0) FROM sheet WHERE id IN (:ids)", nativeQuery = true)
    long maxLastClaimNumber(@Param("ids") java.util.Collection<String> ids);

    @Modifying
    @Query(value = "UPDATE sheet SET last_claim_number = :n WHERE id = :id", nativeQuery = true)
    int setLastClaimNumber(@Param("id") String id, @Param("n") long n);

    /** Take the next claim number on the sheet (within the caller's transaction). */
    default long nextClaimNumber(String id) {
        incrementLastClaimNumber(id);
        return lastClaimNumber(id);
    }
}
