package com.houko.houko.catalogue;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A league, championship or tournament. Read-only: the rows are seeded by
 * migration until a data provider supplies them. The sport is a plain id, not a
 * relation, so loading competitions never triggers a query per row.
 */
@Entity
@Table(name = "competitions")
class Competition {

	@Id
	private UUID id;

	@Column(name = "sport_id", nullable = false)
	private UUID sportId;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(nullable = false, length = 200)
	private String slug;

	@Column(columnDefinition = "text")
	private String description;

	@Column(name = "is_active", nullable = false)
	private boolean active;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Competition() {
	}

	UUID getId() {
		return id;
	}

	UUID getSportId() {
		return sportId;
	}

	String getName() {
		return name;
	}

	String getSlug() {
		return slug;
	}

}
