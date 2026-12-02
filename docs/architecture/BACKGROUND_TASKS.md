# Long-Running Python Tasks

## Goal

A Python task must continue when the user leaves the editor, and recover useful progress after process death whenever the task is designed to be resumable. DroidPy must not promise that Android will keep an app process alive indefinitely.

## Runtime ownership

- A native Android task coordinator owns task identity, lifecycle, notifications, checkpoints, and recovery metadata.
- The Python runtime executes work independently of Compose screens.
- UI recreation or navigation must not own or implicitly cancel a running task.
- Task state is persisted transactionally: queued, starting, running, waiting-for-user, paused, completed, failed, interrupted, or needs-attention.

## Android execution policy

- Use a user-visible foreground service for actively running, user-requested long tasks when the work qualifies under current Android foreground-service rules.
- Declare only the appropriate service type and permissions. A dataSync foreground service is subject to Android version-specific limits; it is not an unlimited keep-alive mechanism.
- Use WorkManager for deferrable, constraint-based, retryable work, not as a replacement for an interactive persistent Python process.
- Acquire a partial wake lock only for a bounded period when active CPU execution genuinely requires it. Always release it in finally/on-stop paths and expose battery impact.
- Request notification permission where required. Explain battery optimization settings without treating exemption as guaranteed or mandatory.
- Respect Android background-start restrictions and foreground-service time limits on each supported OS version.

## Recovery model

A process restart cannot restore arbitrary Python memory or local variables. Resumable scripts must save application-level checkpoints, including:
- task ID and script identity/version;
- durable input cursor / last committed item;
- output commit boundary and deduplication key;
- retry state and bounded retry count;
- required non-secret configuration references;
- a safe reference to a session profile, never raw credentials.

On recovery, reconcile checkpoint state with committed output before resuming to avoid duplicate or missing records. Tasks without a valid checkpoint are marked interrupted and require an explicit restart or user decision.

## Manual browser handoff

A task can enter waiting-for-user without losing its durable checkpoint. After the user completes a login or confirmation, validate the resulting session, update the protected session profile, and resume the same task coordinator. Do not assume WebView cookies alone prove successful authentication.

## User controls and observability

The notification and task center should expose task name, elapsed time, progress when known, pause/resume/stop, and a clear reason when a task needs attention. Never claim a task is alive solely because a notification is visible.

## Validation matrix

Test foregrounding/backgrounding, screen-off operation, process kill, force-stop behavior, reboot, network loss, VPN disconnect/reconnect, notification denial, battery saver, Android 11 and 13 devices, and newer Android versions. Force-stop and some OEM policies can prevent automatic restart; explain these limitations accurately.
