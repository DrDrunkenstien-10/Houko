package com.houko.houko.preference;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** A competition a user follows. Rows are written only through {@link UserCompetitionRepository}'s native queries. */
@Entity
@Table(name = "user_competitions")
@IdClass(UserCompetition.Key.class)
class UserCompetition {

	@Id
	@Column(name = "user_id", columnDefinition = "text")
	private String userId;

	@Id
	@Column(name = "competition_id")
	private UUID competitionId;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected UserCompetition() {
	}

	record Key(String userId, UUID competitionId) implements Serializable {
	}

}
