package com.houko.houko.preference;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.houko.houko.catalogue.CatalogueService;
import com.houko.houko.catalogue.CompetitionResponse;
import com.houko.houko.catalogue.SportResponse;
import com.houko.houko.profile.ProfileService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The competitions a user follows. */
@Service
class UserCompetitionService {

	private final UserCompetitionRepository userCompetitionRepository;

	private final UserSportRepository userSportRepository;

	private final CatalogueService catalogueService;

	private final ProfileService profileService;

	UserCompetitionService(UserCompetitionRepository userCompetitionRepository,
			UserSportRepository userSportRepository, CatalogueService catalogueService,
			ProfileService profileService) {
		this.userCompetitionRepository = userCompetitionRepository;
		this.userSportRepository = userSportRepository;
		this.catalogueService = catalogueService;
		this.profileService = profileService;
	}

	@Transactional(readOnly = true)
	List<CompetitionResponse> getSelectedCompetitions(String userId) {
		return catalogueService.findCompetitions(userCompetitionRepository.findCompetitionIdsByUserId(userId));
	}

	/**
	 * Makes the given competitions the user's whole selection. Each must be active
	 * and in one of the user's selected sports. Competitions that stay selected
	 * keep their original selection time. Safe to repeat.
	 * @param ids at least one competition id; duplicates are ignored
	 */
	@Transactional
	List<CompetitionResponse> replaceSelectedCompetitions(String userId, Collection<UUID> ids) {
		List<CompetitionResponse> competitions = catalogueService.resolveActiveCompetitions(ids);
		profileService.lockExistingProfile(userId);

		Set<String> selectedSports = catalogueService.findSports(userSportRepository.findSportIdsByUserId(userId))
			.stream()
			.map(SportResponse::slug)
			.collect(Collectors.toSet());
		List<String> outside = competitions.stream()
			.filter(c -> !selectedSports.contains(c.sportSlug()))
			.map(CompetitionResponse::name)
			.toList();
		if (!outside.isEmpty()) {
			throw new CompetitionOutsideSelectedSportsException(outside);
		}

		List<UUID> competitionIds = competitions.stream().map(CompetitionResponse::id).toList();
		userCompetitionRepository.deleteAllExcept(userId, competitionIds);
		competitionIds.forEach(id -> userCompetitionRepository.insertIfAbsent(userId, id));
		return competitions;
	}

}
