package com.houko.houko.profile;

/**
 * Published when a Clerk event has been handled and the profile exists, inside
 * the same transaction. It can repeat for one user, so listeners must be
 * idempotent.
 */
public record ProfileSaved(String userId) {
}
