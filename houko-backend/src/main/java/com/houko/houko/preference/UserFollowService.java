package com.houko.houko.preference;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.houko.houko.catalogue.CatalogueService;
import com.houko.houko.catalogue.EntityResponse;
import com.houko.houko.catalogue.SportResponse;
import com.houko.houko.profile.ProfileService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The teams and players a user follows. Following is global: it covers the
 * entity in every competition, and unfollowing a competition leaves it alone.
 */
@Service
class UserFollowService {

	private final UserFollowRepository userFollowRepository;

	private final UserSportRepository userSportRepository;

	private final CatalogueService catalogueService;

	private final ProfileService profileService;

	UserFollowService(UserFollowRepository userFollowRepository, UserSportRepository userSportRepository,
			CatalogueService catalogueService, ProfileService profileService) {
		this.userFollowRepository = userFollowRepository;
		this.userSportRepository = userSportRepository;
		this.catalogueService = catalogueService;
		this.profileService = profileService;
	}

	@Transactional(readOnly = true)
	List<EntityResponse> getFollows(String userId) {
		return catalogueService.findEntities(userFollowRepository.findEntityIdsByUserId(userId));
	}

	/**
	 * Makes the given teams and players the user's whole follow list; an empty
	 * list unfollows them all. Each must be active and in one of the user's
	 * selected sports. Follows that stay keep their original time. Safe to repeat.
	 * @param ids duplicates are ignored
	 */
	@Transactional
	List<EntityResponse> replaceFollows(String userId, Collection<UUID> ids) {
		List<EntityResponse> entities = catalogueService.resolveActiveEntities(ids);
		profileService.lockExistingProfile(userId);

		Set<String> selectedSports = catalogueService.findSports(userSportRepository.findSportIdsByUserId(userId))
			.stream()
			.map(SportResponse::slug)
			.collect(Collectors.toSet());
		List<String> outside = entities.stream()
			.filter(e -> !selectedSports.contains(e.sportSlug()))
			.map(EntityResponse::name)
			.toList();
		if (!outside.isEmpty()) {
			throw new EntityOutsideSelectedSportsException(outside);
		}

		List<UUID> entityIds = entities.stream().map(EntityResponse::id).toList();
		if (entityIds.isEmpty()) {
			userFollowRepository.deleteAllOf(userId);
		}
		else {
			userFollowRepository.deleteAllExcept(userId, entityIds);
			entityIds.forEach(id -> userFollowRepository.insertIfAbsent(userId, id));
		}
		return entities;
	}

}
