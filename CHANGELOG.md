# Changelog

## 0.1.0-SNAPSHOT (unreleased)

- Extracted the legacy-device compatibility behavior into a separate Java adapter.
- Replaced Android-specific logging with standard Java logging.
- Isolated feature parsing and acknowledged file-transfer packetization for deterministic tests.
- Rejects invalid payload bounds and unavailable legacy pacing rather than falling back to unpaced writes.
- Added a build configuration, CI, regression checks and public release documentation.
