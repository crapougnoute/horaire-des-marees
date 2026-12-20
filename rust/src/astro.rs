//! Soleil et Lune : portage fidèle de SunCalculator.kt, MoonCalculator.kt et SkyCalculator.kt
//! (formules basse précision de Meeus et du NOAA). Temps en millisecondes UTC, comme côté Kotlin.

const MS_DAY: f64 = 86_400_000.0;
pub const SYNODIC_MONTH_DAYS: f64 = 29.530588853;
/// Hauteur géocentrique de la lune à son lever (Meeus : 0,7275 × parallaxe − 0,5667°).
const MOONRISE_ALTITUDE: f64 = 0.125;
const STEP: i64 = 600_000; // 10 min

fn norm(d: f64) -> f64 { (d % 360.0 + 360.0) % 360.0 }
fn s(d: f64) -> f64 { d.to_radians().sin() }
fn jc(ms: i64) -> f64 { (ms as f64 / MS_DAY + 2440587.5 - 2451545.0) / 36525.0 }

pub fn sun_longitude(ms: i64) -> f64 {
    let t = jc(ms);
    let l0 = 280.46646 + 36000.76983 * t + 0.0003032 * t * t;
    let m = 357.52911 + 35999.05029 * t - 0.0001537 * t * t;
    let c = (1.914602 - 0.004817 * t) * s(m) + (0.019993 - 0.000101 * t) * s(2.0 * m) + 0.000289 * s(3.0 * m);
    norm(l0 + c)
}

pub fn moon_longitude(ms: i64) -> f64 {
    let t = jc(ms);
    let lp = 218.3164477 + 481267.88123421 * t;
    let d = 297.8501921 + 445267.1114034 * t;
    let m = 357.5291092 + 35999.0502909 * t;
    let mp = 134.9633964 + 477198.8675055 * t;
    let f = 93.2720950 + 483202.0175233 * t;
    norm(lp + 6.288774 * s(mp) + 1.274027 * s(2.0 * d - mp) + 0.658314 * s(2.0 * d) + 0.213618 * s(2.0 * mp)
        - 0.185116 * s(m) - 0.114332 * s(2.0 * f) + 0.058793 * s(2.0 * d - 2.0 * mp) + 0.057066 * s(2.0 * d - m - mp)
        + 0.053322 * s(2.0 * d + mp) + 0.045758 * s(2.0 * d - m) - 0.040923 * s(m - mp) - 0.034720 * s(d)
        - 0.030383 * s(m + mp) + 0.015327 * s(2.0 * d - 2.0 * f) + 0.010980 * s(mp - 2.0 * f)
        + 0.010675 * s(4.0 * d - mp) + 0.010034 * s(3.0 * mp) + 0.008548 * s(4.0 * d - 2.0 * mp))
}

pub fn moon_latitude(ms: i64) -> f64 {
    let t = jc(ms);
    let d = 297.8501921 + 445267.1114034 * t;
    let mp = 134.9633964 + 477198.8675055 * t;
    let f = 93.2720950 + 483202.0175233 * t;
    5.128122 * s(f) + 0.280602 * s(mp + f) + 0.277693 * s(mp - f) + 0.173237 * s(2.0 * d - f)
        + 0.055413 * s(2.0 * d - mp + f) + 0.046271 * s(2.0 * d - mp - f) + 0.032573 * s(2.0 * d + f)
        + 0.017198 * s(2.0 * mp + f) + 0.009266 * s(2.0 * d + mp - f) + 0.008822 * s(2.0 * mp - f)
}

pub fn elongation(ms: i64) -> f64 { norm(moon_longitude(ms) - sun_longitude(ms)) }

/// Prochain instant (après `from`) où l'élongation vaut `target` degrés.
pub fn next_phase_time(from: i64, target: f64) -> i64 {
    let diff = |t: i64| norm(elongation(t) - target + 180.0) - 180.0;
    let mut days = norm(target - elongation(from)) / 360.0 * SYNODIC_MONTH_DAYS;
    if days < 0.05 { days += SYNODIC_MONTH_DAYS }
    let guess = from + (days * MS_DAY) as i64;
    let (mut lo, mut hi) = (guess - 2 * 86_400_000, guess + 2 * 86_400_000);
    if lo < from { lo = from + 1000 }
    for _ in 0..40 {
        let mid = lo + (hi - lo) / 2;
        if diff(mid) < 0.0 { lo = mid } else { hi = mid }
    }
    lo
}

/// (hauteur, azimut) en degrés ; azimut 0 = nord, 90 = est.
pub fn horizontal(ms: i64, lat: f64, lon: f64, ecl_lon: f64, ecl_lat: f64) -> (f64, f64) {
    let d = ms as f64 / MS_DAY + 2440587.5 - 2451545.0;
    let eps = (23.439 - 0.0000004 * d).to_radians();
    let (l, b) = (ecl_lon.to_radians(), ecl_lat.to_radians());
    let ra = (l.sin() * eps.cos() - b.tan() * eps.sin()).atan2(l.cos());
    let dec = (b.sin() * eps.cos() + b.cos() * eps.sin() * l.sin()).asin();
    let h = (280.46061837 + 360.98564736629 * d + lon).to_radians() - ra;
    let phi = lat.to_radians();
    let alt = (phi.sin() * dec.sin() + phi.cos() * dec.cos() * h.cos()).asin();
    let az = h.sin().atan2(h.cos() * phi.sin() - dec.tan() * phi.cos()) + std::f64::consts::PI;
    (alt.to_degrees(), (az.to_degrees() + 360.0) % 360.0)
}

pub fn sun(ms: i64, lat: f64, lon: f64) -> (f64, f64) { horizontal(ms, lat, lon, sun_longitude(ms), 0.0) }
fn geo_moon(ms: i64, lat: f64, lon: f64) -> (f64, f64) { horizontal(ms, lat, lon, moon_longitude(ms), moon_latitude(ms)) }
/// Vue depuis le lieu : parallaxe lunaire ≈ 0,95° retranchée de la hauteur.
pub fn moon(ms: i64, lat: f64, lon: f64) -> (f64, f64) {
    let (alt, az) = geo_moon(ms, lat, lon);
    (alt - 0.95 * alt.to_radians().cos(), az)
}

/// Instants de [from, to) où f franchit `threshold` ; true = en montant.
fn crossings(from: i64, to: i64, threshold: f64, f: &dyn Fn(i64) -> f64) -> Vec<(i64, bool)> {
    let mut out = Vec::new();
    let (mut a, mut fa) = (from, f(from) - threshold);
    while a < to {
        let b = a + STEP;
        let fb = f(b) - threshold;
        if (fa < 0.0) != (fb < 0.0) {
            let (mut lo, mut hi) = (a, b);
            for _ in 0..16 {
                let mid = lo + (hi - lo) / 2;
                if (f(mid) - threshold < 0.0) == (fa < 0.0) { lo = mid } else { hi = mid }
            }
            if lo < to { out.push((lo, fa < 0.0)) }
        }
        a = b;
        fa = fb;
    }
    out
}

/// Moments de lumière, dans l'ordre de l'enum Kotlin PhotoEvent : (hauteur du soleil, en montant ?).
pub const PHOTO_EVENTS: [(f64, bool); 12] = [
    (-18.0, true), (-12.0, true), (-6.0, true), (-4.0, true), (-0.833, true), (6.0, true),
    (6.0, false), (-0.833, false), (-4.0, false), (-6.0, false), (-12.0, false), (-18.0, false),
];

/// Journée photo à plat (NaN = absent) : 12 moments (ordre de PHOTO_EVENTS), midi solaire, hauteur à midi,
/// azimuts lever/coucher du soleil, lever de lune, coucher de lune, azimuts lever/coucher de lune. 20 valeurs.
pub fn photo_day(start: i64, end: i64, lat: f64, lon: f64) -> Vec<f64> {
    let sun_alt = |t: i64| sun(t, lat, lon).0;
    let mut out: Vec<f64> = PHOTO_EVENTS.iter().map(|&(alt, rising)| {
        crossings(start, end, alt, &sun_alt).into_iter().find(|c| c.1 == rising).map_or(f64::NAN, |c| c.0 as f64)
    }).collect();

    // Midi solaire : hauteur maximale (échantillon puis recherche ternaire).
    let (mut noon, mut t) = (start, start);
    while t < end { if sun_alt(t) > sun_alt(noon) { noon = t } t += STEP }
    let (mut lo, mut hi) = (noon - STEP, noon + STEP);
    for _ in 0..30 {
        let (m1, m2) = (lo + (hi - lo) / 3, hi - (hi - lo) / 3);
        if sun_alt(m1) < sun_alt(m2) { lo = m1 } else { hi = m2 }
    }
    let az = |v: f64, f: fn(i64, f64, f64) -> (f64, f64)| if v.is_nan() { f64::NAN } else { f(v as i64, lat, lon).1 };
    let (rise, set) = (out[4], out[7]);
    out.extend([lo as f64, sun_alt(lo), az(rise, sun), az(set, sun)]);

    let moon_alt = |x: i64| geo_moon(x, lat, lon).0;
    let ev = crossings(start, end, MOONRISE_ALTITUDE, &moon_alt);
    let mrise = ev.iter().find(|c| c.1).map_or(f64::NAN, |c| c.0 as f64);
    let mset = ev.iter().find(|c| !c.1).map_or(f64::NAN, |c| c.0 as f64);
    out.extend([mrise, mset, az(mrise, moon), az(mset, moon)]);
    out
}

/// Plus longue période de [from, to) avec soleil sous −18° et lune sous l'horizon (pas de 5 min).
pub fn dark_sky(from: i64, to: i64, lat: f64, lon: f64) -> Option<(i64, i64)> {
    const STEP5: i64 = 300_000;
    let mut best: Option<(i64, i64)> = None;
    let mut open: Option<i64> = None;
    let mut close = |open: &mut Option<i64>, at: i64| {
        if let Some(o) = open.take() {
            if best.map_or(true, |b| at - o > b.1 - b.0) { best = Some((o, at)) }
        }
    };
    let mut t = from;
    while t < to {
        let dark = sun(t, lat, lon).0 < -18.0 && moon(t, lat, lon).0 < -0.5;
        if dark && open.is_none() { open = Some(t) }
        if !dark { close(&mut open, t) }
        t += STEP5;
    }
    close(&mut open, to);
    best.filter(|b| b.1 - b.0 >= STEP5)
}

/// Lever (rising) ou coucher du soleil, algorithme du NOAA ; `noon` = midi UTC du jour. None : jour/nuit polaire.
pub fn sun_event(noon: i64, lat: f64, lon: f64, rising: bool) -> Option<i64> {
    let day_start = noon.div_euclid(86_400_000) * 86_400_000;
    let r = f64::to_radians;
    let mut t = noon;
    for _ in 0..3 {
        let tt = jc(t);
        let l0 = (280.46646 + tt * (36000.76983 + 0.0003032 * tt)) % 360.0;
        let m = 357.52911 + tt * (35999.05029 - 0.0001537 * tt);
        let e = 0.016708634 - tt * (0.000042037 + 0.0000001267 * tt);
        let c = r(m).sin() * (1.914602 - tt * (0.004817 + 0.000014 * tt)) + r(2.0 * m).sin() * (0.019993 - 0.000101 * tt)
            + r(3.0 * m).sin() * 0.000289;
        let omega = 125.04 - 1934.136 * tt;
        let lambda = l0 + c - 0.00569 - 0.00478 * r(omega).sin();
        let eps0 = 23.0 + (26.0 + (21.448 - tt * (46.815 + tt * (0.00059 - tt * 0.001813))) / 60.0) / 60.0;
        let eps = eps0 + 0.00256 * r(omega).cos();
        let decl = (r(eps).sin() * r(lambda).sin()).asin().to_degrees();
        let y = r(eps / 2.0).tan() * r(eps / 2.0).tan();
        let eq_time = 4.0 * (y * (2.0 * r(l0)).sin() - 2.0 * e * r(m).sin() + 4.0 * e * y * r(m).sin() * (2.0 * r(l0)).cos()
            - 0.5 * y * y * (4.0 * r(l0)).sin() - 1.25 * e * e * (2.0 * r(m)).sin()).to_degrees();
        let cos_h = (r(90.833).cos() - r(lat).sin() * r(decl).sin()) / (r(lat).cos() * r(decl).cos());
        if !(-1.0..=1.0).contains(&cos_h) { return None }
        let ha = cos_h.acos().to_degrees();
        let minutes = 720.0 - 4.0 * (lon + if rising { ha } else { -ha }) - eq_time;
        t = day_start + (minutes * 60_000.0) as i64;
    }
    Some(t)
}
