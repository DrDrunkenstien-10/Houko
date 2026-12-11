package com.houko.houko.profile;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ProfileRepository extends JpaRepository<Profile, String> {

	/**
	 * Serializes profile writes for one user until the transaction ends, so a
	 * concurrent update can't slip past a deletion. Hash collisions only cost
	 * extra waiting.
	 */
	@Query(value = "SELECT CAST(pg_advisory_xact_lock(hashtext(:id)) AS text)", nativeQuery = true)
	String lockUser(@Param("id") String id);

	/**
	 * Inserts the profile or refreshes its display name, unless the user has been
	 * deleted or the stored profile already reflects a newer Clerk event. Atomic,
	 * so retried webhook deliveries are safe. Never touches the user's timezone.
	 * An event without a timestamp can't be ordered, so it is applied but never
	 * moves the stored timestamp backwards.
	 */
	@Modifying
	@Query(value = """
			INSERT INTO profiles (id, display_name, clerk_updated_at)
			SELECT :id, :displayName, CAST(:clerkUpdatedAt AS timestamptz)
			WHERE NOT EXISTS (SELECT 1 FROM deleted_users WHERE user_id = :id)
			ON CONFLICT (id) DO UPDATE
			SET display_name = EXCLUDED.display_name,
			    clerk_updated_at = COALESCE(EXCLUDED.clerk_updated_at, profiles.clerk_updated_at),
			    updated_at = NOW()
			WHERE profiles.clerk_updated_at IS NULL
			   OR EXCLUDED.clerk_updated_at IS NULL
			   OR EXCLUDED.clerk_updated_at >= profiles.clerk_updated_at
			""", nativeQuery = true)
	void upsertUnlessDeletedOrStale(@Param("id") String id, @Param("displayName") String displayName,
			@Param("clerkUpdatedAt") Instant clerkUpdatedAt);

	@Modifying
	@Query(value = "INSERT INTO deleted_users (user_id) VALUES (:id) ON CONFLICT DO NOTHING", nativeQuery = true)
	void recordDeletion(@Param("id") String id);

	@Modifying
	@Query(value = "DELETE FROM profiles WHERE id = :id", nativeQuery = true)
	void deleteIfExists(@Param("id") String id);

}
