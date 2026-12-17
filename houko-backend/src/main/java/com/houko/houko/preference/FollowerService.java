package com.houko.houko.preference;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Who follows what: the preference module's public API for other modules. */
@Service
public class FollowerService {

	private final UserCompetitionRepository userCompetitionRepository;

	private final UserFollowRepository userFollowRepository;

	FollowerService(UserCompetitionRepository userCompetitionRepository, UserFollowRepository userFollowRepository) {
		this.userCompetitionRepository = userCompetitionRepository;
		this.userFollowRepository = userFollowRepository;
	}

	/** Ids of the users who follow the competition. */
	@Transactional(readOnly = true)
	public Set<String> findCompetitionFollowers(UUID competitionId) {
		return userCompetitionRepository.findUserIdsByCompetitionId(competitionId);
	}

	/** Ids of the users who follow at least one of the teams or players. */
	@Transactional(readOnly = true)
	public Set<String> findEntityFollowers(Collection<UUID> entityIds) {
		return entityIds.isEmpty() ? Set.of() : userFollowRepository.findUserIdsByEntityIds(entityIds);
	}

}
