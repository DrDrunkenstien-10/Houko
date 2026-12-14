package com.houko.houko.preference;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.houko.houko.catalogue.CatalogueService;
import com.houko.houko.catalogue.SportResponse;
import com.houko.houko.profile.ProfileService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The sports a user follows. */
@Service
class UserSportService {

	private final UserSportRepository userSportRepository;

	private final CatalogueService catalogueService;

	private final ProfileService profileService;

	UserSportService(UserSportRepository userSportRepository, CatalogueService catalogueService,
			ProfileService profileService) {
		this.userSportRepository = userSportRepository;
		this.catalogueService = catalogueService;
		this.profileService = profileService;
	}

	@Transactional(readOnly = true)
	List<SportResponse> getSelectedSports(String userId) {
		return catalogueService.findSports(userSportRepository.findSportIdsByUserId(userId));
	}

	/**
	 * Makes the given sports the user's whole selection. Sports that stay
	 * selected keep their original selection time. Safe to repeat.
	 * @param slugs at least one active sport's slug; duplicates are ignored
	 */
	@Transactional
	List<SportResponse> replaceSelectedSports(String userId, Collection<String> slugs) {
		List<UUID> sportIds = catalogueService.resolveActiveSports(slugs).stream().map(SportResponse::id).toList();
		profileService.lockExistingProfile(userId);
		userSportRepository.deleteAllExcept(userId, sportIds);
		sportIds.forEach(sportId -> userSportRepository.insertIfAbsent(userId, sportId));
		return catalogueService.findSports(sportIds);
	}

}
