package com.houko.houko.catalogue;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SportEntityRepository extends JpaRepository<SportEntity, UUID> {

	List<SportEntity> findByIdInAndActiveTrue(Collection<UUID> ids);

	/** A competition's membership in its current season, or a season-independent one. */
	interface Membership {

		UUID getCompetitionId();

		UUID getEntityId();

	}

	@Query(value = """
			SELECT ce.competition_id AS competitionId, ce.entity_id AS entityId
			FROM competition_entities ce
			LEFT JOIN seasons s ON s.id = ce.season_id
			WHERE ce.competition_id IN (:competitionIds)
			  AND (ce.season_id IS NULL OR s.is_current)
			""", nativeQuery = true)
	List<Membership> findCurrentMemberships(@Param("competitionIds") Collection<UUID> competitionIds);

}
