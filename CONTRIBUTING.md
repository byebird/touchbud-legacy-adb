# Contributing

Thank you for helping preserve compatibility with embedded Android hardware.

1. Report a reproducible problem or propose an improvement in an issue before a major change.
2. Collect the minimum non-sensitive reproduction: target Android version, announced ADB protocol version and maximum payload, relevant behavior, and expected result.
3. Add a regression test covering the specific protocol behavior.
4. Run `mvn verify` and `sh scripts/test-core.sh`.
5. Submit a focused pull request with an explanation and test results. Confirm you have the right to contribute the code under Apache-2.0.

Use only devices you own or are authorized to administer. Do not share device keys, production network details, signing files, tokens, personal information or customer logs. Security disclosures follow [SECURITY.md](SECURITY.md).

Changes affecting dadb internals must pass the pinned ABI checks. Please prefer improvements to upstream dadb when the existing implementation can be fixed there directly.
