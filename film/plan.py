"""Writes jobs.json: every shot split into pieces of about PIECE seconds, one machine each."""
import json, math, sys

PIECE = float(sys.argv[1]) if len(sys.argv) > 1 else 4.5
# shot, scene that films it, seconds, time of day, weather
SHOTS = [
    ("intro", "intro", 9.0, "12300", "clear"),
    ("design-menu", "design", 15.0, "1500", "clear"),
    ("design-place", "design", 3.0, "1500", "clear"),
    ("design-done", "design", 3.0, "1500", "clear"),
    ("gallery", "gallery", 9.0, "1500", "clear"),
    ("open", "open", 6.0, "1500", "clear"),
    ("open3", "open3", 6.0, "1500", "clear"),
    ("notyours", "notyours", 4.5, "1500", "clear"),
    ("lock", "lock", 4.5, "1500", "clear"),
    ("naughty-coal", "naughty", 5.0, "1500", "clear"),
    ("naughty-snowball", "naughty", 5.0, "1500", "clear"),
    ("naughty-jack_in_the_box", "naughty", 5.0, "1500", "clear"),
    ("outro", "outro", 9.0, "18000", "clear"),
]
jobs = []
for shot, scene, secs, time, weather in SHOTS:
    n = max(1, math.ceil(secs / PIECE - 0.15))
    step = secs / n
    for i in range(n):
        a, b = round(i * step, 3), round(secs if i == n - 1 else (i + 1) * step, 3)
        # whole frames, so pieces join without a gap
        a, b = round(a * 60) / 60, round(b * 60) / 60
        jobs.append({"n": f"{shot}-{i + 1}", "film": scene, "part": f"{shot} {a} {b}", "time": time, "weather": weather})
json.dump(jobs, open("jobs.json", "w"), indent=1)
print(len(jobs), "jobs")
