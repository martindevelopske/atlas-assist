package com.atlas.assist.repository;

import com.atlas.assist.entity.SupportCase;
import com.atlas.assist.enums.NotificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SupportCaseRepository extends JpaRepository<SupportCase, UUID> {

    Optional<SupportCase> findByIdAndTenantId(UUID id, String tenantId);

    Optional<SupportCase> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

    Optional<SupportCase> findByTenantIdAndInvestigationId(String tenantId, UUID investigationId);

    Page<SupportCase> findByTenantId(String tenantId, Pageable pageable);

    /** Records a notification attempt atomically, without a read-modify-write race. */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update SupportCase c
               set c.notificationStatus = :status,
                   c.notificationAttempts = c.notificationAttempts + 1,
                   c.updatedAt = :now
             where c.id = :id""")
    int recordNotificationAttempt(@Param("id") UUID id, @Param("status") NotificationStatus status,
                                  @Param("now") OffsetDateTime now);

    /** Cases whose notification failed, or never got sent (e.g. the app stopped right after saving). */
    @Query("""
            select c from SupportCase c
             where c.notificationStatus in :statuses
               and c.notificationAttempts < :maxAttempts
               and c.updatedAt < :before
             order by c.createdAt""")
    List<SupportCase> findNotificationsToRetry(@Param("statuses") Collection<NotificationStatus> statuses,
                                               @Param("maxAttempts") int maxAttempts,
                                               @Param("before") OffsetDateTime before,
                                               Pageable pageable);
}
