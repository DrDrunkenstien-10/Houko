package com.houko.houko.profile;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public API of the profile module. */
@Service
public class ProfileService {

	private final ProfileRepository profileRepository;

	ProfileService(ProfileRepository profileRepository) {
		this.profileRepository = profileRepository;
	}

	@Transactional(readOnly = true)
	public ProfileResponse getProfile(String userId) {
		return profileRepository.findById(userId)
			.map(ProfileResponse::from)
			.orElseThrow(ProfileNotFoundException::new);
	}

	/**
	 * Takes the per-user write lock for the caller's transaction, which webhooks
	 * also take, so a concurrent deletion or another write for the same user
	 * waits until it commits. Call it inside a transaction.
	 * @throws ProfileNotFoundException if the profile doesn't exist
	 */
	@Transactional
	public void lockExistingProfile(String userId) {
		profileRepository.lockUser(userId);
		if (!profileRepository.existsById(userId)) {
			throw new ProfileNotFoundException();
		}
	}

	/**
	 * Creates or updates the profile. Does nothing if the user was already deleted
	 * or the profile already reflects a newer Clerk event.
	 * @param clerkUpdatedAt the user's {@code updated_at} from the Clerk event, or null if absent
	 */
	@Transactional
	public void upsertFromClerk(String userId, String displayName, Instant clerkUpdatedAt) {
		profileRepository.lockUser(userId);
		profileRepository.upsertUnlessDeletedOrStale(userId, displayName, clerkUpdatedAt);
	}

	/**
	 * Removes the profile and remembers the deletion, so late or out-of-order
	 * webhooks can't recreate it. Safe to repeat.
	 */
	@Transactional
	public void deleteFromClerk(String userId) {
		profileRepository.lockUser(userId);
		profileRepository.recordDeletion(userId);
		profileRepository.deleteIfExists(userId);
	}

}
