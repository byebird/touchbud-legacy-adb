# Changelog

## 0.1.0-SNAPSHOT (unreleased)

- Added optional operation deadlines and interruption handling that closes the ADB connection.
- Added shell results with an explicit unknown exit status for classic shell.
- Enabled acknowledged pushes on feature-advertising devices with small transport buffers.
- Added timed Android device information and streaming SHA-256 verification for uploaded files.

- Extracted the legacy-device compatibility behavior into a separate Java adapter.
- Replaced Android-specific logging with standard Java logging.
- Isolated feature parsing and acknowledged file-transfer packetization for deterministic tests.
- Rejects invalid payload bounds and unavailable legacy pacing rather than falling back to unpaced writes.
- Added a build configuration, CI, regression checks and public release documentation.
