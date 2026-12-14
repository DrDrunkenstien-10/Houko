package com.houko.houko.preference;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface UserSportRepository extends JpaRepository<UserSport, UserSport.Key> {

	@Query(value = "SELECT sport_id FROM user_sports WHERE user_id = :userId", nativeQuery = true)
	List<UUID> findSportIdsByUserId(@Param("userId") String userId);

	/** Removes every selection of the user except the given sports, which must not be empty. */
	@Modifying
	@Query(value = "DELETE FROM user_sports WHERE user_id = :userId AND sport_id NOT IN (:keep)", nativeQuery = true)
	void deleteAllExcept(@Param("userId") String userId, @Param("keep") Collection<UUID> keep);

	/** Adds the selection; an existing one keeps its created_at. */
	@Modifying
	@Query(value = "INSERT INTO user_sports (user_id, sport_id) VALUES (:userId, :sportId) ON CONFLICT DO NOTHING",
			nativeQuery = true)
	void insertIfAbsent(@Param("userId") String userId, @Param("sportId") UUID sportId);

}
