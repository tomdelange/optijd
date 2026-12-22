"""Usual traffic jams for the car times: a year of Rijkswaterstaat's jam reports -> app/src/main/assets/jams.bin.

    python3 tools/jams.py <folder with 12 months of YYYY-MM_rws_filemaandbestand.csv>
    (download: https://downloads.rijkswaterstaatdata.nl/filedata/)

Every motorway direction is cut in blocks of 2 km. Per block, weekday and half hour: the jam length that was enough
on 80% of the days (or the average, if that is more). On 1500 test stretches the sum was enough on 90% of real days,
against 64% for the plain average. Holidays don't count: they would make normal days look too quiet.

File (gzip, big endian): "OJF1", int n, n x (int lat*1e5, int lon*1e5, byte heading/2, byte guessed, byte len, road),
then per block 7 days x 48 half hours, one byte in units of 10 m.
"""
import collections
import csv
import datetime as dt
import glob
import gzip
import math
import statistics
import struct
import sys

BLOCK = 2.0
HOLIDAYS = {(12, 25), (12, 26), (1, 1), (4, 27), (5, 5)} | {(12, d) for d in range(20, 32)} | {(1, d) for d in range(1, 5)}
EASTER = {2025: (4, 20), 2026: (4, 5), 2027: (3, 28), 2028: (4, 16), 2029: (4, 1), 2030: (4, 21)}


def holiday(d):
    easter = dt.date(d.year, *EASTER[d.year])
    return (d.month, d.day) in HOLIDAYS or (d - easter).days in (-2, 0, 1, 39, 40, 49, 50)


def num(s):
    return float(s.replace(",", "."))


def clock(s):
    h, m, x = map(int, s.split(":"))
    return h * 60 + m + x / 60


def read(folder):
    queue, heads, days = collections.defaultdict(float), collections.defaultdict(lambda: collections.defaultdict(list)), collections.defaultdict(set)
    for name in sorted(glob.glob(folder + "/*.csv")):
        with open(name, encoding="utf-8-sig", errors="replace") as f:
            for r in csv.DictReader(f, delimiter=";"):
                if r["HectometerLetter"] != "#":  # slip roads
                    continue
                day = dt.date.fromisoformat(r["DatumFileBegin"])
                start, length, km, hm = clock(r["TijdFileBegin"]), num(r["FileDuur"]), num(r["GemLengte"]) / 1000, num(r["HectometerKop"])
                road = r["RouteOms"], r["RijbaanAanduiding"]
                heads[road][hm].append((float(r["kopCoordinateLatitude"]), float(r["kopCoordinateLongitude"])))
                if holiday(day):
                    continue
                days[day.weekday()].add(day)
                if km > 25 or length > 600:
                    continue
                lo, hi = sorted((hm, hm + (-km if road[1] == "Re" else km)))  # Re counts up: the tail is at lower numbers
                t, end = start, min(start + length, 1440)
                while t < end - 1e-6:
                    slot = int(t // 30)
                    until = min((slot + 1) * 30, end)
                    b = int(lo // BLOCK)
                    while b * BLOCK < hi:
                        part = min(hi, (b + 1) * BLOCK) - max(lo, b * BLOCK)
                        if part > 0:
                            queue[road, b, day, slot] += part * (until - t) / 30
                        b += 1
                    t = until
    return queue, heads, days


def place(known, hm):
    """Point at hectometre [hm]: a real jam head within 1 km, or a guess between two that are close enough."""
    near = min(known, key=lambda h: abs(h - hm))
    if abs(near - hm) <= BLOCK / 2:
        return known[near], near, 0
    a, b = max((h for h in known if h < hm), default=None), min((h for h in known if h > hm), default=None)
    if a is None or b is None or b - a > 8:
        return None
    k = (hm - a) / (b - a)
    return tuple(known[a][i] + k * (known[b][i] - known[a][i]) for i in (0, 1)), hm, 1


def metres(p, q):
    return math.hypot((q[0] - p[0]) * 111320, (q[1] - p[1]) * 111320 * math.cos(math.radians(p[0])))


def heading(known, road, hm):
    """Driving direction at [hm], from the two nearest jam heads whose distance on the map fits the hectometre signs."""
    side = 1 if road[1] == "Re" else -1
    near = sorted((h for h in known if abs(h - hm) <= 4), key=lambda h: abs(h - hm))[:60]
    best = None
    for a in near:
        for b in near:
            km = (b - a) * side
            if km < .4 or not a * side <= hm * side + .3 or not b * side >= hm * side - .3:
                continue
            if .7 <= metres(known[a], known[b]) / 1000 / km <= 1.15 and (best is None or km < best[0]):
                best = km, known[a], known[b]
    if best is None:
        return None
    _, (la, lo), (lb, lp) = best
    return math.degrees(math.atan2((lp - lo) * math.cos(math.radians(la)), lb - la)) % 360


def tidy(points):
    """One place per hectometre sign (the middle one), without signs that lie far from both neighbours."""
    known = {h: tuple(statistics.median(p[i] for p in ps) for i in (0, 1)) for h, ps in points.items()}
    order, far = sorted(known), set()
    for i, h in enumerate(order):
        close = [k for k in order[max(0, i - 4):i] + order[i + 1:i + 5] if abs(k - h) <= 3]
        off = sum(metres(known[h], known[k]) > 1200 * abs(k - h) + 250 for k in close)
        if len(close) >= 3 and off * 2 > len(close):
            far.add(h)
    return {h: p for h, p in known.items() if h not in far}


def main(folder, out):
    queue, heads, days = read(folder)
    cells = collections.defaultdict(lambda: collections.defaultdict(list))
    for (road, b, day, slot), km in queue.items():
        cells[road, b][day.weekday(), slot].append(min(km, BLOCK))
    top, body, lost = b"", b"", 0
    count = 0
    heads = {road: tidy(points) for road, points in heads.items()}
    for (road, b), cell in sorted(cells.items()):
        known = heads[road]
        spot = place(known, (b + .5) * BLOCK)
        turn = spot and heading(known, road, spot[1])
        week = bytearray(7 * 48)
        for (day, slot), v in cell.items():
            n = len(days[day])
            v = sorted(v)
            i = int(.8 * n) - (n - len(v))
            week[day * 48 + slot] = min(255, round(max(v[i] if i >= 0 else 0, sum(v) / n) * 100))
        if not any(week):
            continue
        if turn is None or spot is None:
            lost += sum(week)
            continue
        name = road[0].encode()
        top += struct.pack(">iiBBB", round(spot[0][0] * 1e5), round(spot[0][1] * 1e5), int(turn / 2) % 180, spot[2], len(name)) + name
        body += week
        count += 1
    with open(out, "wb") as f:
        f.write(gzip.compress(b"OJF1" + struct.pack(">i", count) + top + body, 9, mtime=0))
    print(count, "blocks,", f"{100 * lost / (lost + sum(body)):.1f}% of the jam length has no place on the map")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else "app/src/main/assets/jams.bin")
