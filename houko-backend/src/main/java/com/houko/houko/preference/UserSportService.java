package com.houko.houko.preference;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.houko.houko.catalogue.CatalogueService;
import com.houko.houko.catalogue.CompetitionResponse;
import com.houko.houko.catalogue.EntityResponse;
import com.houko.houko.catalogue.SportResponse;
import com.houko.houko.profile.ProfileService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The sports a user follows. */
@Service
class UserSportService {

	private final UserSportRepository userSportRepository;

	private final UserCompetitionRepository userCompetitionRepository;

	private final UserFollowRepository userFollowRepository;

	private final CatalogueService catalogueService;

	private final ProfileService profileService;

	UserSportService(UserSportRepository userSportRepository, UserCompetitionRepository userCompetitionRepository,
			UserFollowRepository userFollowRepository, CatalogueService catalogueService,
			ProfileService profileService) {
		this.userSportRepository = userSportRepository;
		this.userCompetitionRepository = userCompetitionRepository;
		this.userFollowRepository = userFollowRepository;
		this.catalogueService = catalogueService;
		this.profileService = profileService;
	}

	@Transactional(readOnly = true)
	List<SportResponse> getSelectedSports(String userId) {
		return catalogueService.findSports(userSportRepository.findSportIdsByUserId(userId));
	}

	/**
	 * Makes the given sports the user's whole selection, and unfollows the
	 * competitions, teams and players in any sport it drops (the frontend warns
	 * the user first).
	 * Sports that stay selected keep their original selection time. Safe to repeat.
	 * @param slugs at least one active sport's slug; duplicates are ignored
	 */
	@Transactional
	List<SportResponse> replaceSelectedSports(String userId, Collection<String> slugs) {
		List<SportResponse> sports = catalogueService.resolveActiveSports(slugs);
		List<UUID> sportIds = sports.stream().map(SportResponse::id).toList();
		profileService.lockExistingProfile(userId);
		unfollowOutside(userId, sports.stream().map(SportResponse::slug).collect(Collectors.toSet()));
		userSportRepository.deleteAllExcept(userId, sportIds);
		sportIds.forEach(sportId -> userSportRepository.insertIfAbsent(userId, sportId));
		return catalogueService.findSports(sportIds);
	}

	private void unfollowOutside(String userId, Set<String> sportSlugs) {
		List<UUID> droppedCompetitions = catalogueService
			.findCompetitions(userCompetitionRepository.findCompetitionIdsByUserId(userId))
			.stream()
			.filter(c -> !sportSlugs.contains(c.sportSlug()))
			.map(CompetitionResponse::id)
			.toList();
		if (!droppedCompetitions.isEmpty()) {
			userCompetitionRepository.deleteSome(userId, droppedCompetitions);
		}

		List<UUID> droppedEntities = catalogueService.findEntities(userFollowRepository.findEntityIdsByUserId(userId))
			.stream()
			.filter(e -> !sportSlugs.contains(e.sportSlug()))
			.map(EntityResponse::id)
			.toList();
		if (!droppedEntities.isEmpty()) {
			userFollowRepository.deleteSome(userId, droppedEntities);
		}
	}

}
