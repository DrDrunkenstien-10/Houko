package com.houko.houko.notification;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ReminderJobRepository extends JpaRepository<ReminderJob, UUID> {

	/**
	 * Adds a pending job for each of the users who wants this reminder and has an
	 * active browser. A cancelled job becomes pending again, because its event or
	 * the user's choices may have changed back; a sent or failed one never does.
	 * Ordered so that concurrent runs lock rows in the same order.
	 */
	@Modifying
	@Query(value = """
			INSERT INTO notification_jobs (user_id, event_id, reminder_offset_minutes, scheduled_at)
			SELECT p.user_id, :eventId, :offset, CAST(:scheduledAt AS timestamptz)
			FROM user_notification_preferences p
			WHERE p.user_id IN (:userIds)
			  AND p.push_enabled
			  AND CASE :offset WHEN 60 THEN p.reminder_1h_enabled ELSE p.reminder_24h_enabled END
			  AND EXISTS (SELECT 1 FROM push_subscriptions s WHERE s.user_id = p.user_id AND s.is_active)
			ORDER BY p.user_id
			ON CONFLICT (user_id, event_id, reminder_offset_minutes) DO UPDATE
			SET scheduled_at = EXCLUDED.scheduled_at, status = 'PENDING', updated_at = NOW()
			WHERE notification_jobs.status = 'CANCELLED'
			""", nativeQuery = true)
	void schedule(@Param("eventId") UUID eventId, @Param("offset") int offset,
			@Param("scheduledAt") Instant scheduledAt, @Param("userIds") Collection<String> userIds);

	/** Due pending jobs, locked until the transaction ends; jobs another run has locked are skipped. */
	@Query(value = """
			SELECT * FROM notification_jobs WHERE status = 'PENDING' AND scheduled_at <= :now
			ORDER BY scheduled_at LIMIT :limit FOR UPDATE SKIP LOCKED
			""", nativeQuery = true)
	List<ReminderJob> lockDue(@Param("now") Instant now, @Param("limit") int limit);

	/** Jobs left in progress by a crash, locked until the transaction ends. */
	@Query(value = """
			SELECT * FROM notification_jobs WHERE status = 'PROCESSING' AND updated_at < NOW() - INTERVAL '10 minutes'
			FOR UPDATE SKIP LOCKED
			""", nativeQuery = true)
	List<ReminderJob> lockStuck();

	@Modifying
	@Query(value = "UPDATE notification_jobs SET status = :status, updated_at = NOW() WHERE id IN (:ids)",
			nativeQuery = true)
	void setStatus(@Param("ids") Collection<UUID> ids, @Param("status") String status);

	/** Selects from the job, so it adds nothing if the user was deleted meanwhile. */
	@Modifying
	@Query(value = """
			INSERT INTO notification_history (user_id, event_id, notification_type, delivery_status, sent_at, error_message)
			SELECT user_id, event_id, :type, status, CASE status WHEN 'SENT' THEN NOW() END, CAST(:error AS text)
			FROM notification_jobs WHERE id = :jobId
			""", nativeQuery = true)
	void recordHistory(@Param("jobId") UUID jobId, @Param("type") String type, @Param("error") String error);

}
