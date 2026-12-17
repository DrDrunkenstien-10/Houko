package com.houko.houko.notification;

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

}
