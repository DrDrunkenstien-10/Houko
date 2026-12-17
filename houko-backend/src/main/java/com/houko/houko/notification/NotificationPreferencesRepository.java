package com.houko.houko.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface NotificationPreferencesRepository extends JpaRepository<NotificationPreferences, String> {

	@Modifying
	@Query(value = "INSERT INTO user_notification_preferences (user_id) VALUES (:userId) ON CONFLICT DO NOTHING",
			nativeQuery = true)
	void insertDefaultsIfAbsent(@Param("userId") String userId);

	/** Returns the number of rows updated: 0 if the user has no profile yet. */
	@Modifying
	@Query(value = """
			UPDATE user_notification_preferences
			SET push_enabled = :push, reminder_1h_enabled = :reminder1h, reminder_24h_enabled = :reminder24h,
			    updated_at = NOW()
			WHERE user_id = :userId
			""", nativeQuery = true)
	int update(@Param("userId") String userId, @Param("push") boolean push, @Param("reminder1h") boolean reminder1h,
			@Param("reminder24h") boolean reminder24h);

}
