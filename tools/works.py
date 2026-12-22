"""Roadworks for the car times: NDW's planning feed (12 MB, all of NL) -> works.txt.gz (small, what the app needs).

Runs every day in .github/workflows/roads.yml. One line per closure / lane restriction / temporary speed limit:
    kind | situation | value | start,end,start,end,... (minutes since 1970, UTC) | lat,lon,lat,lon,... (x 100000)
kind C = closed for cars, L = fewer or narrower lanes (value = extra minutes), S = lower limit (value = km/h).
First line: "optijd-works 1 <made, minutes since 1970>".
"""
import datetime as dt
import gzip
import re
import sys
import time
import urllib.request
from xml.etree.ElementTree import iterparse

URL = "https://opendata.ndw.nu/planningsfeed_wegwerkzaamheden_en_evenementen.xml.gz"
AGENT = "optijd-works/1 (+https://github.com/tomdelange/optijd)"
DAYS = 60
CLOSED = {"carriagewayClosures", "roadClosed"}
LANES = {"useOfSpecifiedLanesOrCarriagewaysAllowed", "laneClosures", "lanesDeviated", "narrowLanes"}
# The road authority's own estimate, on the low side of each band.
DELAY = {"negligible": 0, "upToTenMinutes": 2, "betweenTenMinutesAndThirtyMinutes": 10, "betweenThirtyMinutesAndOneHour": 30, "longerThanOneHour": 60}
CARS = {"car", "anyVehicle"}


def tag(e):
    return e.tag.split("}")[1]


def texts(e, name):
    return [x.text.strip() for x in e.iter() if tag(x) == name and x.text and x.text.strip()]


def minute(s):
    return int(dt.datetime.fromisoformat(s.replace("Z", "+00:00")).timestamp() // 60)


def periods(rec, lo, hi):
    start = texts(rec, "overallStartTime")
    if not start:
        return []
    end = texts(rec, "overallEndTime")
    whole = (minute(start[0]), minute(end[0]) if end else hi)
    parts = []
    for p in (x for x in rec.iter() if tag(x) == "validPeriod"):
        a, b = texts(p, "startOfPeriod"), texts(p, "endOfPeriod")
        parts.append((minute(a[0]) if a else whole[0], minute(b[0]) if b else whole[1]))
    merged = []
    for a, b in sorted(parts or [whole]):
        a, b = max(a, whole[0], lo), min(b, whole[1], hi)
        if b <= a:
            continue
        if merged and a <= merged[-1][1]:
            merged[-1][1] = max(b, merged[-1][1])
        else:
            merged.append([a, b])
    return merged


def lines(feed, now):
    for _, sit in iterparse(feed):
        if tag(sit) != "situation":
            continue
        sid = re.sub(r"[|\n]", "", sit.get("id", ""))
        delay = max((DELAY.get(b, 0) for b in texts(sit, "delayBand")), default=2)
        for rec in (x for x in sit if tag(x) == "situationRecord"):
            how = (texts(rec, "roadOrCarriagewayOrLaneManagementType") or [""])[0]
            limit = texts(rec, "temporarySpeedLimit")
            if how in CLOSED:
                kind, value = "C", delay
            elif how in LANES:
                kind, value = "L", delay
            elif limit:
                kind, value = "S", int(float(limit[0]))
            else:
                continue
            vehicles = set(texts(rec, "vehicleType"))
            if vehicles and not vehicles & CARS or (kind == "L" and value == 0):
                continue
            when = periods(rec, now, now + DAYS * 1440)
            if not when:
                continue
            for pos in texts(rec, "posList"):
                n = [round(float(x) * 1e5) for x in pos.split()]
                if len(n) >= 4:
                    yield f"{kind}|{sid}|{value}|{','.join(f'{a},{b}' for a, b in when)}|{','.join(map(str, n))}"
        sit.clear()


def main(out, source=None):
    now = int(time.time() // 60)
    raw = open(source, "rb") if source else urllib.request.urlopen(urllib.request.Request(URL, headers={"User-Agent": AGENT}), timeout=120)
    found = sorted(set(lines(gzip.GzipFile(fileobj=raw), now)))
    if len(found) < 1000:  # an empty or broken feed must not replace yesterday's good file
        sys.exit(f"only {len(found)} roadworks: feed broken?")
    with open(out, "wb") as f:
        f.write(gzip.compress("\n".join([f"optijd-works 1 {now}", *found]).encode(), 9, mtime=0))
    print(len(found), "roadworks", {k: sum(x[0] == k for x in found) for k in "CLS"})


if __name__ == "__main__":
    main(*sys.argv[1:])
