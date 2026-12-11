package com.houko.houko.profile;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Application-specific data for a Clerk user. Rows are written only through
 * {@link ProfileRepository}'s native queries, so this entity is read-only.
 */
@Entity
@Table(name = "profiles")
class Profile {

	@Id
	@Column(columnDefinition = "text")
	private String id;

	@Column(name = "display_name", length = 150)
	private String displayName;

	@Column(nullable = false, length = 100)
	private String timezone;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Profile() {
	}

	String getId() {
		return id;
	}

	String getDisplayName() {
		return displayName;
	}

	String getTimezone() {
		return timezone;
	}

	Instant getCreatedAt() {
		return createdAt;
	}

	Instant getUpdatedAt() {
		return updatedAt;
	}

}
