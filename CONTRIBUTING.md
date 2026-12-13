# Contributing to Waymesh

Start with the [roadmap](ROADMAP.md) and [build guide](docs/building.md). Keep a change focused on one user-visible outcome. Isolate engine updates from Android interface changes so upstream fixes remain easy to review.

1. Reproduce the issue and record the Android version, device type and expected behavior. Use a disposable network for screenshots and logs.
2. Add a regression test where possible. Keep location, addresses, private DNS names, authentication links, keys and personal account data out of fixtures and reports.
3. Run the [local checks](docs/building.md#local-build). For UI work, check both themes, large text, accessibility labels and reduced motion. Describe any checks you could not run.
4. Sign off commits with `git commit -s` under the [Developer Certificate of Origin](https://developercertificate.org/). Preserve existing attribution and use the repository’s BSD-3-Clause headers.

For power or performance changes, include the device, build variant, workload, duration and a comparable baseline. A single memory sample or idle screen recording cannot establish battery savings.
