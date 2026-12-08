# Security policy

This project exposes an ADB client, which is a privileged device maintenance interface. Use it only with explicit authorization and on a trusted network, isolated management network or authenticated tunnel. Classic ADB TCP transport does not provide end-to-end encryption for device traffic; do not expose it to untrusted networks.

Do not submit private keys, live credentials, device IDs or customer data in public issues. Once this repository is publicly released, please use GitHub's private vulnerability reporting feature (when enabled). If unavailable, request a private disclosure channel in a public issue without sensitive details.

Only verified stable releases will have a supported-version policy. Development snapshots are not recommended for production use.
