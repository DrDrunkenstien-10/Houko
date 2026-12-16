package com.houko.houko.catalogue;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A team or individual participant (the {@code entities} table; named so it
 * doesn't clash with JPA's {@code @Entity}). Read-only: rows are seeded until a
 * data provider supplies them. {@code metadata} isn't mapped because nothing
 * reads it yet.
 */
@Entity
@Table(name = "entities")
class SportEntity {

	@Id
	private UUID id;

	@Column(name = "sport_id", nullable = false)
	private UUID sportId;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(name = "entity_type", nullable = false, length = 20)
	private String entityType;

	@Column(length = 100)
	private String country;

	@Column(name = "is_active", nullable = false)
	private boolean active;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected SportEntity() {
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

	String getEntityType() {
		return entityType;
	}

	String getCountry() {
		return country;
	}

}
