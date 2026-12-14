package com.houko.houko.catalogue;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A supported sport. The rows are seeded by migration, so this entity is read-only. */
@Entity
@Table(name = "sports")
class Sport {

	@Id
	private UUID id;

	@Column(nullable = false, length = 100)
	private String name;

	@Column(nullable = false, length = 100)
	private String slug;

	@Column(name = "is_active", nullable = false)
	private boolean active;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected Sport() {
	}

	UUID getId() {
		return id;
	}

	String getName() {
		return name;
	}

	String getSlug() {
		return slug;
	}

}
