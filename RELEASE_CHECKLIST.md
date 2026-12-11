# Release checklist

## Before first public release

- [ ] Verify rights to release the extracted code; preserve applicable upstream and third-party license notices.
- [ ] Review the exact public snapshot and scan source and history for secrets and customer identifiers.
- [ ] Create a fresh repository history; never copy the private application repository or its history.
- [x] Run `mvn verify` with real dadb and Okio dependencies, including the ABI and loopback handshake tests.
- [ ] Validate legacy and modern handshakes, including untrusted/wrong keys and refused prompts.
- [ ] Verify shell output on devices with and without shell v2.
- [ ] Push a small and multi-megabyte non-sensitive file over the legacy path; compare a read-back checksum.
- [ ] Simulate a disconnect during transfer; verify no extra packets follow a failed acknowledgement.
- [ ] Verify no regression on a modern Android target.
- [ ] Record tested vendor, model, Android and firmware versions, ADB transport, authentication behavior, shell capabilities and push/pull results. Cover more than one vendor and device type.
- [ ] Run dependency and secret scans; document and resolve material findings.
- [ ] Enable GitHub private vulnerability reporting, publish a versioned source release, and link CI.
- [ ] Optional: register namespace ownership and publish signed sources and documentation to Maven Central after verification.

## Upstream contribution

Before proposing patches to dadb, reproduce each issue against its current upstream branch. If fixed already, document the result and do not duplicate the patch. Otherwise submit separate minimal fixes for banner parsing, classic shell behavior, and acknowledged writes, with tests. Include no customer information or private application code unrelated to the issue.
