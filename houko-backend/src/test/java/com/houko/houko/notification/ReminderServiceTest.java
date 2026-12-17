package com.houko.houko.notification;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.houko.houko.notification.PushSender.Outcome;
import com.houko.houko.profile.ProfileService;
import com.houko.houko.support.IntegrationTest;
import com.houko.houko.support.PushKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

import static com.houko.houko.support.EventFixture.deleteEvents;
import static com.houko.houko.support.EventFixture.insertEvent;
import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@Import(ReminderServiceTest.FakePushConfig.class)
class ReminderServiceTest {

	private static final String USER = "user_remind";

	private static final String OTHER = "user_other";

	/** When the match starts; runs happen relative to it. */
	private static final Instant START = Instant.parse("2027-03-01T15:00:00Z");

	private static final Instant HOUR_BEFORE = START.minus(Duration.ofHours(1));

	private static final Instant DAY_BEFORE = START.minus(Duration.ofHours(24));

	@Autowired
	ReminderService reminderService;

	@Autowired
	ReminderJobService jobService;

	@Autowired
	ProfileService profileService;

	@Autowired
	FakePushSender push;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void setUp() {
		cleanUp();
		push.reset();
		for (String user : List.of(USER, OTHER)) {
			profileService.upsertFromClerk(user, user, null);
			addDevice(user, user + "-phone");
		}
	}

	@AfterEach
	void cleanUp() {
		deleteEvents(jdbc);
		jdbc.update("DELETE FROM profiles");
		jdbc.update("DELETE FROM deleted_users");
	}

	@Test
	void sendsEachReminderOnceAtItsTime() {
		UUID event = match();
		followCompetition(USER, "la-liga");

		run(DAY_BEFORE.minusSeconds(1));
		assertThat(push.sent).isEmpty();

		run(DAY_BEFORE);
		run(DAY_BEFORE.plusSeconds(60));
		assertThat(push.endpoints()).containsExactly(USER + "-phone");

		run(HOUR_BEFORE.minusSeconds(1));
		assertThat(push.sent).hasSize(1);

		run(HOUR_BEFORE);
		run(HOUR_BEFORE.plusSeconds(60));
		assertThat(push.endpoints()).containsExactly(USER + "-phone", USER + "-phone");

		Sent last = push.sent.get(1);
		assertThat(last.payload()).contains("\"title\":\"Barcelona vs Real Madrid\"")
			.contains("\"competition\":\"La Liga\"")
			.contains("\"startTime\":\"2027-03-01T15:00:00Z\"")
			.contains("\"eventId\":\"" + event + "\"");
		assertThat(last.ttl()).isEqualTo(Duration.ofHours(1));
		assertThat(last.topic()).hasSize(32);
		assertThat(jdbc.queryForList("SELECT notification_type FROM notification_history ORDER BY created_at", String.class))
			.containsExactly("REMINDER_24H", "REMINDER_1H");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_history WHERE sent_at IS NULL", Integer.class))
			.isZero();
	}

	@Test
	void concurrentRunsSendOnce() throws Exception {
		for (int i = 0; i < 30; i++) {
			insertEvent(jdbc, "la-liga", "MATCH", "Match " + i, START);
		}
		followCompetition(USER, "la-liga");
		followCompetition(OTHER, "la-liga");

		ExecutorService pool = Executors.newFixedThreadPool(4);
		try {
			CountDownLatch start = new CountDownLatch(1);
			List<? extends Future<?>> runs = java.util.stream.IntStream.range(0, 4).mapToObj(i -> pool.submit(() -> {
				start.await();
				run(HOUR_BEFORE);
				return null;
			})).toList();
			start.countDown();
			for (Future<?> run : runs) {
				run.get();
			}
		}
		finally {
			pool.shutdownNow();
		}

		assertThat(push.sent).hasSize(60);
		assertThat(push.sent.stream().map(s -> s.endpoint() + s.topic()).distinct()).hasSize(60);
	}

	@Test
	void followingTheCompetitionAndBothTeamsGivesOneReminder() {
		match();
		followCompetition(USER, "la-liga");
		followEntity(USER, "Barcelona");
		followEntity(USER, "Real Madrid");

		run(HOUR_BEFORE);

		assertThat(push.sent).hasSize(1);
	}

	@Test
	void followingATeamCoversCompetitionsTheUserDoesNotFollow() {
		match();
		followEntity(USER, "Barcelona");
		followEntity(OTHER, "Arsenal");

		run(HOUR_BEFORE);

		assertThat(push.endpoints()).containsExactly(USER + "-phone");
	}

	@ParameterizedTest
	@CsvSource({ "MATCH,true,true", "QUALIFYING,true,true", "SPRINT,true,true", "RACE,true,true", "ROUND,true,true",
			"GAME,false,true", "PRACTICE,false,false", "SERIES,false,false", "TOURNAMENT,false,false",
			"SOMETHING_NEW,false,false" })
	void remindsOnlyOfKeyEventTypes(String type, boolean competitionFollower, boolean participantFollower) {
		insertEvent(jdbc, "candidates-tournament", type, "Event", START, "Hikaru Nakamura");
		followCompetition(USER, "candidates-tournament");
		followEntity(OTHER, "Hikaru Nakamura");

		run(HOUR_BEFORE);

		assertThat(push.endpoints().contains(USER + "-phone")).isEqualTo(competitionFollower);
		assertThat(push.endpoints().contains(OTHER + "-phone")).isEqualTo(participantFollower);
	}

	@Test
	void usesTheNewTimeOfAMovedEvent() {
		UUID event = match();
		followCompetition(USER, "la-liga");
		Instant later = START.plus(Duration.ofHours(3));
		moveTo(event, later);

		run(HOUR_BEFORE);
		assertThat(push.sent).isEmpty();

		run(later.minus(Duration.ofHours(1)));
		assertThat(push.sent).hasSize(1);
		assertThat(push.sent.get(0).payload()).contains("2027-03-01T18:00:00Z");

		Instant earlier = START.minus(Duration.ofHours(2));
		UUID other = insertEvent(jdbc, "la-liga", "MATCH", "Moved earlier", START);
		moveTo(other, earlier);
		run(earlier.minus(Duration.ofHours(1)));
		assertThat(push.sent).hasSize(2);
	}

	@Test
	void jobOfAnEventMovedBeforeSendingIsCancelledAndSentAtTheNewTime() {
		UUID event = match();
		followCompetition(USER, "la-liga");
		jobService.scheduleDue(HOUR_BEFORE);
		moveTo(event, START.plus(Duration.ofHours(2)));

		run(HOUR_BEFORE);
		assertThat(push.sent).isEmpty();
		assertThat(jobStatus()).isEqualTo("CANCELLED");

		run(HOUR_BEFORE.plus(Duration.ofHours(2)));
		assertThat(push.sent).hasSize(1);
		assertThat(jobStatus()).isEqualTo("SENT");
	}

	@ParameterizedTest
	@ValueSource(strings = { "POSTPONED", "CANCELLED", "ABANDONED", "LIVE", "COMPLETED", "UNKNOWN" })
	void sendsNothingUnlessStillUpcomingAndRecoversIfReinstated(String status) {
		UUID event = match();
		followCompetition(USER, "la-liga");
		jobService.scheduleDue(HOUR_BEFORE);
		jdbc.update("UPDATE events SET status = ? WHERE id = ?", status, event);

		run(HOUR_BEFORE);
		assertThat(push.sent).isEmpty();
		assertThat(jobStatus()).isEqualTo("CANCELLED");

		jdbc.update("UPDATE events SET status = 'SCHEDULED' WHERE id = ?", event);
		run(HOUR_BEFORE.plusSeconds(60));
		assertThat(push.sent).hasSize(1);
	}

	@Test
	void respectsEachSwitch() {
		match();
		followCompetition(USER, "la-liga");

		preferences(false, true, true);
		run(DAY_BEFORE);
		run(HOUR_BEFORE);
		assertThat(push.sent).isEmpty();

		preferences(true, false, true);
		run(HOUR_BEFORE);
		assertThat(push.sent).isEmpty();

		preferences(true, true, false);
		run(DAY_BEFORE);
		assertThat(push.sent).isEmpty();
		run(HOUR_BEFORE);
		assertThat(push.sent).hasSize(1);
	}

	@Test
	void rechecksPreferencesAndFollowsBeforeSending() {
		match();
		followCompetition(USER, "la-liga");
		followCompetition(OTHER, "la-liga");
		jobService.scheduleDue(HOUR_BEFORE);

		preferences(true, false, true);
		jdbc.update("DELETE FROM user_competitions WHERE user_id = ?", OTHER);
		run(HOUR_BEFORE);

		assertThat(push.sent).isEmpty();
		assertThat(jdbc.queryForList("SELECT DISTINCT status FROM notification_jobs", String.class))
			.containsExactly("CANCELLED");
	}

	@Test
	void skipsRemindersThatAreTooLate() {
		match();
		followCompetition(USER, "la-liga");

		run(HOUR_BEFORE.plus(Duration.ofMinutes(30)));
		assertThat(push.sent).isEmpty();

		run(HOUR_BEFORE.plus(Duration.ofMinutes(29)));
		assertThat(push.sent).hasSize(1);
	}

	@Test
	void retriesATransientFailureOnTheNextRun() {
		match();
		followCompetition(USER, "la-liga");
		push.outcomes.put(USER + "-phone", Outcome.TRANSIENT);

		run(HOUR_BEFORE);
		assertThat(push.sent).hasSize(1);
		assertThat(jobStatus()).isEqualTo("PENDING");
		assertThat(historyCount()).isZero();

		push.outcomes.clear();
		run(HOUR_BEFORE.plusSeconds(60));
		run(HOUR_BEFORE.plusSeconds(120));
		assertThat(push.sent).hasSize(2);
		assertThat(jobStatus()).isEqualTo("SENT");
	}

	@Test
	void givesUpOnTransientFailuresWhenTooLate() {
		match();
		followCompetition(USER, "la-liga");
		push.outcomes.put(USER + "-phone", Outcome.TRANSIENT);

		run(HOUR_BEFORE.plus(Duration.ofMinutes(29)));

		assertThat(jobStatus()).isEqualTo("FAILED");
		assertThat(jdbc.queryForMap("SELECT delivery_status, sent_at, error_message FROM notification_history"))
			.containsEntry("delivery_status", "FAILED")
			.containsEntry("sent_at", null)
			.containsEntry("error_message", "TRANSIENT");
	}

	@Test
	void deactivatesAGoneDeviceAndKeepsTheWorkingOne() {
		match();
		followCompetition(USER, "la-liga");
		addDevice(USER, "old-laptop");
		push.outcomes.put("old-laptop", Outcome.GONE);

		run(DAY_BEFORE);
		assertThat(push.endpoints()).containsExactlyInAnyOrder(USER + "-phone", "old-laptop");
		assertThat(jobStatus()).isEqualTo("SENT");

		push.sent.clear();
		run(HOUR_BEFORE);
		assertThat(push.endpoints()).containsExactly(USER + "-phone");
	}

	@Test
	void oneWorkingDeviceIsEnoughSoItIsNeverSentTwiceThere() {
		match();
		followCompetition(USER, "la-liga");
		addDevice(USER, "laptop");
		push.outcomes.put("laptop", Outcome.TRANSIENT);

		run(HOUR_BEFORE);
		run(HOUR_BEFORE.plusSeconds(60));

		assertThat(push.endpoints()).containsExactlyInAnyOrder(USER + "-phone", "laptop");
		assertThat(jobStatus()).isEqualTo("SENT");
	}

	@Test
	void failsWithoutRetryWhenEveryDeviceRejects() {
		match();
		followCompetition(USER, "la-liga");
		push.outcomes.put(USER + "-phone", Outcome.REJECTED);

		run(HOUR_BEFORE);
		run(HOUR_BEFORE.plusSeconds(60));

		assertThat(push.sent).hasSize(1);
		assertThat(jobStatus()).isEqualTo("FAILED");
	}

	@Test
	void doesNotResendAJobInterruptedWhileSending() {
		match();
		followCompetition(USER, "la-liga");
		jobService.scheduleDue(HOUR_BEFORE);
		jobService.claim(HOUR_BEFORE, 10);

		run(HOUR_BEFORE.plusSeconds(60));
		assertThat(jobStatus()).isEqualTo("PROCESSING");

		jdbc.update("UPDATE notification_jobs SET updated_at = NOW() - INTERVAL '11 minutes'");
		run(HOUR_BEFORE.plusSeconds(120));

		assertThat(push.sent).isEmpty();
		assertThat(jobStatus()).isEqualTo("FAILED");
		assertThat(historyCount()).isEqualTo(1);
	}

	@Test
	void createsNoJobForAUserWithoutAnActiveDevice() {
		match();
		followCompetition(USER, "la-liga");
		jdbc.update("UPDATE push_subscriptions SET is_active = FALSE WHERE user_id = ?", USER);

		run(HOUR_BEFORE);

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_jobs", Integer.class)).isZero();
	}

	@Test
	void userDeletionRemovesNotificationDataButKeepsEvents() {
		match();
		followCompetition(USER, "la-liga");
		run(HOUR_BEFORE);
		assertThat(historyCount()).isEqualTo(1);

		profileService.deleteFromClerk(USER);

		assertThat(historyCount()).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_jobs", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM events", Integer.class)).isEqualTo(1);
	}

	private UUID match() {
		return insertEvent(jdbc, "la-liga", "MATCH", "Barcelona vs Real Madrid", START, "Barcelona", "Real Madrid");
	}

	private void run(Instant now) {
		reminderService.run(now);
	}

	private void moveTo(UUID event, Instant start) {
		jdbc.update("UPDATE events SET start_time = ? WHERE id = ?", java.sql.Timestamp.from(start), event);
	}

	private void preferences(boolean push, boolean reminder1h, boolean reminder24h) {
		jdbc.update("""
				UPDATE user_notification_preferences
				SET push_enabled = ?, reminder_1h_enabled = ?, reminder_24h_enabled = ? WHERE user_id = ?
				""", push, reminder1h, reminder24h, USER);
	}

	private void followCompetition(String user, String slug) {
		jdbc.update("INSERT INTO user_competitions (user_id, competition_id) SELECT ?, id FROM competitions WHERE slug = ?",
				user, slug);
	}

	private void followEntity(String user, String name) {
		jdbc.update("INSERT INTO user_follows (user_id, entity_id) SELECT ?, id FROM entities WHERE name = ?", user, name);
	}

	private void addDevice(String user, String endpoint) {
		jdbc.update("""
				INSERT INTO push_subscriptions (user_id, endpoint, subscription_data)
				VALUES (?, ?, jsonb_build_object('p256dh', ?::text, 'auth', ?::text))
				""", user, endpoint, PushKeys.P256DH, PushKeys.AUTH);
	}

	private String jobStatus() {
		return jdbc.queryForObject("SELECT status FROM notification_jobs", String.class);
	}

	private int historyCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM notification_history", Integer.class);
	}

	record Sent(String endpoint, String payload, String topic, Duration ttl) {
	}

	/** Records messages instead of sending them; every endpoint works unless given another outcome. */
	static class FakePushSender implements PushSender {

		final List<Sent> sent = new CopyOnWriteArrayList<>();

		final Map<String, Outcome> outcomes = new ConcurrentHashMap<>();

		@Override
		public Result send(Target target, String payload, String topic, Duration ttl) {
			assertThat(target.p256dh()).isEqualTo(PushKeys.P256DH);
			assertThat(target.auth()).isEqualTo(PushKeys.AUTH);
			sent.add(new Sent(target.endpoint(), payload, topic, ttl));
			Outcome outcome = outcomes.getOrDefault(target.endpoint(), Outcome.DELIVERED);
			return new Result(outcome, outcome.name());
		}

		List<String> endpoints() {
			return sent.stream().map(Sent::endpoint).toList();
		}

		void reset() {
			sent.clear();
			outcomes.clear();
		}

	}

	@TestConfiguration(proxyBeanMethods = false)
	static class FakePushConfig {

		@Bean
		@Primary
		FakePushSender fakePushSender() {
			return new FakePushSender();
		}

	}

}
