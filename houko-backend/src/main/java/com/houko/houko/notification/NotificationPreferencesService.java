package com.houko.houko.notification;

import com.houko.houko.profile.ProfileNotFoundException;
import com.houko.houko.profile.ProfileSaved;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A user's reminder switches. Every profile has a row, created with it. */
@Service
class NotificationPreferencesService {

	private final NotificationPreferencesRepository repository;

	NotificationPreferencesService(NotificationPreferencesRepository repository) {
		this.repository = repository;
	}

	/** Runs in the transaction that saved the profile, so a profile never exists without preferences. */
	@EventListener
	@Transactional
	public void createDefaults(ProfileSaved event) {
		repository.insertDefaultsIfAbsent(event.userId());
	}

	@Transactional(readOnly = true)
	NotificationPreferencesDto get(String userId) {
		return repository.findById(userId)
			.map(NotificationPreferencesDto::from)
			.orElseThrow(ProfileNotFoundException::new);
	}

	@Transactional
	NotificationPreferencesDto update(String userId, NotificationPreferencesDto preferences) {
		int updated = repository.update(userId, preferences.pushEnabled(), preferences.reminder1hEnabled(),
				preferences.reminder24hEnabled());
		if (updated == 0) {
			throw new ProfileNotFoundException();
		}
		return preferences;
	}

}
