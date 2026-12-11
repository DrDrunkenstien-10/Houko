# **Houko**

## **Product Requirements Document (PRD)**

**Version:** 1.0  
**Status:** MVP Scope Defined  
**Product Type:** Personalized Multi-Sport Tracking Application  
**Initial Platform:** Responsive Web Application / PWA

---

# **1\. Product Overview**

## **1.1 Product Vision**

Houko is a personalized multi-sport tracking application that allows users to follow their favourite sports, competitions, teams and individual players in one place.

The application aims to eliminate the need to visit multiple websites or applications to check upcoming schedules, live scores, match results and competition standings.

Users configure their interests once, and the application provides relevant sports information through a personalized dashboard and configurable push notifications.

## **1.2 Problem Statement**

People who follow multiple sports often face the following problems:

* Sports information is distributed across multiple applications and websites.  
* Remembering upcoming match and tournament schedules is difficult.  
* Users must repeatedly search for schedules, results and standings.  
* Most sports applications primarily focus on one sport.  
* Existing applications may provide more information than users actually want.

## **1.3 Proposed Solution**

Build a single application where users can:

* Select the sports they follow.  
* Select relevant competitions.  
* Follow specific teams or individual players.  
* Receive reminders before upcoming events.  
* View upcoming events, live scores, recent results and competition standings in one dashboard.

The application will prioritize personalization and simplicity.

## **1.4 Target Users**

Sports enthusiasts who follow one or more sports and want a centralized platform for tracking their interests.

Initial supported sports:

1. Cricket  
2. Football  
3. Formula 1  
4. Chess

---

# **2\. MVP Scope**

The MVP will contain seven functional modules:

1. User Authentication  
2. Sports Selection  
3. Competition Selection  
4. Team / Player Selection  
5. Event Reminders  
6. Dashboard  
7. Settings

Detailed event pages and advanced sports statistics are outside the initial MVP scope.

---

# **3\. Functional Requirements**

## **3.1 User Authentication**

Users must be able to create and manage their accounts.

### **Features**

* User registration.  
* User login.  
* User logout.  
* Forgot password.  
* Password reset.  
* Delete account.

### **Requirements**

* Users must register before accessing personalized features.  
* Authentication must be secure.  
* Password reset must use a secure verification mechanism.  
* Account deletion must remove the user's account and associated personal data, subject to applicable retention requirements.  
* Logged-out users must not be able to access authenticated features.

## **3.2 Sports Selection**

Users must be able to select the sports they are interested in.

### **Supported sports**

* Cricket  
* Football  
* Formula 1  
* Chess

### **Requirements**

* Users can select multiple sports.  
* Users can change their selections later.  
* Competitions displayed in subsequent steps must depend on selected sports.  
* Removing a sport should prompt the user to review associated competition and team/player preferences.

## **3.3 Competition Selection**

Users must be able to select competitions within their chosen sports.

### **Examples**

**Cricket**

* Indian Premier League (IPL)  
* ICC Cricket World Cup  
* International Cricket  
* Other supported tournaments and series.

**Football**

* Premier League  
* La Liga  
* UEFA Champions League  
* Other supported leagues and competitions.

**Formula 1**

* Formula 1 World Championship season.

**Chess**

* World Chess Championship  
* Candidates Tournament  
* Other supported tournaments.

### **Requirements**

* Display competitions based on selected sports.  
* Allow multiple competition selections.  
* Users can add or remove competitions later.  
* Each competition must be associated with its respective sport.  
* Competition availability depends on the selected sports data provider.

## **3.4 Team / Player Selection**

Users can optionally follow specific teams or individual players within their selected competitions.

### **Examples**

**Cricket**

* India  
* Australia  
* Mumbai Indians  
* Royal Challengers Bengaluru

**Football**

* Barcelona  
* Real Madrid  
* Manchester City  
* Arsenal

**Formula 1**

* Max Verstappen  
* Lewis Hamilton  
* Charles Leclerc

**Chess**

* Magnus Carlsen  
* Hikaru Nakamura  
* Other supported players.

### **Requirements**

* Display teams or individuals based on selected competitions.  
* Allow users to follow multiple teams or players.  
* Allow users to modify their selections later.  
* This step must be optional.  
* Users can follow an entire competition without selecting any team or player.

### **Important Behaviour**

Following a competition automatically provides competition-level information, including fixtures, results and standings.

Following a specific team or player additionally enables personalized tracking and notifications for that entity.

The application must avoid duplicate events when an event matches multiple followed preferences.

## **3.5 Event Reminders**

Users must receive push notifications before upcoming events.

### **Supported reminder timings**

* 1 hour before an event.  
* 24 hours before an event.

### **Default configuration**

Both reminder timings are enabled by default.

### **User controls**

* Enable or disable all push notifications.  
* Enable or disable 1-hour reminders.  
* Enable or disable 24-hour reminders.

### **Requirements**

* Notifications must respect user preferences.  
* Notifications must use the event's latest available scheduled time.  
* Notifications must account for changes to event schedules.  
* Postponed or cancelled events must not trigger outdated reminders.  
* Duplicate notifications must be prevented.  
* Notification scheduling must account for the user's timezone.  
* Push notifications are the only supported notification channel in MVP.

## **3.6 Dashboard**

The dashboard is the primary screen after login.

Its purpose is to show relevant information from the user's followed sports, competitions and teams/players.

The dashboard contains four sections.

### **A. Upcoming Events**

Display upcoming events scheduled within the next seven days.

Requirements:

* Include events from followed competitions and followed teams/players.  
* Sort events chronologically.  
* Display event name, competition, date and time.  
* Display event times in the user's local timezone.  
* Provide a View All option to access all scheduled upcoming events beyond seven days.  
* Clicking an event does not need to open a detailed event page in MVP.

### **B. Live Events**

Display all currently ongoing events matching the user's followed preferences.

Requirements:

* Display available live scores and relevant event information.  
* Automatically refresh live information.  
* Display event status.  
* Show the last-updated timestamp where relevant.  
* Provide manual refresh.

### **C. Recent Results**

Display completed events from the last seven days.

Requirements:

* Include results from followed competitions and followed teams/players.  
* Sort by completion date, newest first.  
* Display event names, scores/results and status.  
* Provide manual refresh.

### **D. Competition Standings**

Display standings for all followed competitions.

Requirements:

* Show the appropriate standings format for each sport.  
* Display all followed competitions, not just one selected competition.  
* Allow users to identify which competition each standings table belongs to.

Examples:

* Football: League standings.  
* Cricket: Tournament points tables.  
* Formula 1: Driver and constructor standings.  
* Chess: Tournament standings.

### **General Dashboard Requirements**

* Allow filtering dashboard information by sport.  
* Provide appropriate empty states.  
* Avoid duplicate events.  
* Display useful loading and error states.  
* Support manual data refresh.  
* Display data freshness information where relevant.  
* Present dates and times using the user's local settings.

## **3.7 Settings**

Settings allow users to manage their account preferences and application behaviour.

### **A. Account Settings**

* Display account name and email.  
* Allow password changes.  
* Allow account deletion.  
* Provide logout.

Profile editing is excluded from MVP.

### **B. Sports Preferences**

* View selected sports.  
* Add or remove sports.  
* Manage followed competitions.  
* Manage followed teams/players.

### **C. Notification Preferences**

| Preference | Default |
| ----- | ----- |
| Push notifications | Enabled |
| 1-hour reminders | Enabled |
| 24-hour reminders | Enabled |
| Email notifications | Not supported |

Users can independently enable or disable the two supported reminder timings.

### **D. General Settings**

| Setting | Default |
| ----- | ----- |
| Theme | System |
| Date format | Local/regional |
| Timezone | Automatically detected |

No manual theme or date-format selection is required in MVP.

---

# **4\. User Flows**

## **4.1 New User Registration and Onboarding**

1. User opens the application.  
2. User selects Register.  
3. User provides registration information.  
4. Application creates the account.  
5. User is redirected to sports selection.  
6. User selects one or more sports.  
7. Application displays available competitions.  
8. User selects competitions.  
9. Application optionally displays available teams or players.  
10. User selects teams/players or skips this step.  
11. User reaches the personalized dashboard.

## **4.2 Returning User Login**

1. User opens the application.  
2. User enters login credentials.  
3. Application authenticates the user.  
4. User is redirected to the dashboard.  
5. Dashboard displays information based on saved preferences.

## **4.3 Forgot Password**

1. User selects Forgot Password.  
2. User enters their registered email address.  
3. Application sends a password reset link or verification mechanism.  
4. User completes the verification.  
5. User sets a new password.  
6. User can log in using the new password.

## **4.4 Updating Sports Preferences**

1. User opens Settings.  
2. User opens Sports Preferences.  
3. User adds or removes sports.  
4. Application displays relevant competitions.  
5. User updates competition selections.  
6. User optionally updates followed teams/players.  
7. Application saves the preferences.  
8. Dashboard and notification scheduling reflect the updated preferences.

## **4.5 Receiving Event Reminders**

1. Sports data provider supplies an upcoming event.  
2. Application identifies users following the relevant competition or entity.  
3. Application evaluates notification preferences.  
4. Application schedules the configured reminders.  
5. Before sending, application validates the event's latest schedule and user preferences.  
6. Application sends the push notification at the appropriate time.

## **4.6 Dashboard Usage**

1. User logs in.  
2. Application loads the personalized dashboard.  
3. User views upcoming events.  
4. User checks live events.  
5. User reviews recent results.  
6. User checks competition standings.  
7. User can filter information by sport or refresh available data.

## **4.7 Account Deletion**

1. User opens Account Settings.  
2. User selects Delete Account.  
3. Application asks for confirmation.  
4. User confirms deletion.  
5. Application deletes the account and associated personal data according to its retention policy.  
6. User is logged out.

---

# **5\. MVP Exclusions**

The following features are explicitly excluded from the initial release.

| Feature | Status |
| ----- | ----- |
| Detailed event pages | Excluded |
| Advanced player statistics | Excluded |
| Historical analytics | Excluded |
| AI-generated sports summaries | Excluded |
| Social features | Excluded |
| User-to-user interactions | Excluded |
| Fantasy sports | Excluded |
| Recommendation engine | Excluded |
| Native Android application | Excluded |
| Native iOS application | Excluded |
| Email notifications | Excluded |
| Telegram / WhatsApp notifications | Excluded |
| Custom notification timing beyond 1h and 24h | Excluded |
| Profile editing | Excluded |
| Manual theme selection | Excluded |
| Manual date-format selection | Excluded |

These features can be reconsidered in future releases based on user feedback.

---

# **6\. Non-Functional Requirements**

## **6.1 Performance**

* Dashboard should load efficiently.  
* Previously synchronized data should be reused where appropriate.  
* External API calls should not unnecessarily block dashboard rendering.  
* Live information should refresh according to provider capabilities and rate limits.

## **6.2 Reliability**

* Notification delivery must be designed to avoid duplicates.  
* Event schedule changes must be handled.  
* API failures must not cause the entire dashboard to become unavailable.  
* Missing data should be handled gracefully.

## **6.3 Security**

* Secure authentication and password storage.  
* Protected user-specific data.  
* Secure API credentials.  
* Appropriate authorization checks.  
* Secure account deletion.

## **6.4 Usability**

* Responsive interface.  
* Simple onboarding.  
* Easy preference management.  
* Clear event status and scheduling information.  
* Consistent experience across supported sports.

## **6.5 Timezone Handling**

* Store event timestamps in UTC.  
* Detect the user's timezone automatically.  
* Display event schedules in the user's local timezone.  
* Schedule notifications using the user's timezone and the event's latest available timestamp.

---

# **7\. Assumptions and Dependencies**

1. Sports information will be obtained through third-party sports data providers.  
2. Data availability depends on the APIs selected.  
3. Not every provider will support every sport or feature.  
4. Live scores and standings may have different update frequencies.  
5. Users need a supported browser/device and permission to receive push notifications.  
6. Sports data providers must permit the intended usage and redistribution.  
7. The initial release will be a responsive web application with PWA capabilities.

---

# **8\. MVP Success Criteria**

The MVP will be considered successful when:

1. A new user can register and complete onboarding.  
2. A user can select multiple sports and competitions.  
3. A user can follow competitions without selecting teams or players.  
4. A user can optionally follow teams or individual players.  
5. The dashboard displays relevant upcoming events, live events, recent results and standings.  
6. Users can receive 1-hour and 24-hour event reminders through push notifications.  
7. Users can manage their preferences through Settings.  
8. Users can securely delete their accounts.  
9. The application is deployed and accessible to external users.

The initial product validation goal is to attract a small group of real users and collect feedback on usability, data accuracy and notification usefulness.

---

# **9\. Future Considerations**

Potential enhancements after MVP:

* Native mobile applications.  
* More notification channels.  
* Custom reminder intervals.  
* Detailed event pages.  
* Advanced sports statistics.  
* Daily and weekly sports digests.  
* Historical results and analytics.  
* Calendar integrations.  
* Personalized sports summaries.  
* Additional sports.

These are future possibilities, not MVP commitments.

---

# **10\. Product Scope Summary**

Houko MVP v1 is a personalized multi-sport tracking application supporting Cricket, Football, Formula 1 and Chess.

Its core value proposition is simple:

**Users select what they care about, and the application keeps them informed about what is happening and what is coming next.**

The MVP prioritizes:

* Personalization.  
* Centralized sports information.  
* Upcoming event reminders.  
* A unified dashboard.  
* Simplicity and reliability.

No monetization or commercial objectives are part of the initial product scope.

