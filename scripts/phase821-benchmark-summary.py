#!/usr/bin/env python3
"""Summarize all five repeats without selecting favorable runs."""
from collections import defaultdict
from pathlib import Path
import re
from statistics import median, stdev
import sys

root = Path(sys.argv[1])
rows = ["# PHASE 8.2.1 · Paper repeat measurements","",
        "The historical p95 gate uses Paper whole-tick duration during the VFX fixture. Adapter timing separately covers scheduling calls and art.tick, including probe overhead. No client is rendering.",
        "", "| Build | Mode | Five tick p95, ms | Median / stdev | Adapter p95 median | Mean measured allocations / tick | GC total ms | Peak Displays | >50ms |",
        "| --- | --- | --- | --- | --- | --- | --- | --- | --- |"]
for logfile in sorted(root.glob("*.log")):
    tiers = defaultdict(list)
    adapter = defaultdict(list)
    def fields(line):
        return dict(re.findall(r"([a-z0-9_]+)=([.A-Z0-9-]+)(?: |$)",line))
    for l in logfile.read_text().splitlines():
        if "AW_VFX_REPEAT mode=" in l:
            k = fields(l)
            adapter[k["mode"]].append((float(k["vfx_p95"]),int(k["alloc_bytes"])))
        if "AW_VFX_LOAD mode=" in l and "viewers=16" in l:
            k = fields(l)
            tiers[k["mode"]].append(k)
    if len(tiers) != 5:
        raise ValueError(f"incomplete stages in {logfile}")
    for mode, data in tiers.items():
        if len(data) != 5 or len(adapter[mode]) != 5:
            raise ValueError(f"not five repeats in {logfile} for {mode}")
        ticks = [float(k["p95"]) for k in data]
        timings, alloc = zip(*adapter[mode])
        labels = ", ".join(f"{x:.3f}" for x in ticks)
        allocation = "NA" if min(alloc)<0 else f"{sum(alloc)/sum(int(k['ticks']) for k in data):.0f} B"
        rows.append(f"| {logfile.stem} | {mode} | {labels} | {median(ticks):.3f} / {stdev(ticks):.3f} | "
                    f"{median(timings):.3f} | {allocation} | {sum(int(k['gc_ms']) for k in data)} | "
                    f"{max(int(k['peak_displays']) for k in data)} | {sum(int(k['over50']) for k in data)} |")
        if mode == "STANDARD":
            status = "PASS" if max(ticks) <= 1.75 else "FAIL"
            print(f"AW_PERFORMANCE_GATE build={logfile.stem} limit=1.75 worst={max(ticks):.3f} status={status}")
(root/"summary.md").write_text("\n".join(rows)+"\n")
