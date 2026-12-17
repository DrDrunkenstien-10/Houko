package com.houko.houko.notification;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface PushDeviceRepository extends JpaRepository<PushDevice, UUID> {

	/** Registers the browser, or moves it to this user, refreshes its keys and reactivates it. */
	@Modifying
	@Query(value = """
			INSERT INTO push_subscriptions (user_id, endpoint, subscription_data)
			VALUES (:userId, :endpoint, jsonb_build_object('p256dh', CAST(:p256dh AS text), 'auth', CAST(:auth AS text)))
			ON CONFLICT (endpoint) DO UPDATE
			SET user_id = EXCLUDED.user_id, subscription_data = EXCLUDED.subscription_data, is_active = TRUE,
			    updated_at = NOW()
			""", nativeQuery = true)
	void upsert(@Param("userId") String userId, @Param("endpoint") String endpoint, @Param("p256dh") String p256dh,
			@Param("auth") String auth);

	/** An active browser of a user who has push turned on, with the user's reminder timings. */
	interface ReminderDevice {

		UUID getId();

		String getUserId();

		String getEndpoint();

		String getP256dh();

		String getAuth();

		boolean getReminder1h();

		boolean getReminder24h();

	}

	@Query(value = """
			SELECT s.id AS id, s.user_id AS userId, s.endpoint AS endpoint,
			       s.subscription_data ->> 'p256dh' AS p256dh, s.subscription_data ->> 'auth' AS auth,
			       p.reminder_1h_enabled AS reminder1h, p.reminder_24h_enabled AS reminder24h
			FROM push_subscriptions s
			JOIN user_notification_preferences p ON p.user_id = s.user_id
			WHERE s.user_id IN (:userIds) AND s.is_active AND p.push_enabled
			""", nativeQuery = true)
	List<ReminderDevice> findReminderDevices(@Param("userIds") Collection<String> userIds);

	@Modifying
	@Query(value = "UPDATE push_subscriptions SET is_active = FALSE, updated_at = NOW() WHERE id IN (:ids)",
			nativeQuery = true)
	void deactivate(@Param("ids") Collection<UUID> ids);

}
