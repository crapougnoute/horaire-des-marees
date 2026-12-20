//! Catalogue des ~2 200 marégraphes du monde (resources/tides/world.tsv.gz, texte décompressé par Kotlin) :
//! analyse, recherche insensible aux accents et port le plus proche, sans créer d'objets Java pour chaque station.

use std::collections::HashMap;
use std::sync::RwLock;
use unicode_normalization::char::is_combining_mark;
use unicode_normalization::UnicodeNormalization;

struct Station {
    id: String,
    line: String,
    country: String,
    lat: f64,
    lon: f64,
    name: String,
    /// Nom, grande ville proche, zone, pays : déjà normalisés.
    search: Vec<String>,
}

pub struct Catalog {
    header: String,
    stations: Vec<Station>,
    index: HashMap<String, usize>,
}

static CATALOG: RwLock<Option<Catalog>> = RwLock::new(None);

/// Comme PortCatalog.normalize (Kotlin) : sans accents, minuscules, tout sauf a-z0-9 → une espace.
pub fn normalize(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    let mut space = false;
    for c in s.nfd().filter(|c| !is_combining_mark(*c)).flat_map(char::to_lowercase) {
        if c.is_ascii_lowercase() || c.is_ascii_digit() {
            if space && !out.is_empty() { out.push(' '); }
            space = false;
            out.push(c);
        } else {
            space = true;
        }
    }
    out
}

impl Catalog {
    /// Lignes invalides ignorées, comme côté Kotlin. Colonnes : id, nom, pays, zone, lat, lon, fuseau,
    /// niveau moyen, réf., coefficient, période, grande ville proche, constantes.
    pub fn parse(text: &str) -> Catalog {
        let mut header = String::new();
        let mut stations = Vec::with_capacity(2400);
        let mut index = HashMap::with_capacity(2400);
        for line in text.lines() {
            if let Some(h) = line.strip_prefix('#') { header = h.to_string(); continue; }
            let f: Vec<&str> = line.split('\t').collect();
            if f.len() < 13 { continue; }
            let (Ok(lat), Ok(lon)) = (f[4].parse::<f64>(), f[5].parse::<f64>()) else { continue };
            if f[7].parse::<f64>().is_err() { continue; }
            let mut search = vec![normalize(f[1]), normalize(f[11])];
            if !f[3].trim().is_empty() { search.push(normalize(f[3])); }
            if index.contains_key(f[0]) { continue; }
            index.insert(f[0].to_string(), stations.len());
            stations.push(Station {
                id: f[0].to_string(), line: line.to_string(), country: f[2].to_string(), lat, lon,
                name: search[0].clone(), search,
            });
        }
        Catalog { header, stations, index }
    }

    /// Codes pays distincts (dans l'ordre d'apparition) : Kotlin fournit leurs noms français.
    pub fn countries(&self) -> Vec<String> {
        let mut seen = Vec::new();
        for s in &self.stations { if !seen.contains(&s.country) { seen.push(s.country.clone()); } }
        seen
    }

    /// Ajoute le nom français du pays à la recherche.
    pub fn set_countries(&mut self, names: &HashMap<String, String>) {
        for s in &mut self.stations {
            if let Some(n) = names.get(&s.country) {
                let n = normalize(n);
                if !s.search.contains(&n) { s.search.push(n); }
            }
        }
    }

    /// Ids des stations contenant la recherche, celles dont le nom commence par elle d'abord (ordre du fichier).
    pub fn search(&self, query: &str, limit: usize) -> Vec<(String, bool)> {
        let q = normalize(query);
        if q.is_empty() { return vec![]; }
        let mut first = Vec::new();
        let mut rest = Vec::new();
        for s in &self.stations {
            if !s.search.iter().any(|t| t.contains(&q)) { continue; }
            if s.name.starts_with(&q) { first.push((s.id.clone(), true)); } else { rest.push((s.id.clone(), false)); }
            if first.len() >= limit { break; }
        }
        first.extend(rest);
        first.truncate(limit);
        first
    }

    /// Station la plus proche (haversine, km).
    pub fn nearest(&self, lat: f64, lon: f64) -> Option<(&str, f64)> {
        self.stations.iter()
            .map(|s| (s.id.as_str(), distance_km(lat, lon, s.lat, s.lon)))
            .min_by(|a, b| a.1.total_cmp(&b.1))
    }

    pub fn line(&self, id: &str) -> Option<&str> { self.index.get(id).map(|&i| self.stations[i].line.as_str()) }

    pub fn header(&self) -> &str { &self.header }
}

pub fn distance_km(lat1: f64, lon1: f64, lat2: f64, lon2: f64) -> f64 {
    let d_lat = (lat2 - lat1).to_radians();
    let d_lon = (lon2 - lon1).to_radians();
    let a = (d_lat / 2.0).sin().powi(2) + lat1.to_radians().cos() * lat2.to_radians().cos() * (d_lon / 2.0).sin().powi(2);
    2.0 * 6371.0 * a.sqrt().asin()
}

pub fn install(c: Catalog) { *CATALOG.write().unwrap_or_else(|e| e.into_inner()) = Some(c); }

pub fn with<R>(f: impl FnOnce(&Catalog) -> R) -> Option<R> {
    CATALOG.read().unwrap_or_else(|e| e.into_inner()).as_ref().map(f)
}

pub fn with_mut<R>(f: impl FnOnce(&mut Catalog) -> R) -> Option<R> {
    CATALOG.write().unwrap_or_else(|e| e.into_inner()).as_mut().map(f)
}

#[cfg(test)]
mod tests {
    use super::*;

    const DATA: &str = "#M2 S2\n\
a\tSaint-Malo\tFR\tBretagne\t48.64\t-2.03\tEurope/Paris\t6.8\tZ\t1\t2000-2010\tSaint-Malo\t0:3000:100\n\
b\tSantander\tES\t\t43.46\t-3.80\tEurope/Madrid\t2.9\tL\t0\t2000-2010\tSantander\t0:1000:100\n\
bad line\n\
c\tBrest\tFR\tFinistère\t48.38\t-4.49\tEurope/Paris\t4.3\tZ\t1\t2000-2010\tBrest\t0:2000:100\n";

    #[test]
    fn normalizes_like_kotlin() {
        assert_eq!(normalize("  Les Sables-d'Olonne "), "les sables d olonne");
        assert_eq!(normalize("Finistère – Iroise"), "finistere iroise");
        assert_eq!(normalize("ÉTEL"), "etel");
    }

    #[test]
    fn parses_searches_and_finds_nearest() {
        let mut c = Catalog::parse(DATA);
        assert_eq!(c.header(), "M2 S2");
        assert_eq!(c.stations.len(), 3);
        assert_eq!(c.countries(), vec!["FR", "ES"]);
        c.set_countries(&HashMap::from([("ES".to_string(), "Espagne".to_string())]));
        // « san » : Santander seulement (« saint malo » ne contient pas « san »).
        let r = c.search("san", 10);
        assert_eq!(r, vec![("b".to_string(), true)]);
        assert_eq!(c.search("espagne", 10), vec![("b".to_string(), false)]);
        assert_eq!(c.search("finistere", 10), vec![("c".to_string(), false)]);
        assert_eq!(c.nearest(48.4, -4.5).unwrap().0, "c");
        assert!(c.line("a").unwrap().starts_with("a\tSaint-Malo"));
        assert!(c.line("zz").is_none());
    }
}
