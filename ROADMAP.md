# Waymesh roadmap

The [initial Android review](docs/history/android-review.md) records the issues behind this fork. The [verification report](docs/verification.md) distinguishes tested behavior from open work.

The [connection controls preview](docs/feature-priorities.md) now includes first versions of all ten ranked features. Run the linked phone checks before relying on automation.

## 1. Connection reliability and power

- Exercise browser return, expired sessions, VPN permission revocation and account switching against disposable accounts. Verify DNS and routing after Wi-Fi, cellular, sleep and competing VPN transitions.
- Compare release builds with upstream on the same physical phone. Measure idle current, foreground graphics memory, frame times and direct versus relayed transfers. Investigate long-tail frames and retained graphics memory before promising efficiency gains.
- Verify Places on hardware with a usable location fix. Cover delayed crossings, reboot, revocation, overlapping areas, stale events, multiple accounts and always-on restrictions. Keep it experimental until verified.

## 2. Daily use and recovery

- Finish the accessibility pass with TalkBack, large text, RTL, landscape and tablets. Exercise route failures and file transfers against real providers, including revoked access, interrupted transfers and files larger than 4 GiB.
- Reconcile the remaining full lint findings and update integration coverage for the redesigned screens. Test notifications, shortcuts and Quick Settings across supported Android versions.
- Test the connection summary with managed DNS, blocked control servers and unavailable exit nodes. Keep hostnames, addresses, warning details and logs out of the copyable report.

## 3. GitHub Releases and larger screens

- Ship the first public version as a stable APK exclusively through GitHub Releases. Establish independent versioning, a durable signing key and a repeatable upstream update process.
- Verify the exact signed APK on a clean install and a same-key update. Check that every supported CPU architecture includes the VPN engine. Publish checksums, the signer fingerprint, license notices and upgrade instructions with the release.
- Validate TV navigation and QR login before advertising TV support. Validate the widget and evaluate larger-screen layouts after phone regressions are covered.
