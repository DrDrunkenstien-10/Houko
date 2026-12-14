package com.houko.houko.preference;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** A sport a user follows. Rows are written only through {@link UserSportRepository}'s native queries. */
@Entity
@Table(name = "user_sports")
@IdClass(UserSport.Key.class)
class UserSport {

	@Id
	@Column(name = "user_id", columnDefinition = "text")
	private String userId;

	@Id
	@Column(name = "sport_id")
	private UUID sportId;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected UserSport() {
	}

	record Key(String userId, UUID sportId) implements Serializable {
	}

}
