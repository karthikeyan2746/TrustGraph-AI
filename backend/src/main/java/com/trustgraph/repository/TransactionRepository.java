package com.trustgraph.repository;

import com.trustgraph.domain.Enums.TxStatus;
import com.trustgraph.entity.Transaction;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    Optional<Transaction> findByUserIdAndIdempotencyKey(Long userId, String key);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Transaction t where t.id = :id")
    Optional<Transaction> lockById(@Param("id") Long id);

    /** Customer history: own outgoing attempts + completed incoming credits. */
    @Query("select t from Transaction t where (t.senderWallet.id = :wid or (t.receiverWallet.id = :wid and t.status = :completed)) "
         + "and (:status is null or t.status = :status) and (:q = '' or lower(t.reference) like lower(concat('%', :q, '%')) or lower(coalesce(t.note, '')) like lower(concat('%', :q, '%')))")
    Page<Transaction> history(@Param("wid") Long wid, @Param("status") TxStatus status, @Param("q") String q, @Param("completed") TxStatus completed, Pageable pageable);

    @Query("select t from Transaction t where t.senderWallet.id = :wid and t.status in :statuses order by t.createdAt desc")
    List<Transaction> pendingFor(@Param("wid") Long wid, @Param("statuses") Collection<TxStatus> statuses);

    @Query("select count(t) from Transaction t where t.senderWallet.id = :wid and t.createdAt >= :since and t.id <> :ex")
    long countAttemptsSince(@Param("wid") Long wid, @Param("since") Instant since, @Param("ex") Long excludeId);

    @Query("select avg(t.amount) from Transaction t where t.senderWallet.id = :wid and t.status = :completed and t.createdAt >= :since")
    Double averageCompleted(@Param("wid") Long wid, @Param("since") Instant since, @Param("completed") TxStatus completed);

    @Query("select count(t) from Transaction t where t.senderWallet.id = :wid and t.id <> :ex and t.status in :bad")
    long countPriorSuspicious(@Param("wid") Long wid, @Param("ex") Long excludeId, @Param("bad") Collection<TxStatus> bad);

    @Query("select coalesce(sum(t.amount), 0) from Transaction t where t.senderWallet.id = :wid and t.status in :statuses")
    BigDecimal sumByStatuses(@Param("wid") Long wid, @Param("statuses") Collection<TxStatus> statuses);

    @Query("select coalesce(sum(t.amount), 0) from Transaction t where t.senderWallet.id = :wid and t.createdAt >= :since and t.id <> :ex and t.status in :statuses")
    BigDecimal sumSince(@Param("wid") Long wid, @Param("since") Instant since, @Param("ex") Long excludeId, @Param("statuses") Collection<TxStatus> statuses);

    @Query("select count(t) from Transaction t where t.senderWallet.id = :wid and t.receiverWallet.id = :rid and t.status = :completed")
    long countCompletedBetween(@Param("wid") Long wid, @Param("rid") Long rid, @Param("completed") TxStatus completed);

    @Query("select count(t) from Transaction t where t.receiverWallet.id = :wid and t.status = :completed")
    long countIncoming(@Param("wid") Long wid, @Param("completed") TxStatus completed);

    @Query("select count(t) from Transaction t where t.senderWallet.id = :wid and t.status = :completed")
    long countOutgoing(@Param("wid") Long wid, @Param("completed") TxStatus completed);

    @Query("select count(t) from Transaction t where t.receiverWallet.id = :wid and t.status in :bad")
    long countIncomingBad(@Param("wid") Long wid, @Param("bad") Collection<TxStatus> bad);

    @Query("select count(t) from Transaction t where t.receiverWallet.id = :wid and t.reportedSuspicious = true")
    long countReportedAgainst(@Param("wid") Long wid);

    @Query("select count(t) from Transaction t where t.receiverWallet.id = :wid and t.createdAt >= :since and t.status = :completed")
    long countIncomingSince(@Param("wid") Long wid, @Param("since") Instant since, @Param("completed") TxStatus completed);

    @Query("select t from Transaction t where t.createdAt >= :since and t.status in :statuses order by t.createdAt desc")
    List<Transaction> graphEdges(@Param("since") Instant since, @Param("statuses") Collection<TxStatus> statuses, Pageable pageable);

    @Query("select t from Transaction t where t.createdAt >= :since")
    List<Transaction> since(@Param("since") Instant since);

    @Query("select t from Transaction t where t.senderWallet.id = :wid or t.receiverWallet.id = :wid order by t.createdAt desc")
    List<Transaction> relatedTo(@Param("wid") Long wid, Pageable pageable);

    @Query("select t from Transaction t where t.senderWallet.id = :sid and t.receiverWallet.id = :rid order by t.createdAt desc")
    List<Transaction> between(@Param("sid") Long sid, @Param("rid") Long rid, Pageable pageable);

    @Query("select coalesce(sum(t.amount), 0) from Transaction t where t.status = :completed")
    BigDecimal totalCompletedVolume(@Param("completed") TxStatus completed);

    long countByStatus(TxStatus status);
}
