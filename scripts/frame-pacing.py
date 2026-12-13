#!/usr/bin/env python3
# Copyright (c) Waymesh contributors
# SPDX-License-Identifier: BSD-3-Clause

"""Summarize separate 'dumpsys gfxinfo ... framestats' captures of short animations."""

import argparse
import csv
import math
from pathlib import Path
import re


def frames(raw):
    for block in raw.split("---PROFILEDATA---")[1::2]:
        rows = csv.DictReader(block.strip().splitlines())
        if not rows.fieldnames or "DisplayPresentTime" not in rows.fieldnames:
            continue
        previous = previous_vsync = None
        for row in rows:
            if int(row["Flags"]):
                # RenderThread-only work can fill a gap between two app
                # frames. Track app cadence separately from presentation.
                previous = None
                continue
            vsync = int(row["Vsync"])
            queued = int(row["SyncQueued"])
            complete = int(row["FrameCompleted"])
            present = int(row["DisplayPresentTime"])
            interval = int(row["FrameInterval"])
            # Android may leave timestamps from an earlier capture at the
            # tail of the buffer. Do not join across invalid or flagged rows.
            if interval <= 0 or not 0 < vsync < queued <= complete < 2**63 - 1:
                previous = previous_vsync = None
                continue
            app_gap = vsync - previous_vsync if previous_vsync and vsync > previous_vsync else None
            previous_vsync = vsync
            gap = None
            if complete < present < complete + 100_000_000:
                if previous is not None and previous < present:
                    gap = present - previous
                previous = present
            else:
                previous = None
            yield interval, queued - vsync, gap, app_gap


def percentile(values, p):
    return sorted(values)[math.ceil(len(values) * p / 100) - 1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("captures", nargs="+", type=Path)
    args = parser.parse_args()
    rendered = janky = over_budget = complete = 0
    intervals, gaps, peaks, app_gaps = [], [], [], []
    for path in args.captures:
        raw = path.read_text()
        sample = list(frames(raw))
        total = re.search(r"^Total frames rendered: (\d+)", raw, re.M)
        missed = re.search(r"^Janky frames: (\d+)", raw, re.M)
        if not sample or not total or not missed:
            parser.error(f"{path} lacks complete app frames or counters")
        rendered += int(total[1])
        janky += int(missed[1])
        complete += len(sample)
        over_budget += sum(work > interval for interval, work, _, _ in sample)
        peaks.append(max(work for _, work, _, _ in sample))
        intervals.extend(interval for interval, _, _, _ in sample)
        gaps.extend(gap for _, _, gap, _ in sample if gap is not None)
        app_gaps.extend(gap for _, _, _, gap in sample if gap is not None)
    if not gaps or not app_gaps:
        parser.error("No adjacent frames with usable presentation timestamps")
    print(f"{len(peaks)} captures, {rendered} frames, {janky} Android janky frames")
    print(f"{over_budget} of {complete} valid frames took more than one interval "
          "from Vsync to SyncQueued")
    print(f"Median frame interval {percentile(intervals, 50) / 1e6:.2f} ms")
    for label, series in (("app Vsync", app_gaps), ("consecutive presentation", gaps)):
        print(f"{len(series)} {label} gaps (ms)")
        for p in (50, 95, 99, 100):
            print(f"  p{p} {percentile(series, p) / 1e6:.2f}")
    print(f"Peak Vsync to SyncQueued per capture (ms) "
          f"median {percentile(peaks, 50) / 1e6:.2f}, worst {max(peaks) / 1e6:.2f}")


if __name__ == "__main__":
    main()
