package com.houko.houko.catalogue;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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

	CatalogueService(SportRepository sportRepository, CompetitionRepository competitionRepository) {
		this.sportRepository = sportRepository;
		this.competitionRepository = competitionRepository;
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

	/** Fills in the sport with one query for all the competitions' sports. */
	private List<CompetitionResponse> toResponses(List<Competition> competitions) {
		Set<UUID> sportIds = competitions.stream().map(Competition::getSportId).collect(Collectors.toSet());
		Map<UUID, Sport> sports = sportRepository.findAllById(sportIds)
			.stream()
			.collect(Collectors.toMap(Sport::getId, Function.identity()));
		return competitions.stream()
			.sorted(Comparator.comparing((Competition c) -> sports.get(c.getSportId()).getName())
				.thenComparing(Competition::getName))
			.map(c -> new CompetitionResponse(c.getId(), sports.get(c.getSportId()).getSlug(), c.getSlug(), c.getName()))
			.toList();
	}

}
