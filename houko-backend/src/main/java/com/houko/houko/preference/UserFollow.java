package com.houko.houko.preference;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** A team or player a user follows. Rows are written only through {@link UserFollowRepository}'s native queries. */
@Entity
@Table(name = "user_follows")
@IdClass(UserFollow.Key.class)
class UserFollow {

	@Id
	@Column(name = "user_id", columnDefinition = "text")
	private String userId;

	@Id
	@Column(name = "entity_id")
	private UUID entityId;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected UserFollow() {
	}

	record Key(String userId, UUID entityId) implements Serializable {
	}

}
