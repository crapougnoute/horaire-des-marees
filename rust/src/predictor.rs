//! Prédiction harmonique : h(t) = Z0 + Σ f·H·cos(V0 + u − g).
//! Portage fidèle de HarmonicPredictor.kt (mêmes formules, mêmes arrondis) : temps en secondes UTC.

use std::cell::Cell;
use std::f64::consts::PI;

const DEG: f64 = PI / 180.0;
const DAY: i64 = 86_400;

/// Arguments astronomiques (degrés) au temps t.
#[derive(Clone, Copy)]
pub struct Astro { t: f64, s: f64, h: f64, p: f64, n: f64, p1: f64 }

impl Astro {
    pub fn at(epoch: i64) -> Astro {
        let jd = epoch as f64 / 86_400.0 + 2440587.5;
        let c = (jd - 2451545.0) / 36525.0;
        let hours = epoch.rem_euclid(DAY) as f64 / 3600.0;
        Astro {
            t: 180.0 + 15.0 * hours,
            s: 218.3164477 + 481267.88123421 * c,
            h: 280.46646 + 36000.76983 * c,
            p: 83.3532465 + 4069.0137287 * c,
            n: 125.04452 - 1934.136261 * c,
            p1: 282.93735 + 1.71946 * c,
        }
    }
}

/// V0 d'une constituante (Schureman) ; None si la constituante est inconnue.
pub fn argument(name: &str, a: &Astro) -> Option<f64> {
    let Astro { t, s, h, p, p1, .. } = *a;
    Some(match name {
        "SA" => h, "SSA" => 2.0 * h, "MM" => s - p, "MSF" => 2.0 * s - 2.0 * h, "MF" => 2.0 * s,
        "MTM" => 3.0 * s - p, "MSQ" => 4.0 * s - 2.0 * h,
        "2Q1" => t - 4.0 * s + h + 2.0 * p + 90.0, "Q1" => t - 3.0 * s + h + p + 90.0,
        "O1" => t - 2.0 * s + h + 90.0, "M1" => t - s + h + p - 90.0, "P1" => t - h + 90.0, "S1" => t,
        "K1" => t + h - 90.0, "J1" => t + s + h - p - 90.0, "OO1" => t + 2.0 * s + h - 90.0,
        "EP2" => 2.0 * t - 5.0 * s + 4.0 * h + p, "2N2" => 2.0 * t - 4.0 * s + 2.0 * h + 2.0 * p,
        "MI2" => 2.0 * t - 4.0 * s + 4.0 * h, "N2" => 2.0 * t - 3.0 * s + 2.0 * h + p,
        "NI2" => 2.0 * t - 3.0 * s + 4.0 * h - p, "M2" => 2.0 * t - 2.0 * s + 2.0 * h,
        "MA2" => 2.0 * t - 2.0 * s + h, "MB2" => 2.0 * t - 2.0 * s + 3.0 * h,
        "LM2" => 2.0 * t - s + p + 180.0, "L2" => 2.0 * t - s + 2.0 * h - p + 180.0,
        "T2" => 2.0 * t - h + p1, "S2" => 2.0 * t, "R2" => 2.0 * t + h - p1 + 180.0,
        "K2" => 2.0 * t + 2.0 * h, "MKS" => 2.0 * t - 2.0 * s + 4.0 * h,
        "M3" => 3.0 * t - 3.0 * s + 3.0 * h, "S3" => 3.0 * t,
        "MN4" => 4.0 * t - 5.0 * s + 4.0 * h + p, "M4" => 4.0 * t - 4.0 * s + 4.0 * h,
        "N4" => 4.0 * t - 6.0 * s + 4.0 * h + 2.0 * p, "MS4" => 4.0 * t - 2.0 * s + 2.0 * h, "S4" => 4.0 * t,
        "M6" => 6.0 * t - 6.0 * s + 6.0 * h, "M8" => 8.0 * t - 8.0 * s + 8.0 * h,
        _ => return None,
    })
}

fn c(x: f64) -> f64 { (x * DEG).cos() }
fn s(x: f64) -> f64 { (x * DEG).sin() }

/// L2 dépend aussi du périgée lunaire (Schureman, éq. 215 et 214).
fn l2(a: &Astro, f_m2: f64, u_m2: f64) -> (f64, f64) {
    let n = a.n.to_radians();
    let i = (0.91370 - 0.03569 * n.cos()).acos();
    let nu = (0.08968 * n.sin() / i.sin()).asin();
    let xi = n - 2.0 * (0.64412 * (n / 2.0).tan()).atan() - nu;
    let big_p = a.p.to_radians() - xi;
    let t2 = (i / 2.0).tan().powi(2);
    let ra_inv = (1.0 - 12.0 * t2 * (2.0 * big_p).cos() + 36.0 * t2 * t2).sqrt();
    let r = (2.0 * big_p).sin().atan2(1.0 / (6.0 * t2) - (2.0 * big_p).cos()).to_degrees();
    (f_m2 * ra_inv, u_m2 - r)
}

/// Corrections nodales f (facteur) et u (degrés).
pub fn nodal(name: &str, a: &Astro) -> (f64, f64) {
    let n = a.n;
    let f_m2 = 1.0004 - 0.0373 * c(n) + 0.0002 * c(2.0 * n);
    let u_m2 = -2.14 * s(n);
    let f_o1 = 1.0089 + 0.1871 * c(n) - 0.0147 * c(2.0 * n) + 0.0014 * c(3.0 * n);
    let u_o1 = 10.80 * s(n) - 1.34 * s(2.0 * n) + 0.19 * s(3.0 * n);
    let f_k1 = 1.0060 + 0.1150 * c(n) - 0.0088 * c(2.0 * n) + 0.0006 * c(3.0 * n);
    let u_k1 = -8.86 * s(n) + 0.68 * s(2.0 * n) - 0.07 * s(3.0 * n);
    let f_k2 = 1.0241 + 0.2863 * c(n) + 0.0083 * c(2.0 * n) - 0.0015 * c(3.0 * n);
    let u_k2 = -17.74 * s(n) + 0.68 * s(2.0 * n) - 0.04 * s(3.0 * n);
    let f_mf = 1.043 + 0.414 * c(n);
    let u_mf = -23.7 * s(n) + 2.7 * s(2.0 * n) - 0.4 * s(3.0 * n);
    match name {
        "SA" | "SSA" | "S1" | "P1" | "S2" | "T2" | "R2" | "S3" | "S4" => (1.0, 0.0),
        "MM" => (1.0 - 0.130 * c(n), 0.0),
        "MF" | "MTM" | "MSQ" => (f_mf, u_mf),
        "MSF" => (f_m2, -u_m2),
        "O1" | "Q1" | "2Q1" | "M1" => (f_o1, u_o1),
        "K1" => (f_k1, u_k1),
        "J1" => (1.0129 + 0.1676 * c(n) - 0.0170 * c(2.0 * n) + 0.0016 * c(3.0 * n),
                 -12.94 * s(n) + 1.34 * s(2.0 * n) - 0.19 * s(3.0 * n)),
        "OO1" => (1.1027 + 0.6504 * c(n) + 0.0317 * c(2.0 * n) - 0.0014 * c(3.0 * n),
                  -36.68 * s(n) + 4.02 * s(2.0 * n) - 0.57 * s(3.0 * n)),
        "K2" => (f_k2, u_k2),
        "MKS" => (f_m2 * f_k2, u_m2 + u_k2),
        "M3" => (f_m2.powf(1.5), 1.5 * u_m2),
        "M4" | "MN4" | "N4" => (f_m2 * f_m2, 2.0 * u_m2),
        "MS4" => (f_m2, u_m2),
        "L2" => l2(a, f_m2, u_m2),
        "M6" => (f_m2.powi(3), 3.0 * u_m2),
        "M8" => (f_m2.powi(4), 4.0 * u_m2),
        _ => (f_m2, u_m2),
    }
}

/// Constituante : nom, amplitude (m), phase de Greenwich (degrés).
pub struct Constituent { pub name: String, pub amplitude: f64, pub phase: f64 }

#[derive(Clone, PartialEq, Debug)]
pub struct Extremum { pub time: i64, pub height: f64, pub high: bool }

/// f, u, vitesse et V0 d'un jour UTC : la variation est lente, un calcul par jour suffit.
struct Day { day: i64, coef: Vec<(f64, f64, f64, f64)> } // (f, u, vitesse °/h, V0 à 0 h)

pub struct Predictor { mean_level: f64, terms: Vec<Constituent>, cache: Cell<Option<Box<Day>>> }

impl Predictor {
    pub fn new(mean_level: f64, constituents: Vec<Constituent>) -> Self {
        let a = Astro::at(0);
        let terms = constituents.into_iter().filter(|k| argument(&k.name, &a).is_some()).collect();
        Predictor { mean_level, terms, cache: Cell::new(None) }
    }

    fn prepare(&self, day: i64) -> Box<Day> {
        let a0 = Astro::at(day * DAY);
        let a1 = Astro::at(day * DAY + 3600);
        let coef = self.terms.iter().map(|k| {
            let v = argument(&k.name, &a0).unwrap();
            let sp = ((argument(&k.name, &a1).unwrap() - v) % 360.0 + 360.0) % 360.0;
            let (f, u) = nodal(&k.name, &a0);
            (f, u, sp, v)
        }).collect();
        Box::new(Day { day, coef })
    }

    pub fn height(&self, t: i64) -> f64 {
        let day = t.div_euclid(DAY);
        let d = match self.cache.take() { Some(d) if d.day == day => d, _ => self.prepare(day) };
        let hours = (t - day * DAY) as f64 / 3600.0;
        let mut h = self.mean_level;
        for (k, &(f, u, sp, v0)) in self.terms.iter().zip(&d.coef) {
            h += f * k.amplitude * ((v0 + sp * hours + u - k.phase) * DEG).cos();
        }
        self.cache.set(Some(d));
        h
    }

    /// Hauteurs régulières sur [from, from+span] (bornes incluses).
    pub fn series(&self, from: i64, span: i64, step: i64) -> Vec<f64> {
        if step <= 0 || span < 0 { return Vec::new() } // évite un arrêt brutal (panic = abort)
        self.sweep(from, span / step + 1, step)
    }

    /// `n` hauteurs à pas régulier. Au lieu d'un cosinus par constituante et par point, chaque phase avance
    /// par rotation (cos(a+δ) = cos a·cos δ − sin a·sin δ) : 4 multiplications au lieu d'un cosinus.
    /// Repartie de cosinus exacts à chaque jour UTC (nouveaux f, u, V0) : l'erreur reste < 1e-12 m.
    fn sweep(&self, from: i64, n: i64, step: i64) -> Vec<f64> {
        let mut out = Vec::with_capacity(n.max(0) as usize);
        let mut k = 0;
        while k < n {
            let t = from + k * step;
            let day = t.div_euclid(DAY);
            let d = match self.cache.take() { Some(d) if d.day == day => d, _ => self.prepare(day) };
            let hours = (t - day * DAY) as f64 / 3600.0;
            let mut rot: Vec<[f64; 4]> = self.terms.iter().zip(&d.coef).map(|(c, &(f, u, sp, v0))| {
                let a = (v0 + sp * hours + u - c.phase) * DEG;
                let da = sp * step as f64 / 3600.0 * DEG;
                [f * c.amplitude * a.cos(), f * c.amplitude * a.sin(), da.cos(), da.sin()]
            }).collect();
            while k < n && (from + k * step).div_euclid(DAY) == day {
                out.push(self.mean_level + rot.iter().map(|r| r[0]).sum::<f64>());
                for r in rot.iter_mut() {
                    let (c, s) = (r[0], r[1]);
                    r[0] = c * r[2] - s * r[3];
                    r[1] = s * r[2] + c * r[3];
                }
                k += 1;
            }
            self.cache.set(Some(d));
        }
        out
    }

    /// Pleines et basses mers : balayage toutes les 6 min, affinage par section dorée,
    /// puis extrema alternés (doubles pleines mers : on garde la plus marquée).
    pub fn extrema(&self, from: i64, span: i64) -> Vec<Extremum> {
        const STEP: i64 = 360;
        let n = span / STEP;
        if n < 1 { return Vec::new() }
        let grid = self.sweep(from, n + 1, STEP);
        let mut out: Vec<Extremum> = Vec::new();
        let (mut prev, mut cur) = (grid[0], grid[1]);
        for k in 1..n {
            let next = grid[(k + 1) as usize];
            let is_max = cur > prev && cur >= next;
            let is_min = cur < prev && cur <= next;
            if is_max || is_min {
                let t = self.refine(from + (k - 1) * STEP, from + (k + 1) * STEP, is_max);
                let e = Extremum { time: t, height: self.height(t), high: is_max };
                match out.last_mut() {
                    Some(last) if last.high == e.high => {
                        if (e.high && e.height > last.height) || (!e.high && e.height < last.height) { *last = e }
                    }
                    _ => out.push(e),
                }
            }
            prev = cur;
            cur = next;
        }
        out
    }

    fn refine(&self, a: i64, b: i64, max: bool) -> i64 {
        let (mut lo, mut hi) = (a as f64, b as f64);
        let g = (5f64.sqrt() - 1.0) / 2.0;
        let f = |x: f64| { let h = self.height(x as i64); if max { -h } else { h } };
        let (mut x1, mut x2) = (hi - g * (hi - lo), lo + g * (hi - lo));
        let (mut f1, mut f2) = (f(x1), f(x2));
        while hi - lo > 5.0 {
            if f1 < f2 { hi = x2; x2 = x1; f2 = f1; x1 = hi - g * (hi - lo); f1 = f(x1) }
            else { lo = x1; x1 = x2; f1 = f2; x2 = lo + g * (hi - lo); f2 = f(x2) }
        }
        // Arrondi à la minute, comme les annuaires.
        let sec = ((lo + hi) / 2.0) as i64;
        ((sec as f64 / 60.0).round() as i64) * 60
    }
}
