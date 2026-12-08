#!/usr/bin/env python3
"""
Génère core/src/main/kotlin/com/tidalwatch/core/harmonic/HarmonicData.kt à partir de :
  - TICON-3 (Hart-Davis, Dettmering & Seitz 2022, PANGAEA, doi:10.1594/PANGAEA.951610, CC BY 4.0)
    -> constantes harmoniques (amplitude cm, phase de Greenwich en degrés, UTC)
  - RAM du Shom (data.gouv.fr, Licence Ouverte 2.0) -> niveau moyen (NM) au-dessus du zéro hydrographique

Usage : python3 tools/generate_harmonics.py ticon3_france.txt RAM.csv > HarmonicData.kt
Les fichiers bruts sont produits par le workflow « Fetch open tide data » (dossier raw/ du dépôt).
"""
import csv
import math
import sys

# Identifiant du port dans l'app -> nom du site dans la RAM du Shom.
PORTS = {
    "dunkerque": "Dunkerque", "le-havre": "Le Havre", "cherbourg": "Cherbourg", "saint-malo": "Saint-Malo",
    "roscoff": "Roscoff", "brest": "Brest", "concarneau": "Concarneau", "saint-nazaire": "Saint-Nazaire",
    "les-sables": "Les Sables d'Olonne", "la-rochelle": "La Rochelle - La Pallice", "arcachon": "Arcachon",
    "boucau": "Boucau-Bayonne",
}
MAX_KM = 1.5


def dist(a, b, c, d):
    return 6371 * 2 * math.asin(math.sqrt(math.sin(math.radians(c - a) / 2) ** 2 + math.cos(math.radians(a)) * math.cos(math.radians(c)) * math.sin(math.radians(d - b) / 2) ** 2))


def main(ticon_path, ram_path):
    gauges = {}
    for line in open(ticon_path, encoding="utf-8"):
        f = line.split()
        if len(f) < 14:
            continue
        key = (f[0], f[1], f[12], f[13])
        lon = float(f[1])
        g = gauges.setdefault(key, {"lat": float(f[0]), "lon": lon - 360 if lon > 180 else lon, "nobs": int(f[8]),
                                    "period": f"{f[10]}–{f[11]}", "c": {}})
        g["c"][f[2]] = (float(f[3]) / 100.0, float(f[4]))
    ram = {r["SITE"]: r for r in csv.DictReader(open(ram_path, encoding="utf-8"), delimiter="\t")}

    out = ["// FICHIER GÉNÉRÉ par tools/generate_harmonics.py : ne pas modifier à la main.",
           "// Constantes : TICON-3 (Hart-Davis et al. 2022, CC BY 4.0). Niveaux moyens : RAM Shom (Licence Ouverte 2.0).",
           "package com.tidalwatch.core.harmonic", "",
           "internal object HarmonicData {",
           "    val stations: Map<String, HarmonicStation> = mapOf("]
    for pid, site in PORTS.items():
        r = ram[site]
        lat, lon = float(r["LATITUDE"]), float(r["LONGITUDE"])
        near = [g for g in gauges.values() if dist(lat, lon, g["lat"], g["lon"]) <= MAX_KM]
        if not near:
            sys.exit(f"Aucun marégraphe TICON à moins de {MAX_KM} km de {site}")
        g = max(near, key=lambda x: x["nobs"])
        nm = float(r["NM"])
        consts = ", ".join(f'C("{n}", {a:.4f}, {p:.2f})' for n, (a, p) in sorted(g["c"].items()) if a >= 0.001)
        out.append(f'        "{pid}" to HarmonicStation(')
        out.append(f'            meanLevelM = {nm}, gaugeLatitude = {g["lat"]}, gaugeLongitude = {g["lon"]:.3f},')
        out.append(f'            records = "{g["period"]}", ramSite = "{site}",')
        out.append(f'            constituents = listOf({consts}),')
        out.append("        ),")
    out += ["    )", "}", ""]
    sys.stdout.write("\n".join(out))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
