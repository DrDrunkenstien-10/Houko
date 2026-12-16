package com.houko.houko.catalogue;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public API of the catalogue module. */
@Service
public class CatalogueService {

	private final SportRepository sportRepository;

	private final CompetitionRepository competitionRepository;

	private final SportEntityRepository entityRepository;

	CatalogueService(SportRepository sportRepository, CompetitionRepository competitionRepository,
			SportEntityRepository entityRepository) {
		this.sportRepository = sportRepository;
		this.competitionRepository = competitionRepository;
		this.entityRepository = entityRepository;
	}

	@Transactional(readOnly = true)
	public List<SportResponse> listActiveSports() {
		return sportRepository.findByActiveTrueOrderByNameAsc().stream().map(SportResponse::from).toList();
	}

	/**
	 * Looks up active sports by slug.
	 * @throws UnknownSportException if any slug is unknown or its sport is inactive
	 */
	@Transactional(readOnly = true)
	public List<SportResponse> resolveActiveSports(Collection<String> slugs) {
		Set<String> requested = Set.copyOf(slugs);
		List<Sport> found = sportRepository.findBySlugInAndActiveTrue(requested);
		if (found.size() != requested.size()) {
			Set<String> foundSlugs = found.stream().map(Sport::getSlug).collect(Collectors.toSet());
			throw new UnknownSportException(requested.stream().filter(s -> !foundSlugs.contains(s)).sorted().toList());
		}
		return found.stream().map(SportResponse::from).toList();
	}

	/** The sports with these IDs, active or not, ordered by name. */
	@Transactional(readOnly = true)
	public List<SportResponse> findSports(Collection<UUID> ids) {
		if (ids.isEmpty()) {
			return List.of();
		}
		return sportRepository.findByIdInOrderByNameAsc(ids).stream().map(SportResponse::from).toList();
	}

	/**
	 * Active competitions in the given active sports, or in every active sport if
	 * none are given, ordered by sport name and then competition name.
	 * @throws UnknownSportException if any slug is unknown or its sport is inactive
	 */
	@Transactional(readOnly = true)
	public List<CompetitionResponse> listActiveCompetitions(Collection<String> sportSlugs) {
		List<UUID> sportIds = (sportSlugs.isEmpty() ? listActiveSports() : resolveActiveSports(sportSlugs)).stream()
			.map(SportResponse::id)
			.toList();
		return toResponses(competitionRepository.findBySportIdInAndActiveTrue(sportIds));
	}

	/**
	 * Looks up active competitions by id.
	 * @throws UnknownCompetitionException if any id is unknown or its competition is inactive
	 */
	@Transactional(readOnly = true)
	public List<CompetitionResponse> resolveActiveCompetitions(Collection<UUID> ids) {
		Set<UUID> requested = Set.copyOf(ids);
		List<Competition> found = competitionRepository.findByIdInAndActiveTrue(requested);
		if (found.size() != requested.size()) {
			Set<UUID> foundIds = found.stream().map(Competition::getId).collect(Collectors.toSet());
			throw new UnknownCompetitionException(requested.stream().filter(id -> !foundIds.contains(id)).toList());
		}
		return toResponses(found);
	}

	/** The competitions with these ids, active or not, ordered by sport name and then competition name. */
	@Transactional(readOnly = true)
	public List<CompetitionResponse> findCompetitions(Collection<UUID> ids) {
		if (ids.isEmpty()) {
			return List.of();
		}
		return toResponses(competitionRepository.findAllById(ids));
	}

	/**
	 * The active teams and players of each competition's current season (or with
	 * no season), one group per competition in {@link #resolveActiveCompetitions}
	 * order, entities ordered by name. An entity in several competitions appears
	 * in each group.
	 * @throws UnknownCompetitionException if any id is unknown or its competition is inactive
	 */
	@Transactional(readOnly = true)
	public List<CompetitionEntitiesResponse> listCurrentEntities(Collection<UUID> competitionIds) {
		List<CompetitionResponse> competitions = resolveActiveCompetitions(competitionIds);
		List<SportEntityRepository.Membership> memberships = entityRepository
			.findCurrentMemberships(Set.copyOf(competitionIds));
		Set<UUID> entityIds = memberships.stream()
			.map(SportEntityRepository.Membership::getEntityId)
			.collect(Collectors.toSet());
		Map<UUID, EntityResponse> entities = entityIds.isEmpty() ? Map.of()
				: toEntityResponses(entityRepository.findByIdInAndActiveTrue(entityIds)).stream()
					.collect(Collectors.toMap(EntityResponse::id, Function.identity()));
		return competitions.stream()
			.map(competition -> new CompetitionEntitiesResponse(competition.id(), memberships.stream()
				.filter(m -> m.getCompetitionId().equals(competition.id()))
				.map(m -> entities.get(m.getEntityId()))
				.filter(Objects::nonNull)
				.sorted(Comparator.comparing(EntityResponse::name))
				.toList()))
			.toList();
	}

	/**
	 * Looks up active teams and players by id.
	 * @throws UnknownEntityException if any id is unknown or its entity is inactive
	 */
	@Transactional(readOnly = true)
	public List<EntityResponse> resolveActiveEntities(Collection<UUID> ids) {
		Set<UUID> requested = Set.copyOf(ids);
		if (requested.isEmpty()) {
			return List.of();
		}
		List<SportEntity> found = entityRepository.findByIdInAndActiveTrue(requested);
		if (found.size() != requested.size()) {
			Set<UUID> foundIds = found.stream().map(SportEntity::getId).collect(Collectors.toSet());
			throw new UnknownEntityException(requested.stream().filter(id -> !foundIds.contains(id)).toList());
		}
		return toEntityResponses(found);
	}

	/** The teams and players with these ids, active or not, ordered by name. */
	@Transactional(readOnly = true)
	public List<EntityResponse> findEntities(Collection<UUID> ids) {
		if (ids.isEmpty()) {
			return List.of();
		}
		return toEntityResponses(entityRepository.findAllById(ids));
	}

	/** Fills in the sport with one query for all the entities' sports. */
	private List<EntityResponse> toEntityResponses(List<SportEntity> entities) {
		Map<UUID, Sport> sports = sportsById(entities.stream().map(SportEntity::getSportId).collect(Collectors.toSet()));
		return entities.stream()
			.sorted(Comparator.comparing(SportEntity::getName))
			.map(e -> new EntityResponse(e.getId(), sports.get(e.getSportId()).getSlug(), e.getName(),
					e.getEntityType(), e.getCountry()))
			.toList();
	}

	/** Fills in the sport with one query for all the competitions' sports. */
	private List<CompetitionResponse> toResponses(List<Competition> competitions) {
		Map<UUID, Sport> sports = sportsById(
				competitions.stream().map(Competition::getSportId).collect(Collectors.toSet()));
		return competitions.stream()
			.sorted(Comparator.comparing((Competition c) -> sports.get(c.getSportId()).getName())
				.thenComparing(Competition::getName))
			.map(c -> new CompetitionResponse(c.getId(), sports.get(c.getSportId()).getSlug(), c.getSlug(), c.getName()))
			.toList();
	}

	private Map<UUID, Sport> sportsById(Set<UUID> ids) {
		return sportRepository.findAllById(ids).stream().collect(Collectors.toMap(Sport::getId, Function.identity()));
	}

}
