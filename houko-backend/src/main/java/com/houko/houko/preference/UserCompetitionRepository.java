package com.houko.houko.preference;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface UserCompetitionRepository extends JpaRepository<UserCompetition, UserCompetition.Key> {

	@Query(value = "SELECT competition_id FROM user_competitions WHERE user_id = :userId", nativeQuery = true)
	List<UUID> findCompetitionIdsByUserId(@Param("userId") String userId);

	@Query(value = "SELECT user_id FROM user_competitions WHERE competition_id = :competitionId", nativeQuery = true)
	Set<String> findUserIdsByCompetitionId(@Param("competitionId") UUID competitionId);

	/** Removes every selection of the user except the given competitions, which must not be empty. */
	@Modifying
	@Query(value = "DELETE FROM user_competitions WHERE user_id = :userId AND competition_id NOT IN (:keep)",
			nativeQuery = true)
	void deleteAllExcept(@Param("userId") String userId, @Param("keep") Collection<UUID> keep);

	/** Removes the given selections of the user, which must not be empty. */
	@Modifying
	@Query(value = "DELETE FROM user_competitions WHERE user_id = :userId AND competition_id IN (:ids)",
			nativeQuery = true)
	void deleteSome(@Param("userId") String userId, @Param("ids") Collection<UUID> ids);

	/** Adds the selection; an existing one keeps its created_at. */
	@Modifying
	@Query(value = """
			INSERT INTO user_competitions (user_id, competition_id) VALUES (:userId, :competitionId)
			ON CONFLICT DO NOTHING
			""", nativeQuery = true)
	void insertIfAbsent(@Param("userId") String userId, @Param("competitionId") UUID competitionId);

}
