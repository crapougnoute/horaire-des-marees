#!/usr/bin/env python3
"""
Génère core/src/main/resources/tides/world.tsv.gz : les marégraphes du monde entier.

Sources (dossier raw/ du dépôt, workflow « Fetch open tide data ») :
  - raw/ticon3_world.txt.gz : TICON-3 (Hart-Davis, Dettmering & Seitz 2022, PANGAEA,
    doi:10.1594/PANGAEA.951610, CC BY 4.0) -> constantes harmoniques par rapport au niveau moyen
  - raw/cities1000.txt.gz : GeoNames (CC BY 4.0) -> nom du lieu le plus proche et fuseau horaire
  - raw/RAM.csv : Références Altimétriques Maritimes du Shom (Licence Ouverte 2.0) -> en France,
    nom officiel du site et niveau moyen au-dessus du zéro hydrographique

Hors des sites de la RAM, les hauteurs sont données au-dessus de la plus basse mer astronomique
estimée (minimum de la marée prédite sur un an), référence proche du zéro des cartes de la plupart
des pays. Aucune station n'est inventée : chaque ligne correspond à un vrai marégraphe TICON-3.

Usage : python3 tools/generate_world.py ticon3_world.txt.gz cities1000.txt.gz RAM.csv out.tsv.gz
Nécessite numpy.
"""
import csv
import gzip
import math
import sys
from collections import defaultdict

import numpy as np

# Vitesses angulaires (degrés / heure) des 40 ondes TICON-3.
SPEEDS = {
    "SA": 0.0410686, "SSA": 0.0821373, "MM": 0.5443747, "MSF": 1.0158958, "MF": 1.0980331, "MTM": 1.6424078,
    "MSQ": 2.1139288, "2Q1": 12.8542862, "Q1": 13.3986609, "O1": 13.9430356, "M1": 14.4966939, "P1": 14.9589314,
    "S1": 15.0, "K1": 15.0410686, "J1": 15.5854433, "OO1": 16.1391017, "EP2": 27.4238337, "2N2": 27.8953548,
    "MI2": 27.9682084, "N2": 28.4397295, "NI2": 28.5125831, "MA2": 28.9430356, "M2": 28.9841042, "MB2": 29.0251729,
    "MKS": 29.0662415, "LM2": 29.4556253, "L2": 29.5284789, "T2": 29.9589333, "S2": 30.0, "R2": 30.0410667,
    "K2": 30.0821373, "M3": 43.4761563, "S3": 45.0, "N4": 56.8794590, "MN4": 57.4238337, "M4": 57.9682084,
    "MS4": 58.9841042, "S4": 60.0, "M6": 86.9523127, "M8": 115.9364166,
}
NAMES = sorted(SPEEDS)

# Les 12 ports historiques de l'app (constantes dans HarmonicData.kt) : pas de doublon autour.
CURATED = [(51.0480, 2.3668), (49.4819, 0.1061), (49.6513, -1.6356), (48.6406, -2.0283), (48.7183, -3.9661),
           (48.3829, -4.4950), (47.8733, -3.9067), (47.2669, -2.2019), (46.4997, -1.7930), (46.1583, -1.2206),
           (44.6650, -1.1636), (43.5276, -1.5148)]
CURATED_KM = 3.0
DEDUP_KM = 1.0
RAM_KM = 1.5
MIN_YEARS = 1.0  # en dessous, les ondes voisines (K1/P1, S2/K2) sont mal séparées
MIN_TIDE_M = 0.03  # M2+S2+K1+O1 : en dessous, il n'y a pas de marée significative
MIN_AMP_M = 0.002


def dist(a, b, c, d):
    return 6371 * 2 * math.asin(math.sqrt(math.sin(math.radians(c - a) / 2) ** 2 + math.cos(math.radians(a)) * math.cos(math.radians(c)) * math.sin(math.radians(d - b) / 2) ** 2))


def read_ticon(path):
    gauges = {}
    with gzip.open(path, "rt", encoding="utf-8") as fh:
        for line in fh:
            f = line.rstrip("\r\n").split("\t")
            if len(f) < 14 or f[13] == "Lake" or not f[3] or not f[4] or f[2] not in SPEEDS:
                continue
            lon = float(f[1])
            key = (f[0], f[1], f[12])
            g = gauges.setdefault(key, {"lat": float(f[0]), "lon": lon - 360 if lon > 180 else lon,
                                        "years": float(f[9] or 0), "start": f[10], "end": f[11],
                                        "c": {}})
            g["c"][f[2]] = (float(f[3]) / 100.0, float(f[4]) % 360)
    return list(gauges.values())


def lowest_tide(c):
    """Minimum de la marée prédite sur un an (pas de 20 min), par rapport au niveau moyen."""
    t = np.arange(0, 365.25 * 24, 1 / 3)
    names = [n for n in c if c[n][0] > 0]
    w = np.radians(np.array([SPEEDS[n] for n in names]))
    a = np.array([c[n][0] for n in names])
    g = np.radians(np.array([c[n][1] for n in names]))
    h = np.zeros_like(t)
    for i in range(len(names)):
        h += a[i] * np.cos(w[i] * t - g[i])
    return float(h.min())


def read_cities(path):
    lat, lon, name, cc, tz, pop = [], [], [], [], [], []
    with gzip.open(path, "rt", encoding="utf-8") as fh:
        for line in fh:
            f = line.split("\t")
            lat.append(float(f[4])); lon.append(float(f[5])); name.append(f[1]); cc.append(f[8]); tz.append(f[17])
            pop.append(int(f[14] or 0))
    return np.radians(np.array(lat)), np.radians(np.array(lon)), name, cc, tz, np.array(pop)


def nearest_city(cities, lat, lon):
    """Lieu le plus proche, et grande ville (≥ 100 000 hab.) à moins de 40 km pour la recherche."""
    la, lo = cities[0], cities[1]
    p, q = math.radians(lat), math.radians(lon)
    h = np.sin((la - p) / 2) ** 2 + np.cos(p) * np.cos(la) * np.sin((lo - q) / 2) ** 2
    i = int(np.argmin(h))
    big = np.where(cities[5] >= 100_000, h, np.inf)
    j = int(np.argmin(big))
    km = lambda k: 6371 * 2 * math.asin(math.sqrt(min(1.0, h[k])))
    return i, km(i), (cities[2][j] if km(j) <= 40 else ""), km(j)


def main(ticon_path, cities_path, ram_path, out_path):
    gauges = [g for g in read_ticon(ticon_path) if g["years"] >= MIN_YEARS
              and sum(g["c"].get(n, (0, 0))[0] for n in ("M2", "S2", "K1", "O1")) >= MIN_TIDE_M
              and not any(dist(g["lat"], g["lon"], a, b) <= CURATED_KM for a, b in CURATED)]
    # Plusieurs fournisseurs pour un même marégraphe : on garde la série la plus longue.
    gauges.sort(key=lambda g: -g["years"])
    kept = []
    grid = defaultdict(list)
    for g in gauges:
        cell = (round(g["lat"] * 10), round(g["lon"] * 10))
        near = [k for dx in (-1, 0, 1) for dy in (-1, 0, 1) for k in grid[(cell[0] + dx, cell[1] + dy)]]
        if any(dist(g["lat"], g["lon"], k["lat"], k["lon"]) <= DEDUP_KM for k in near):
            continue
        grid[cell].append(g)
        kept.append(g)

    ram = list(csv.DictReader(open(ram_path, encoding="utf-8"), delimiter="\t"))
    cities = read_cities(cities_path)
    rows = []
    for g in kept:
        lat, lon = g["lat"], g["lon"]
        i, km, city, city_km = nearest_city(cities, lat, lon)
        cc = cities[3][i]
        tz = cities[4][i] if km < 300 else ("Etc/GMT" if round(lon / 15) == 0 else f"Etc/GMT{-round(lon / 15):+d}")
        r = min(ram, key=lambda r: dist(lat, lon, float(r["LATITUDE"]), float(r["LONGITUDE"])))
        if dist(lat, lon, float(r["LATITUDE"]), float(r["LONGITUDE"])) <= RAM_KM and r["NM"]:
            name, zone, z0, datum = r["SITE"], r["ZONE"], float(r["NM"]), "Z"
            cc = "AQ" if lat < -60 else cc  # Terre Adélie
            coef = "1" if 43 < lat < 52 and -6 < lon < 3 else "0"  # Atlantique, Manche, mer du Nord françaises
        else:
            name = cities[2][i] if km < 15 else f"{cities[2][i]} (à {round(km)} km)"
            if city_km <= 10 and city not in name:
                name = f"{city} – {name}"  # quartier d'une grande ville : « Sydney – Kirribilli »
            zone, z0, datum, coef = "", -lowest_tide(g["c"]), "L", "0"
        consts = " ".join(f"{NAMES.index(n)}:{round(a * 1000)}:{round(p * 10)}"
                          for n, (a, p) in sorted(g["c"].items()) if a >= MIN_AMP_M)
        rows.append([f"t{lat:.3f}{lon:+.3f}", name, cc, zone, f"{lat:.3f}", f"{lon:.3f}", tz, f"{z0:.2f}", datum,
                     coef, f"{g['start']}–{g['end']}", city if city not in name else "", consts])

    # Même nom dans un même pays : numéroté du nord au sud.
    groups = defaultdict(list)
    for row in rows:
        groups[(row[1], row[2])].append(row)
    for same in groups.values():
        if len(same) > 1:
            for k, row in enumerate(sorted(same, key=lambda x: -float(x[4])), 1):
                row[1] = f"{row[1]} ({k})"

    rows.sort(key=lambda x: (x[2], x[1]))
    text = "#" + " ".join(NAMES) + "\n" + "".join("\t".join(row) + "\n" for row in rows)
    with open(out_path, "wb") as fh, gzip.GzipFile(fileobj=fh, mode="wb", compresslevel=9, mtime=0, filename="") as out:
        out.write(text.encode("utf-8"))  # mtime=0 : fichier identique d'une génération à l'autre
    print(f"{len(rows)} marégraphes ({sum(r[8] == 'Z' for r in rows)} avec zéro hydrographique Shom)", file=sys.stderr)


if __name__ == "__main__":
    main(*sys.argv[1:5])
