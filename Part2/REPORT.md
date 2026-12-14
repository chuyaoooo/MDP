# CampusPass: s-CPD App Report (COMP3040 Part 2)

**Group:** [group number and members]
**Repository:** this repository, app in `Part2/` (see `Part2/README.md` for build steps and demo accounts)

---

## 1. Delivered scope

CampusPass is a Kotlin and Jetpack Compose app that connects students, club officers and the s-CPD office around one shared Firebase backend. The six requirements from the brief and our own features were all delivered. The table below summarises how each requirement is met; section 2 explains the design behind it.

| Req | What the app does |
|---|---|
| **R1** Approval workflow | Clubs create an event (or save a draft) and submit it with the points they want. It appears on their dashboard as *Pending approval*. The office approves or rejects it in the Firestore console, and the club dashboard updates live, showing the rejection reason when there is one. A rejected request can be copied into a new submission. Approved events are read-only in the app, and the security rules refuse any edit except opening and closing attendance, so the answer to "can a club change an event after approval" is no, enforced on the server. |
| **R2** Marketplace and booking | Students see approved events with places left and points, and can search by title or club, use category and "this week" chips, or filter by their course. Booking blocks a time clash and names the event it clashes with. A full event offers a waitlist with the student's position, and when someone cancels the first student in the queue is offered the place. Cancelling is allowed until two days before the event. |
| **R3** Secure attendance | The club shows a QR code and a typed 6-character code that change every 10 seconds. Each code is an HMAC of the event and the time slot, so it cannot be guessed, and the server checks it against the club's codes. A screenshot sent to a friend at home stops working within about 12 seconds, and a booking can only be checked in once. |
| **R4** Online and offline | A check-in or booking made with no connection is saved on the phone and shown as *Saved offline* or *Pending sync*. When the phone reconnects it is uploaded and checked by the same server rules. If the server refuses it, the student sees why. |
| **R5** Points and progress | Points are credited only after the server accepts the check-in. Offline check-ins show as *Pending* until then. The Points tab shows the total, pending points and history. If the office invalidates a record, the total drops straight away and the student gets a notification with the reason. |
| **R6** Roles and access | Sign-in uses Firebase Authentication with the university email. The role (student, club or admin) is read from a `users` record that only the office can write, and every read and write is checked by Firestore security rules, so a modified app still cannot act as another role. |

**Own features.** All three features from Part 1 were delivered:

- **F-01 Smart reminders:** notifications one day before, one hour before and when check-in opens, each with its own switch. They are scheduled with WorkManager so they still arrive if the app is closed.
- **F-02 Clash detection:** booking is blocked when two events overlap, with a dialog naming the existing booking and the overlapping time.
- **F-03 Leaderboard:** the top 10 on the student's course plus their own rank, counting credited points only, with an opt-out.

**Not delivered.** The three nice-to-have stories S-11 (walk-in check-in), C-07 (cancellation request) and C-08 (allow or disallow walk-ins). All 21 must-have stories from Part 1 are delivered. The full story table is in the README.

---

## 2. Technical design and implementation

### 2.1 Architecture

We used MVVM with repositories, following Google's recommended app architecture. Figure 1 shows the layers.

```mermaid
flowchart TB
    subgraph UI["UI layer (Jetpack Compose)"]
        R["Route composable<br/>collects state, passes callbacks"] --> S["Screen composable<br/>stateless, previewable"]
        R --> VM["ViewModel<br/>one StateFlow of UI state"]
    end
    subgraph Data["Data layer"]
        VM --> RI["Repository interfaces<br/>EventRepository, BookingRepository,<br/>AttendanceRepository, AuthRepository"]
        RI --> FS["Firestore implementations<br/>(used by the app)"]
        RI --> IM["In-memory implementations<br/>(used by tests)"]
        VM --> RULES["Plain Kotlin rules<br/>BookingRules, AttendanceRules,<br/>CheckInCodes, PointsRules"]
        FS --> DOCS["Mappers: EventDocs, BookingDocs, EventKeys"]
    end
    FS <--> FB[("Firebase Auth +<br/>Cloud Firestore<br/>+ security rules")]
```

*Figure 1. App layers. Arrows show which part depends on which.*

Every screen follows the same pattern. A `Route` composable gets the ViewModel and collects its state. It passes the state and callbacks to a stateless `Screen` composable. The ViewModel combines repository flows into one immutable `UiState` data class and exposes it as a `StateFlow`. Because screens only draw what they are given, each one has a Compose preview with sample data, which let us compare them side by side with the Figma frames while building.

The main advantage of MVVM here was testability. ViewModels hold no Android views, and the logic they rely on (clash detection, cancel deadlines, check-in windows, code checks, points totals, form validation) lives in plain Kotlin objects in `data/model` with no Android imports. Those can be unit tested directly, which is where most of our 133 unit tests are. A second advantage is that state survives configuration changes such as screen rotation, because the ViewModel outlives the activity.

We used manual dependency injection rather than Hilt. `AppContainer` creates the repositories once, and ViewModels take them as constructor parameters with defaults from the container. Tests pass their own. For an app of this size this kept the build simple and the wiring easy to follow, while still letting us swap the whole backend in one place. We did exactly that during development: the app first ran on in-memory repositories while the screens were built, and we moved one repository at a time to Firestore (events, then bookings, then check-in) without changing any screen.

### 2.2 Key modules

| Package | Contents |
|---|---|
| `ui/student/*` | Marketplace, event details (with clash and waitlist), booking confirmed, my bookings, scan and check-in, points, leaderboard, profile, reminder settings |
| `ui/club/*` | Club sign-in, dashboard, create event, submission details, approved event, live attendance and full-screen QR, sync status, roles and audit |
| `ui/components`, `ui/theme` | Shared components (app bar, fields, buttons, cards, bottom bar) and the colours and type scale taken from Figma |
| `ui/navigation` | Two navigation graphs, one for students (six tabs) and one for clubs (three tabs), chosen after sign-in by role |
| `data/model` | Data classes and the business rules |
| `data/repository` | Repository interfaces, Firestore and in-memory implementations |
| `data/remote` | How each model is stored in Firestore, kept free of Firebase classes so it can be unit tested |
| `notifications` | Reminder planning and scheduling (WorkManager), and the alerts for removed points and waitlist offers |

### 2.3 Backend design

Firestore holds four collections:

- **`users/{uid}`** holds the role, plus the club id for officers. Users can read only their own record and nobody can write one from the app, which is how R6 and story A-03 are met.
- **`events/{id}`** holds the event details, status, attendance state, place count and the waitlist queue. Students can read approved events only. Clubs can read their own and create drafts or pending requests for their own club.
- **`eventKeys/{id}`** holds the event's check-in secret and its valid codes. Only the event's club can read it. We split this out of `events` because students need to read events, and Firestore cannot hide one field of a document.
- **`bookings/{uid}_{eventId}`** holds one document per student per event. Using the student and event as the document id means a duplicate booking cannot exist, and rebooking a cancelled event simply reuses the document.

The rules file (`Part2/firestore.rules`) is the real security boundary. We wrote it on the assumption that the app itself could be modified, so nothing the phone says about roles, counts or codes is trusted.

### 2.4 Booking without overbooking

A booking writes two documents in one batch: the student's booking and an increment of the event's `bookedCount`. The rule on the booking only accepts it if, in the state after the batch, the count is exactly one higher, and the rule on the event refuses any count above capacity. Because a batch is all or nothing, two students taking the last place at the same moment cannot both succeed: the second batch sees a full event and is refused. Figure 2 shows the booking states and which actions move between them.

```mermaid
stateDiagram-v2
    [*] --> BOOKED: book (place free, count +1)
    [*] --> WAITLISTED: join waitlist (event full)
    WAITLISTED --> OFFERED: someone cancels, first in queue
    OFFERED --> BOOKED: accept
    OFFERED --> CANCELLED: decline (place passed on)
    WAITLISTED --> CANCELLED: leave
    BOOKED --> CANCELLED: cancel (2+ days before)
    BOOKED --> ATTENDED: valid check-in
    ATTENDED --> ATTENDED: office invalidates (points 0)
    CANCELLED --> BOOKED: book again
```

*Figure 2. Booking states. Every transition is one batched write checked by the security rules.*

The waitlist was harder than booking because, without Cloud Functions, there is no server code to pick the next student when a place frees up. Our solution keeps the queue on the event as a list of user ids. When a student cancels, their phone writes the cancellation and, in the same batch, moves the first id from the queue into an `offers` list instead of freeing the place. The rules accept this only if the first person in the queue is the one offered and the place count stays the same. The offered student's phone sees their id appear, shows "Place offered" and raises a notification.

### 2.5 Attendance

We chose rotating QR codes with a typed fallback. Location and Bluetooth were rejected in Part 1 because they are unreliable indoors and cannot be tested properly on the emulator, and NFC needs hardware most venues do not have. The typed code exists mainly so the whole flow works on the emulator, where the camera cannot point at another screen.

Each code is the first three bytes of `HMAC-SHA256(secret, eventId + ":" + slot)`, where the slot is the 10-second window since the epoch. The QR holds `SCPD|eventId|slot|code`. Firestore rules cannot compute an HMAC, so when the club starts attendance its phone calculates every code until 15 minutes after the event ends and writes them to `eventKeys`. A check-in is an update to the student's booking that carries the slot and code it used, and the rule looks up that slot's code and compares. Figure 3 shows the sequence.

```mermaid
sequenceDiagram
    participant C as Club phone
    participant F as Firestore + rules
    participant S as Student phone
    C->>F: Start attendance: write all codes for the event to eventKeys
    loop every 10 s
        C->>C: Show QR and code for the current slot
    end
    S->>S: Scan QR or type code. Check booked, time window, scan not stale
    S->>F: Update booking: ATTENDED + slot + code
    F->>F: Rule: code == eventKeys.codes[slot]? slot not in future? still BOOKED?
    alt code matches
        F-->>S: accepted, points credited
        F-->>C: roster listener: new check-in appears
    else no match
        F-->>S: refused: "Code not valid"
    end
```

*Figure 3. Check-in. The student's phone never sees the secret or the list of codes.*

This answers the R3 questions as follows. Checking in for a friend means sending them the code, which expires in 10 seconds (12 with the grace period for scans that start just as the code changes). Checking in from home without the code is impossible because codes cannot be guessed and the phone cannot read `eventKeys`. Checking in after the event fails because closing attendance deletes every future code, and no codes exist after the end time. Checking in twice fails because the rule only allows the change from BOOKED to ATTENDED once.

**Weaknesses.** A student who is in the room can still read the code aloud to a friend standing outside, as with any shared code. A typed code is accepted for the current and previous slot, so it lasts up to about 20 seconds, which is a trade-off we made for usability. The offline weakness is covered in section 3.

### 2.6 Offline

Firestore's offline persistence stores every write on the phone and replays it when the connection returns, so we did not have to build our own sync queue. What we did have to build was the user-facing status. The booking listener uses metadata changes, so the app knows when a document still has pending writes. In that case a booking shows *Pending sync*, and an attended booking shows its points as *Pending* rather than credited. For check-in, the app waits up to six seconds for the server to answer. No answer means it is offline, so it shows *Saved offline*. When the queued write is later refused, the failure is recorded on the phone and the booking shows the reason, for example "Check-in rejected: the code could not be verified, so no points were added". This answers the R4 question "how does the user know what has synced".

---

## 3. Challenges and solutions

**Server-side checks without server code.** Cloud Functions need Firebase's paid plan, so all validation had to live in security rules, which cannot run custom code. Booking capacity was solved with batched writes and `getAfter()`, which lets a rule see the state after the whole batch. Check-in codes were the hardest part, because rules cannot calculate an HMAC. The idea that solved it was to move the calculation to the club's phone, which already has the secret, and have it publish the answers in a place students cannot read. The rule then only needs a lookup.

**Offline records that could be replayed.** An offline check-in is uploaded later, so the server cannot insist that the code is from the last few seconds. We accept a code if it matches the code for the slot it claims, and that slot is not in the future. Codes exist only while attendance was open, so an offline record still has to come from a real code shown at the event. The remaining weakness is that a photo of the QR taken during the event could be submitted later while offline. A production version could ask the phone to sign the scan time with a key held in the Android Keystore; we documented this as a limitation rather than add more complexity in the time left.

**Testing a code that changes every 10 seconds.** On one emulator, there was not enough time to read the code on the club screen, sign out, sign in as a student and type it. We handled this in three ways. A unit test (`CheckInEndToEndTest`) takes the code the club screen would show and runs it through the check-in path. A Compose UI test types that code into the real check-in screen. For the full flow through Firebase we ran two emulators side by side, and later two laptops, since both connect to the same project.

**Keeping demo data current.** The demo needs an event happening now, but anything written to Firestore goes stale. We added a reload that runs when the office account signs in to the app. Since the office has no screens in the app, signing in as the office rewrites the sample events with times relative to the current time, writes their codes and resets each student's booking history, then signs out. The security rules allow this only for the admin role.

**A library version clash.** The newest Firebase BoM failed to compile with an error inside the Firebase jar, because it was built with a newer Kotlin version than our project used. Pinning the BoM to 34.0.0 fixed it without changing any of our code.

**Time zones.** Event times are stored as local clock times. When our second emulator came up in a different time zone, the student phone did not think Study Skills Clinic was happening, while the club phone did. Setting both devices to the same zone fixed the demo, and we noted the assumption in the README.

**Navigation trapping the user.** A teammate testing on her own laptop found that after opening *View roster & attendance* from the Events tab, tapping Events led back to the live attendance screen instead of the list. The cause was the standard bottom-navigation pattern of saving and restoring each tab's history: live attendance lives in the Events history but highlights the Attendance tab, as in our Figma. We changed the first tab (Home or Events) to always return to its list, and made tapping the already selected tab go back to its main screen, while the other tabs still remember their place.

**Matching the Figma.** We built from the Figma frames screen by screen and committed each screen on its own (the repository has close to 100 commits). Small differences from the designs were deliberate and are noted in the code: for example, the live attendance screen has Start and Close buttons that the Figma frame lacked, because story C-05 needs them. The six-tab student bar was too narrow for "Leaderboard" at larger font sizes, so the labels now shrink to fit their tab instead of being cut off.

---

## 4. Testing and validation

### 4.1 Automated tests

| Suite | Count | Where | Result |
|---|---|---|---|
| Unit tests (JUnit 4) | 133 tests in 27 classes | `app/src/test` | All pass |
| Compose UI and integration tests | 9 tests in 4 classes, plus the template test | `app/src/androidTest` | All pass on the Pixel 2 API 31 emulator |

**Unit tests** cover the rules and the logic behind each screen. They include edge cases we identified in Part 1:

- Back-to-back events do not clash, but a one-minute overlap does.
- Cancelling exactly two days before is allowed, and one minute later is not.
- A code from the previous slot is accepted in the first two seconds of a new slot and refused after.
- A code from a future slot is refused, even with a valid signature, so changing the phone's clock does not help.
- A code for another event is refused.
- Invalidated points do not count towards the total or the leaderboard.
- Firestore documents edited by hand in the console are read correctly, for example a status typed in lowercase or a number stored as text.

The Firestore mapping and the code upload are tested without Firebase, because we kept them in classes with no Firebase imports.

**UI and integration tests** run the real screens and ViewModels on the emulator with the in-memory repositories, which apply the same rules as the server. That makes them independent of the network and repeatable. They cover:

- Login validation, and a student signing in.
- Booking a free place.
- The clash dialog naming the existing event.
- Joining the waitlist of a full event and seeing the position.
- Checking in with the code from the club screen.
- A made-up code being refused with nothing recorded.
- All six bottom tabs being visible and selectable.

**Testing the security rules.** The rules were tested by hand against the live project, with deliberate attempts to break them. We did not use the Firebase emulator suite, so these checks are not automated, and that is the biggest gap in our test coverage. Each attempt and what happened:

| Attempt | Outcome |
|---|---|
| A student looks for a club's request before the office approves it | Not visible until approved, then appears live |
| A student types a made-up code (`ABCDEF`) | Refused by the server, nothing recorded |
| A student checks in with no connection, then reconnects | Shown as *Saved offline* and *Pending*, then verified and shown on the club's roster |
| The office invalidates an attended record | Total drops at once and the student is notified with the reason |

### 4.2 Validation

We did not have time to run a structured study with students outside the group, and we see that as a limitation of this report. Validation came from three sources instead:

1. **End-to-end walkthroughs of every Part 1 user story on two devices**, one as the club and one as the student, checking each acceptance criterion against what the app did. For example, for S-07 we turned on Airplane mode, checked in, confirmed the *Pending* status, reconnected and confirmed the check-in appeared on the club's roster.
2. **A teammate testing on her own laptop and emulator, without having built the features.** She found the navigation problem described in section 3, which none of us had noticed because we always used the app in the order we built it.
3. **The admin flows run in the Firebase console**, which played the s-CPD office: approving and rejecting requests, invalidating a record and offering a waitlist place. In each case we checked the club and student screens updated on their own and the right notification appeared.

If we had more time, the next step would be a short task-based test with five students: book an event, check in with the code and find their points. We would time each task and ask a few questions about whether the statuses (*Pending*, *Saved offline*, *Not confirmed*) were clear, since those statuses are the part of the design we are least sure users read the way we intended.

---

## 5. Limitations and future work

- The office uses the Firebase console instead of an admin app, as the brief allowed. A small web dashboard would make approval faster and safer than editing fields by hand.
- Notifications for removed points and waitlist offers arrive while the app is open or in the background. To reach a phone where the app has been closed, they would need Firebase Cloud Messaging sent from Cloud Functions.
- The offline replay weakness described in section 3, and the fact that a student in the room can read the code aloud to someone outside.
- Security rules are tested manually; the next step would be automated rule tests with the Firebase emulator suite.
- Event times assume everyone uses campus time.
- Some demo content is sample data: the student profile details, leaderboard classmates and three example check-ins on the demo event.

## 6. References and acknowledgements

- Android Developers. (n.d.). *Guide to app architecture*. https://developer.android.com/topic/architecture
- Firebase. (n.d.). *Get started with Cloud Firestore Security Rules*. https://firebase.google.com/docs/firestore/security/get-started
- Firebase. (n.d.). *Access data offline*. https://firebase.google.com/docs/firestore/manage-data/enable-offline
- Krawczyk, H., Bellare, M., & Canetti, R. (1997). *HMAC: Keyed-hashing for message authentication* (RFC 2104). https://www.rfc-editor.org/rfc/rfc2104

Libraries used: Jetpack Compose and Material 3, Navigation Compose, Lifecycle ViewModel, WorkManager, CameraX, ML Kit Barcode Scanning, ZXing core, Firebase Authentication and Cloud Firestore, and kotlinx-coroutines-play-services. AI tool use is declared separately on the Moodle form.
