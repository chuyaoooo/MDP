# CampusPass (s-CPD)

CampusPass is an Android app that we designed for the University's s-CPD scheme. It connects three groups:

- **Students** browse approved events, book places without clashes, join waitlists, check in with a rotating QR code (also offline) and track their s-CPD points.
- **Club officers** create events and request points, follow the approval workflow, run attendance with a rotating QR code and watch check-ins arrive live.
- **The s-CPD office (admin)** approves or rejects requests and invalidates attendance records. As planned in Part 1, the office works in the backend (the Firebase console), not in the app.

The project report is in [`REPORT.md`](REPORT.md).

Written in Kotlin with Jetpack Compose. The backend is Firebase Authentication and Cloud Firestore, protected by server-side security rules (`firestore.rules`).

---

## 1. Build and run

**You need:** a recent Android Studio (the project uses Android Gradle Plugin 9.5 and Kotlin 2.2) and an emulator or phone on Android 12 (API 31) or later. The coursework target is a **Pixel 2 emulator, API 31**.

1. Clone the repository and open the **`Part2`** folder in Android Studio (File > Open > `Part2`).
2. Wait for Gradle sync to finish. `app/google-services.json` is included, so the app connects to our Firebase project with no extra setup.
3. Create a Pixel 2 emulator (Device Manager > + > Pixel 2 > API 31) and start it.
4. Choose the **app** run configuration and press **Run**.
5. Before a demo, load the demo data (section 2). It resets the sample events so one of them is always happening now.

**Tip:** event times are stored as clock times. If you use two emulators, give them the same time zone (Settings > System > Date & time > Time zone).

## 2. Demo accounts and demo data

All demo accounts use the password **`campus123`**.

| Account | Role | Use it for |
|---|---|---|
| `alex.morgan@nottingham.edu.my` | Student | Marketplace, bookings, check-in, points, leaderboard |
| `club.skills@nottingham.edu.my` | Club officer (Academic Skills Club) | Create events, live attendance, QR code, roster |
| `club.careers@nottingham.edu.my` | Club officer (Careers Service) | A second club, to show clubs only see their own events |
| `scpd.office@nottingham.edu.my` | s-CPD office (admin) | Loads the demo data (see below) |

Roles are not chosen in the app. They come from each account's record in the Firestore `users` collection, which only the office can change (story A-03).

**Loading the demo data:** on the normal login screen, sign in as `scpd.office@nottingham.edu.my`. The office has no app screens, so instead of signing in the app writes the sample events, their check-in codes and each student's booking history to Firestore, then shows "Loaded ... events and booking history for ... student account(s)". Do this before each demo: it makes **Study Skills Clinic** start 30 minutes ago with attendance open, and resets Alex's bookings.

## 3. Demo walkthrough

### Student
1. Sign in as Alex. **Home** lists approved events with places left and points. Search by title or club, use the chips (All, Careers, Skills, This week) or filter by your course.
2. Open an event and **Book**. Booking an event that overlaps one you already hold is blocked, and the clashing event is named. A full event offers **Join waitlist** instead.
3. **Bookings** shows upcoming and past bookings. Cancelling is allowed until 2 days before the event.
4. **Points** shows the total (credited points only), pending points and the history. **Leaderboard** shows the top 10 of your course and your rank (credited points only), with an opt-out switch.
5. **Reminder settings** (from Profile or Bookings): one day before, one hour before and when check-in opens, each with its own switch.

### Club officer
1. Tap **Club officer? Sign in here** (scroll down on the login menu to see it) and sign in as `club.skills`.
2. **Create event**: fill in the form and tap **Submit for approval** (or **Save draft**). The request shows as **Pending approval**.
3. Open an approved event. Its details are locked. Tap **View roster & attendance** for the live attendance screen: **Start attendance** shows a QR code and a 6-character code that change every 10 seconds. Tap the QR code to show it full screen.
4. The **Attendance** tab shows each check-in's sync status. The **Access** tab shows what officers may and may not do, and the event's audit log.

### Check-in across two phones (S-05 to S-08, C-06)
1. Phone 1: `club.skills`, open **Study Skills Clinic** > **View roster & attendance**.
2. Phone 2: Alex > **Scan** > **Enter check-in code manually**, then type the code shown on phone 1. Alex is checked in and appears on phone 1's roster within seconds. A made-up code such as `ABCDEF` is refused by the server.
3. **Offline:** reload the demo data, turn on Airplane mode on phone 2 and enter the current code. The app says **Saved offline** and the points show as **Pending**. Turn Airplane mode off: the check-in syncs, the server verifies the code, and Alex appears on the club's roster.

### s-CPD office (in the Firebase console)
- **Approve a request (A-01):** Firestore > `events` > the request (status `PENDING`). Set `status` to `APPROVED` and fill in `approverName` and `approvedAt` (for example `2026-12-10T19:30`). The club dashboard and the student marketplace update by themselves.
- **Reject a request:** set `status` to `REJECTED` and add a `rejectionReason`. The club sees the reason and can submit a new request.
- **Invalidate attendance (A-02, S-10):** Firestore > `bookings` > `<student uid>_<event id>`. Set `pointsStatus` to `INVALIDATED` and add an `invalidReason`. The student's total drops at once and they get a "s-CPD points removed" notification with the reason.

## 4. Architecture

```
ui/          Compose screens, one package per screen (Route + stateless Screen + ViewModel)
  student/   marketplace, eventdetails, bookingconfirmed, bookings, checkin, points, leaderboard, profile, reminders
  club/      signin, dashboard, create, submission, approved, event (live attendance + full-screen QR), sync, access
  components, theme, navigation, common
data/
  model/       Plain Kotlin models and rules: BookingRules, AttendanceRules, CheckInCodes, PointsRules, EventDraftRules
  repository/  Repository interfaces with Firestore implementations (used by the app) and in-memory ones (used by tests)
  remote/      How models are stored in Firestore (EventDocs, BookingDocs, EventKeys), kept free of Firebase classes
  AppContainer.kt  Creates the repositories (simple manual dependency injection)
notifications/ Event reminders (WorkManager) and points-removed / waitlist-offer alerts
```

- **MVVM.** Each ViewModel exposes one `StateFlow` of UI state. Screens are stateless composables, so they can be previewed and the logic can be tested without Android.
- **Repository pattern.** Screens only talk to interfaces such as `EventRepository` and `BookingRepository`. The Firestore versions are created in `AppContainer`; the tests pass in-memory versions.
- **Business rules in plain Kotlin.** Clash detection, the 2-day cancel rule, check-in windows and code checks, points totals and form validation live in `data/model` with no Android imports, so they are unit tested directly.

### Firestore data

| Collection | Contents | Who can read / write (enforced by `firestore.rules`) |
|---|---|---|
| `users/{uid}` | `role` (`student`, `club`, `admin`), `clubId`, `name`, `studentId` | Users read their own record. Nobody can write from the app. |
| `events/{id}` | Event details, status, attendance state, place and waitlist counts | Students read approved events. Clubs read and create their own, as drafts or pending requests only. Approved events are locked: the club can only open or close attendance. Only the office approves. |
| `eventKeys/{id}` | The event's check-in secret and its valid codes | Only the event's club and the office. Students can never read it. |
| `bookings/{uid}_{eventId}` | One booking per student per event, with status, points status and check-in code | Students read and change their own, through the transitions in the rules. A club reads bookings for its own events. |

## 5. How the hard parts work

**No double booking or overbooking (S-03).** A booking and the event's place count are written in one batch. The security rules accept it only if the count goes up by exactly one and stays within capacity, so two students cannot both take the last place. One document per student per event makes a duplicate booking impossible.

**Waitlist (S-04).** The event keeps the queue of student ids. When someone cancels, the first student in the queue is offered the held place in the same batch, and their phone shows a notification. Accepting or declining is also checked by the rules.

**Rotating codes (C-05, S-05, S-06).** Each code is an HMAC-SHA256 of the event id and the 10-second time slot, signed with the event's secret (`CheckInCodes`). When the club starts attendance, its phone uploads every code for the rest of the event to `eventKeys`, which students cannot read. A check-in carries the code it used, and the rules compare it with the club's code for that slot. A guessed, forged or future code earns nothing, and a booking can only be checked in once (S-08). Closing attendance deletes all future codes. The phone also rejects scanned codes older than one slot (plus a 2-second grace) before sending.

**Offline (S-07, S-12).** Firestore keeps writes on the phone while offline and sends them when the connection returns. Offline bookings and check-ins are shown as **Pending sync** or **Saved offline**, with points **Pending**. When they sync, the server applies the same rules: an accepted check-in is credited, and a refused one shows the reason ("Check-in rejected: the code could not be verified", or "The event filled up before your booking reached the server").

**Roles (S-01, C-01, A-03).** After Firebase Auth checks the password, the app reads the role from `users/{uid}`. An account with no record is signed straight out. Every rule checks that record on the server, so a modified app cannot act as a club or approve events.

## 6. Tests

**Unit tests:** right-click `app/src/test` > **Run 'Tests in ...'**. There are **133 unit tests** across 27 classes, covering:

- Booking rules: clashes, capacity, the 2-day cancel rule, waitlist and offers
- Check-in: code generation, expiry and the grace period, wrong event, attendance closed, double check-in, an end-to-end check that the code on the club's screen checks a student in, and the codes uploaded for server checking
- Firestore mapping: events, bookings, user roles and the office account, offline pending points, refused offline bookings
- Points totals and history, leaderboard ranking and opt-out, reminder planning, points-removed and waitlist-offer alerts
- Screen logic for every club screen, the login and club sign-in validation, marketplace filters and My Bookings

**UI and integration tests:** start an emulator, then right-click `app/src/androidTest` > **Run 'Tests in ...'**. These drive the real screens and ViewModels on the device, with the in-memory repositories (which apply the same rules as the server) so they do not depend on the network:

- `LoginFlowTest`: a non-university email and an empty form show errors; a student account signs in to the student app
- `BookingFlowTest`: booking a free place opens the confirmation; a clashing event is blocked and the clash dialog names the event already booked; a full event offers the waitlist and shows the position
- `CheckInFlowTest`: typing the code shown on the club's screen checks the student in; a made-up code is rejected and nothing is recorded
- `BottomBarTest`: all six student tabs are shown in full and tapping one selects it

## 7. User story coverage

| Story | Status | Where |
|---|---|---|
| S-01 Sign in with a university account | Done | Firebase Auth, role from `users` |
| S-02 Browse and filter events | Done | Home (search, category chips, this week, course filter) |
| S-03 Book without double booking | Done | Event details, server-checked capacity |
| S-04 Waitlist and cancel | Done | Waitlist queue, offer notification, 2-day cancel rule |
| S-05 Check in with QR or typed code | Done | Scan tab (camera or typed code) |
| S-06 Expired and used codes rejected | Done | Phone checks plus server rules |
| S-07 Offline check-in with sync status | Done | Saved offline, Pending, then verified |
| S-08 Forged or repeated records rejected | Done | Server compares codes, one check-in per booking |
| S-09 Points and history | Done | Points tab |
| S-10 Notified when points are removed | Done | Notification with the office's reason |
| S-11 Walk-in check-in (Nice) | Not delivered | |
| S-12 Offline booking | Done | Pending sync, then confirmed or refused with reason |
| S-13 Smart reminders | Done | WorkManager, three switches |
| S-14 Leaderboard (Nice) | Done | Leaderboard with opt-out |
| C-01 Club sign-in, own events only | Done | Club sign-in, rules |
| C-02 Create event and request points | Done | Create event |
| C-03 Status and rejection reason | Done | Dashboard, Submission details |
| C-04 Approved events locked | Done | Read-only screen, rules refuse edits |
| C-05 Open and close attendance, rotating QR | Done | Live attendance, full-screen QR |
| C-06 Live sign-ups and check-ins | Done | Roster, Attendance tab |
| C-07 Cancellation request (Nice) | Not delivered | |
| C-08 Allow or disallow walk-ins (Nice) | Not delivered | |
| A-01 Approve or reject requests | Done | Firebase console |
| A-02 Invalidate attendance | Done | Firebase console, student notified |
| A-03 Roles from university records | Done | `users` collection, rules |

## 8. Known limitations

- **Admin work is done in the Firebase console**, as planned in Part 1. There are no admin screens in the app.
- **Points-removed and waitlist-offer alerts** arrive while the app is open or in the background. Delivering them when the app has been fully closed would need Firebase Cloud Messaging sent from Cloud Functions, which requires Firebase's paid plan.
- **Offline check-ins** are verified against the code for the slot they were scanned in, so a photo of the QR code checked in later while offline could still be accepted. A production version would also check the device's signed scan time.
- **Demo content:** three sample check-ins (Aisha, Ben and Chen) are shown on Study Skills Clinic so the club's screens have realistic data with a single test account. The student profile details and leaderboard classmates are sample data.
- **Time zones:** event times are stored as local clock times, which assumes everyone is on campus time.

## 9. Libraries

Jetpack Compose and Material 3, Navigation Compose, Lifecycle (ViewModel), WorkManager, CameraX, ML Kit Barcode Scanning (QR scanning), ZXing core (drawing the QR code), Firebase Authentication and Cloud Firestore, and kotlinx-coroutines-play-services.
