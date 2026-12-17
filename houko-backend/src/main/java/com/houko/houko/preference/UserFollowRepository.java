package com.houko.houko.preference;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface UserFollowRepository extends JpaRepository<UserFollow, UserFollow.Key> {

	@Query(value = "SELECT entity_id FROM user_follows WHERE user_id = :userId", nativeQuery = true)
	List<UUID> findEntityIdsByUserId(@Param("userId") String userId);

	@Query(value = "SELECT DISTINCT user_id FROM user_follows WHERE entity_id IN (:entityIds)", nativeQuery = true)
	Set<String> findUserIdsByEntityIds(@Param("entityIds") Collection<UUID> entityIds);

	/** Removes every follow of the user except the given entities, which must not be empty. */
	@Modifying
	@Query(value = "DELETE FROM user_follows WHERE user_id = :userId AND entity_id NOT IN (:keep)", nativeQuery = true)
	void deleteAllExcept(@Param("userId") String userId, @Param("keep") Collection<UUID> keep);

	/** Removes every follow of the user. */
	@Modifying
	@Query(value = "DELETE FROM user_follows WHERE user_id = :userId", nativeQuery = true)
	void deleteAllOf(@Param("userId") String userId);

	/** Removes the given follows of the user, which must not be empty. */
	@Modifying
	@Query(value = "DELETE FROM user_follows WHERE user_id = :userId AND entity_id IN (:ids)", nativeQuery = true)
	void deleteSome(@Param("userId") String userId, @Param("ids") Collection<UUID> ids);

	/** Adds the follow; an existing one keeps its created_at. */
	@Modifying
	@Query(value = "INSERT INTO user_follows (user_id, entity_id) VALUES (:userId, :entityId) ON CONFLICT DO NOTHING",
			nativeQuery = true)
	void insertIfAbsent(@Param("userId") String userId, @Param("entityId") UUID entityId);

}
