# AGENTS.md

## 1. Project Overview

**Working title:** WLED Alarm Sync

A lightweight, native Android application that synchronizes existing phone alarms with WLED-compatible lighting devices.

When the phone's alarm starts ringing, the application automatically activates the configured WLED device or preset through the local network.

The application must work independently of external smart home platforms.

### Core objectives

- Integrate with existing Android alarms, primarily Samsung Clock.
- Communicate directly with WLED devices.
- Operate reliably while the phone is locked.
- Require minimal configuration.
- Minimize battery consumption.
- Operate entirely locally.
- Provide a simple, modern user interface.
- Maintain a small, readable and testable codebase.

### Non-goals

- Replacing the existing alarm clock.
- Developing a general-purpose WLED controller.
- Integrating Home Assistant or other smart home platforms.
- Providing cloud synchronization.
- Introducing accounts, advertisements or subscriptions.
- Supporting features without a demonstrated use case.

## 2. General Development Rules

- Read this file before making any changes.
- Inspect existing code and documentation before implementing features.
- Understand the underlying problem before proposing a solution.
- Prefer the simplest solution that satisfies the requirements.
- Never invent APIs, Android capabilities or library functionality.
- Verify platform-specific assumptions against official documentation.
- Do not introduce unnecessary dependencies.
- Do not implement unrelated features.
- Do not modify unrelated files.
- Preserve existing functionality.
- Never silently change established requirements.
- Never hide errors or failing tests.
- Clearly communicate assumptions, limitations and unresolved issues.
- Do not claim that functionality has been tested unless it actually has.

When multiple approaches are possible, prefer reliability, maintainability and simplicity over cleverness.

## 3. Technology Stack

### Recommended technologies

- Language: Kotlin
- UI: Jetpack Compose
- Design system: Material 3
- Build system: Gradle with Kotlin DSL
- Dependency management: Gradle Version Catalog
- Asynchronous operations: Kotlin Coroutines
- Reactive state: StateFlow
- Local preferences: Jetpack DataStore
- Networking: Lightweight HTTP client
- Unit testing: JUnit
- UI testing: Compose UI Test
- Static analysis: Detekt
- Code formatting: ktlint

Use current, stable and mutually compatible dependency versions.

Do not introduce a dependency injection framework, database, additional Gradle module or networking framework unless the complexity of the application justifies it.

Determine the minimum supported Android version based on actual platform requirements.

## 4. Architecture

Use a lightweight, feature-oriented architecture with clearly separated responsibilities.

Keep Android framework dependencies outside pure business logic wherever practical.

### Suggested package structure

- app/
  - ui/
    - setup/
    - settings/
    - diagnostics/
    - components/
    - theme/
  - alarm/
    - detection/
    - scheduling/
  - wled/
    - discovery/
    - network/
    - model/
  - automation/
  - settings/
  - platform/

This structure is a guideline, not a requirement to create empty packages.

### Architectural boundaries

**UI layer**

- Displays application state.
- Processes user interactions.
- Delegates business operations.
- Does not directly perform network requests or alarm detection.

**Alarm integration**

- Detects relevant alarm events.
- Encapsulates Android and manufacturer-specific behavior.
- Normalizes events into application-level models.

**Automation layer**

- Coordinates alarm events with WLED actions.
- Prevents duplicate executions.
- Handles execution policies and failures.
- Remains independent of UI implementation.

**WLED integration**

- Handles device discovery.
- Manages communication with WLED devices.
- Encapsulates API requests and responses.
- Provides clear, testable operations.

**Settings layer**

- Stores application configuration.
- Provides observable settings.
- Does not contain unrelated business logic.

### Dependency rules

- UI depends on application operations.
- Application operations depend on explicit abstractions where useful.
- Platform implementations remain replaceable.
- Avoid circular dependencies.
- Avoid global mutable state.
- Prefer constructor injection.
- Introduce interfaces at meaningful boundaries, not for every class.
- Prefer composition over inheritance.

Start with a single Android application module. Split into additional modules only when justified.

## 5. Clean Code Rules

Reference:

https://github.com/luongnv89/claude-howto/blob/main/clean-code-rules.md

The following rules apply to all production and test code. Kotlin-specific conventions take precedence over language-independent recommendations where necessary.

### 5.1 Naming

- Choose descriptive, searchable identifiers.
- Name types after their responsibilities and functions after their actions.
- Avoid vague names such as Manager, Helper, Utils and Data.
- Use consistent domain terminology.
- Give boolean properties meaningful names, such as isEnabled.

### 5.2 Functions

- Keep each function focused on one responsibility.
- Aim for fewer than 20 lines.
- Prefer zero to two parameters; normally avoid exceeding three.
- Replace behavioral boolean flags with explicit operations.
- Keep abstraction levels consistent.
- Make mutations and external effects apparent.
- Separate queries from state-changing operations.

### 5.3 Classes and data structures

- Give classes a clearly defined purpose.
- Keep internal implementation details private.
- Maintain cohesion and minimize dependencies.
- Use immutable Kotlin data classes for value-like data.
- Prefer typed domain models over ambiguous primitive values.
- Avoid deeply chained calls through unrelated objects.

### 5.4 Comments and documentation

- Make the implementation understandable without explanatory comments.
- Document reasoning, platform limitations and non-obvious decisions.
- Remove abandoned code instead of commenting it out.
- Keep public contracts and documentation accurate.
- Never use comments to compensate for unnecessarily complicated code.

### 5.5 Formatting

- Follow official Kotlin conventions.
- Target a maximum line width of 120 characters.
- Organize related declarations together.
- Use automated formatting consistently.
- Keep files focused rather than enforcing arbitrary file-size limits.

### 5.6 Error handling

- Represent expected failures explicitly.
- Preserve useful diagnostic context.
- Prefer Kotlin null safety over forced unwrapping.
- Use structured results or sealed types for recoverable domain failures.
- Use exceptions appropriately for exceptional failures.
- Never silently discard exceptions.

### 5.7 Code quality

Apply SOLID, DRY, KISS and YAGNI pragmatically.

- Remove unnecessary duplication.
- Avoid speculative abstractions.
- Improve existing code incrementally.
- Prefer understandable implementations over sophisticated patterns.
- Introduce design patterns only when they solve an actual problem.

### 5.8 Code smells

Watch for excessive responsibilities, duplicated logic, unused declarations, oversized parameter lists, excessive coupling, hidden mutations and unnecessary inheritance.

Do not replace a straightforward Kotlin when expression with polymorphism unless doing so improves the design.

### 5.9 Refactoring

Perform focused, behavior-preserving improvements supported by tests. Keep structural changes separate from functional changes whenever practical.

## 6. Kotlin-Specific Rules

- Prefer val over var.
- Prefer immutable collections and state.
- Use Kotlin's type system to prevent invalid states.
- Avoid the non-null assertion operator (!!).
- Avoid lateinit unless required by framework lifecycle constraints.
- Prefer sealed interfaces for finite state models.
- Use extension functions only when they improve readability.
- Avoid excessive scope-function nesting.
- Do not use GlobalScope.
- Avoid blocking coroutine threads.
- Use structured concurrency.
- Preserve coroutine cancellation.
- Never swallow CancellationException.
- Use explicit visibility modifiers where they clarify architectural boundaries.
- Prefer exhaustive when expressions for sealed types.
- Avoid unnecessary Java-style getters and setters.
- Avoid reflection unless strictly necessary.

Follow idiomatic Kotlin rather than mechanically translating patterns from Java.

## 7. Android Development Rules

### Lifecycle

- Respect Android component lifecycles.
- Use application context for long-lived operations where appropriate.
- Never retain Activity references in long-lived objects.
- Ensure background operations do not depend on an open UI.
- Handle process recreation correctly.
- Persist configuration that must survive process termination.

### Background execution

- Treat background execution restrictions as a core architectural concern.
- Account for Doze, App Standby and manufacturer-specific battery management.
- Do not assume that background processes remain alive.
- Do not use continuous polling to detect alarm events.
- Use event-driven execution wherever possible.
- Use WorkManager only for deferrable work.
- Do not assume WorkManager can provide exact alarm timing.
- Introduce foreground services only when necessary and permitted.
- Verify service and background execution behavior for supported Android versions.

### Permissions

- Request only permissions required by implemented functionality.
- Explain why each sensitive permission is necessary.
- Handle denied and revoked permissions gracefully.
- Do not request accessibility access as a shortcut around platform restrictions.
- Do not request battery optimization exemptions without a demonstrated need.
- Avoid unnecessary exact-alarm permissions.
- Never modify existing alarms without explicit user authorization.

## 8. Alarm Integration

Reliable alarm detection is the highest-priority technical challenge.

### Supported alarm sources

Initial target:

- Samsung Clock on Samsung devices.

Secondary targets, after the initial implementation is verified:

- Google Clock.
- Other compatible Android alarm applications.

### Detection strategy

Investigate and validate the following approaches before selecting the production implementation:

1. Public Android alarm-related APIs.
2. Observable changes to the next scheduled alarm.
3. NotificationListenerService for alarm notifications.
4. Integration with Samsung Modes and Routines.
5. Application shortcuts or explicit intents as fallback triggers.

Do not assume that Android provides a universal alarm-ringing broadcast to third-party applications.

AlarmManager.getNextAlarmClock() provides information about the next scheduled alarm, not proof that an alarm is currently ringing.

Do not assume Samsung Clock uses the standard Android alarm APIs consistently across devices and versions.

Do not depend on undocumented manufacturer-specific APIs without explicitly documenting their risks and validating them.

### Required behavior

- Detect actual ringing events whenever possible.
- Distinguish upcoming alarm notifications from ringing notifications.
- Avoid triggering when an alarm is merely created or modified.
- Avoid triggering for disabled or deleted alarms.
- Avoid triggering for unrelated Clock notifications, such as timers.
- Prevent duplicate automation executions for the same alarm event.
- Correctly handle recurring alarms.
- Correctly handle snoozed alarms according to the configured behavior.
- Handle timezone and daylight-saving changes where relevant.
- Never interfere with alarm playback, dismissal or snoozing.

### Reliability requirements

Validate behavior under the following conditions:

- Screen locked.
- Screen off.
- Application in the background.
- Application removed from recent apps.
- Application process recreated.
- Device rebooted.
- Battery saver enabled.
- Samsung battery management enabled.
- Do Not Disturb enabled.
- Alarm times changed shortly before ringing.

Document Android limitations, including force-stop behavior and unavailable permissions.

Never claim guaranteed alarm detection under conditions the platform cannot support.

## 9. WLED Integration

Use the official WLED APIs.

Documentation:

- https://kno.wled.ge/interfaces/json-api/
- https://kno.wled.ge/interfaces/http-api/

Prefer the JSON API for new implementations.

### Example operation

Send an HTTP POST request to:

`http://DEVICE_ADDRESS/json/state`

Example request body:

    {
      "on": true,
      "bri": 128
    }

To activate a saved preset:

    {
      "on": true,
      "ps": 1
    }

Verify API compatibility against the targeted WLED firmware versions.

### Networking requirements

- Perform networking outside the main thread.
- Use explicit connection and request timeouts.
- Handle unreachable devices gracefully.
- Validate device addresses.
- Validate API responses.
- Use bounded retries when appropriate.
- Avoid indefinitely retrying failed alarm actions.
- Prevent duplicate or concurrent conflicting requests.
- Never send sensitive information through diagnostic logs.
- Do not assume Wi-Fi connectivity guarantees device reachability.

Use explicit desired-state commands rather than toggle commands so repeated requests remain safe.

Support local HTTP communication through an appropriately restricted Android network security configuration.

Never disable TLS verification.

### Device discovery

- Investigate mDNS and Android Network Service Discovery.
- Prefer standard discovery mechanisms over network scanning.
- Always provide manual device address entry.
- Handle device IP address changes where possible.
- Verify that a discovered device is actually a compatible WLED device.

### Device configuration

Support the following configuration when required:

- Device name.
- IP address or hostname.
- Enabled state.
- Desired brightness.
- Optional preset.
- Connection status.

Keep device discovery separate from command execution.

## 10. Automation Behavior

The automation layer is responsible for connecting alarm events to WLED operations.

Expected execution flow:

1. Receive an alarm event.
2. Verify that synchronization is enabled.
3. Validate that the event represents an eligible alarm.
4. Check whether the event has already been processed.
5. Read the configured WLED target.
6. Send the configured desired-state request.
7. Record the execution result.

### Rules

- Keep the automation independent of UI lifecycle.
- Do not require the user to open the application before each alarm.
- Make execution safe against repeated events.
- Handle concurrent alarm events deterministically.
- Maintain an execution deadline.
- Do not activate lights unexpectedly long after a failed alarm event.
- Do not turn lights off when an alarm is dismissed unless explicitly configured.
- Do not interfere with existing WLED settings beyond the requested action.

## 11. User Interface

The interface must remain small, modern and understandable.

Use Jetpack Compose and Material 3.

### Initial screens

**Setup**

- Configure a WLED device.
- Test connectivity.
- Enable necessary alarm detection permissions.
- Explain relevant background execution requirements.

**Main screen**

- Enable or disable alarm synchronization.
- Display the configured WLED device.
- Display the next known alarm when reliable information is available.
- Configure wake-up brightness or preset.
- Provide a test button.
- Display the last automation result.

**Diagnostics**

- Alarm detection status.
- Required permission status.
- WLED connectivity status.
- Last detected alarm event.
- Last successful execution.
- Most recent failure.
- Relevant battery management guidance.

### UI rules

- Use unidirectional data flow.
- Expose immutable UI state.
- Keep business logic outside composable functions.
- Collect observable state in a lifecycle-aware manner.
- Avoid unnecessary recompositions.
- Prefer reusable components when genuine reuse exists.
- Support system dark and light themes.
- Support scalable text.
- Provide accessibility labels.
- Use appropriately sized touch targets.
- Store user-facing text in Android string resources.
- Do not hardcode visible strings inside composables.
- Avoid unnecessary animations and decorative elements.

## 12. Privacy and Security

Privacy is a core product requirement.

- No accounts.
- No advertising.
- No analytics SDKs.
- No third-party tracking.
- No cloud communication.
- No external telemetry.
- No unnecessary collection of personal information.

Alarm and notification information must remain on the device.

When using notification access:

- Filter notifications by the configured alarm application.
- Process only information required for alarm detection.
- Do not retain unrelated notification content.
- Do not store sensitive notification text.
- Clearly explain the permission to the user.

Additional requirements:

- Minimize exported Android components.
- Protect externally callable components.
- Validate incoming intents.
- Validate network input.
- Do not commit credentials, signing keys or secrets.
- Keep diagnostic information local.
- Do not upload logs automatically.
- Treat external API responses as untrusted input.
- Do not introduce remote access to the user's WLED devices.

## 13. Battery and Performance

The application should have negligible idle battery impact.

- Avoid persistent background polling.
- Avoid permanent foreground services where alternatives exist.
- Avoid unnecessary wake locks.
- Avoid repeated network discovery.
- Perform work only when needed.
- Release network and platform resources appropriately.
- Bound caches and diagnostic history.
- Keep startup lightweight.
- Avoid unnecessary dependencies that increase application size.
- Measure performance before introducing optimization complexity.

Reliability must not be achieved through unrestricted, continuous background activity.

## 14. Testing

Tests are part of the implementation, not optional follow-up work.

Follow the FIRST principles: fast, independent, repeatable, self-validating and timely.

Use Arrange–Act–Assert and test one logical behavior at a time. Test code must receive the same quality standards as production code.

### Unit tests

Cover:

- Alarm event classification.
- Upcoming versus ringing notifications.
- Duplicate event prevention.
- Disabled synchronization.
- Configuration validation.
- WLED request construction.
- WLED response handling.
- Retry behavior.
- Timeout behavior.
- Invalid device addresses.
- Unreachable devices.
- Automation execution outcomes.
- Coroutine cancellation.

### Integration tests

Cover:

- Communication with a simulated WLED server.
- Settings persistence.
- Alarm detection adapters.
- Automation execution through defined boundaries.
- Failure propagation.

Prefer fake implementations over extensive mocking.

Use controllable clocks and coroutine test dispatchers instead of real-time delays.

### UI tests

Cover critical user journeys:

- Initial device setup.
- Permission guidance.
- Enabling and disabling synchronization.
- Editing device configuration.
- Testing the WLED connection.
- Displaying failures.

### Physical device tests

Samsung-specific functionality must be validated on a real Samsung device.

An emulator alone is insufficient to establish alarm integration reliability.

Record:

- Device model.
- Android version.
- One UI version.
- Samsung Clock version.
- WLED firmware version.
- Relevant permission configuration.
- Battery management configuration.
- Observed behavior.

Distinguish automated test results from manual hardware verification.

## 15. Build and Quality Gates

Use the Gradle wrapper included in the repository.

Expected verification commands, once the corresponding tasks are configured:

    ./gradlew assembleDebug
    ./gradlew testDebugUnitTest
    ./gradlew lintDebug
    ./gradlew detekt
    ./gradlew ktlintCheck

For supported instrumented tests:

    ./gradlew connectedDebugAndroidTest

On Windows, use gradlew.bat.

Before declaring a change complete:

- Build the application.
- Run relevant unit tests.
- Run applicable static analysis.
- Check formatting.
- Review changed files.
- Remove debugging leftovers.
- Verify documentation remains accurate.

Do not disable quality checks merely to make a build pass.

Do not claim success if required checks could not be executed.

## 16. Dependency Management

- Prefer Android and Kotlin standard libraries.
- Evaluate dependencies before adding them.
- Use stable releases unless there is a documented reason not to.
- Pin dependency versions.
- Avoid dynamic version declarations.
- Maintain versions in the Gradle Version Catalog.
- Review third-party licenses.
- Consider maintenance activity, security and application size.
- Do not add multiple libraries that solve the same problem.
- Do not perform unrelated dependency upgrades.

When borrowing existing open-source code, verify its license and preserve required attribution.

## 17. Git and Repository Rules

- Keep changes focused.
- Use descriptive commit messages.
- Prefer small, logically independent commits.
- Follow Conventional Commits where practical.
- Do not commit generated build output.
- Do not commit local machine configuration.
- Do not commit signing credentials.
- Do not overwrite or revert unrelated user changes.
- Do not force-push or rewrite history without permission.
- Do not create commits or push changes unless requested.
- Keep the repository buildable throughout development.

## 18. Documentation

Maintain the following documentation as the project grows:

- README.md — purpose, installation and setup.
- AGENTS.md — development instructions.
- CHANGELOG.md — notable user-facing changes.
- docs/architecture.md — important architectural decisions.
- docs/alarm-compatibility.md — verified device and alarm compatibility.
- docs/testing.md — automated and manual test procedures.

Create documentation when it becomes useful, not merely to populate the repository.

Document platform limitations, known incompatibilities and security-sensitive implementation decisions.

## 19. Development Roadmap

### Phase 0 — Technical feasibility

Before implementing the complete application:

- Verify reliable Samsung Clock alarm detection.
- Identify necessary permissions.
- Verify detection while the device is locked.
- Verify behavior under Samsung background restrictions.
- Send a successful local WLED command.
- Connect one detected alarm event to one WLED action.
- Document the selected detection strategy and limitations.

Do not proceed to extensive UI development until the fundamental integration is demonstrated.

### Phase 1 — Minimum viable product

- Configure one WLED device manually.
- Enable or disable synchronization.
- Detect supported ringing alarm events.
- Turn on the configured WLED device.
- Configure brightness.
- Provide a manual test action.
- Persist settings.
- Display basic execution diagnostics.
- Handle common failures.

### Phase 2 — Reliability and usability

- Improve permission onboarding.
- Improve background execution reliability.
- Add WLED preset selection.
- Add automatic device discovery.
- Improve diagnostic information.
- Expand compatibility testing.

### Phase 3 — Optional enhancements

Implement only after the MVP is stable and the features are explicitly requested.

- Multiple WLED devices.
- Different settings for individual alarms where supported.
- Sunrise effects before an alarm.
- Configurable snooze behavior.
- Additional alarm applications.
- Android shortcuts.
- Samsung Modes and Routines integration.

Do not promise pre-alarm sunrise timing unless scheduled alarm information is reliable.

## 20. Definition of Done

A feature is complete when:

- Its acceptance criteria are satisfied.
- The implementation follows established architecture.
- Code is readable and maintainable.
- Relevant edge cases are handled.
- Appropriate tests exist.
- Applicable quality checks pass.
- Permissions and privacy implications are considered.
- Documentation is updated where needed.
- Known limitations are disclosed.
- Hardware-dependent behavior is verified or explicitly marked unverified.
- No unrelated changes are introduced.

## 21. AI Agent Workflow

For every development task:

1. Inspect the repository and relevant instructions.
2. Understand the requirement and existing implementation.
3. Identify relevant Android and WLED constraints.
4. Choose the simplest appropriate solution.
5. Identify necessary tests.
6. Implement focused changes.
7. Run available verification commands.
8. Review the resulting diff.
9. Update relevant documentation.
10. Report the outcome accurately.

The final implementation summary must include:

- What changed.
- Why it changed.
- Important implementation decisions.
- Tests and checks performed.
- Known limitations.
- Remaining hardware verification requirements.

Never fabricate test results, compatibility claims or successful execution.

## 22. Engineering Priorities

When requirements conflict, prioritize:

1. Security and privacy.
2. Correctness.
3. Alarm detection reliability.
4. User control.
5. Maintainability.
6. Simplicity.
7. Battery efficiency.
8. User experience.
9. Additional functionality.

A small application that reliably performs its intended task is preferable to a feature-rich application that behaves unpredictably.
