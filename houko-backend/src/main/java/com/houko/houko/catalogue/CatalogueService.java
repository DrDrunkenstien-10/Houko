package com.houko.houko.catalogue;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public API of the catalogue module. */
@Service
public class CatalogueService {

	private final SportRepository sportRepository;

	CatalogueService(SportRepository sportRepository) {
		this.sportRepository = sportRepository;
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

}
