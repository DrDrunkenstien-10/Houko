package com.houko.houko.notification;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A browser that receives a user's reminders. Rows are written only through {@link PushDeviceRepository}'s native queries. */
@Entity
@Table(name = "push_subscriptions")
class PushDevice {

	@Id
	private UUID id;

	@Column(name = "user_id", nullable = false, columnDefinition = "text")
	private String userId;

	@Column(name = "is_active", nullable = false)
	private boolean active;

	protected PushDevice() {
	}

}
