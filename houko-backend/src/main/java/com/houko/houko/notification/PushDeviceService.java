package com.houko.houko.notification;

import com.houko.houko.profile.ProfileService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The browsers that receive a user's reminders. */
@Service
class PushDeviceService {

	private final PushDeviceRepository repository;

	private final ProfileService profileService;

	PushDeviceService(PushDeviceRepository repository, ProfileService profileService) {
		this.repository = repository;
		this.profileService = profileService;
	}

	/**
	 * Registers a browser for the user. On a shared browser the latest user to
	 * sign in takes it over, so nobody sees someone else's reminders. Safe to repeat.
	 */
	@Transactional
	void register(String userId, PushSubscriptionRequest request) {
		PushSubscriptionValidator.validate(request);
		profileService.lockExistingProfile(userId);
		repository.upsert(userId, request.endpoint(), request.keys().p256dh(), request.keys().auth());
	}

}
