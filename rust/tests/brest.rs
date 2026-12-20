//! Validation contre l'annuaire officiel (Shom, Brest, 7–13 décembre 2026, heures UTC+1, maree.info),
//! mêmes références et tolérances que HarmonicValidationTest.kt : 10 min et 10 cm.

use marees::predictor::{Constituent, Predictor};

const BREST: &[(&str, f64, f64)] = &[
    ("2N2", 0.0569, 72.69),
    ("2Q1", 0.0038, 235.39),
    ("EP2", 0.0196, 89.32),
    ("J1", 0.0024, 123.90),
    ("K1", 0.0643, 75.04),
    ("K2", 0.2136, 145.85),
    ("L2", 0.0638, 102.96),
    ("LM2", 0.0263, 75.82),
    ("M1", 0.0054, 84.36),
    ("M2", 2.0510, 109.00),
    ("M3", 0.0198, 15.88),
    ("M4", 0.0543, 105.82),
    ("M6", 0.0315, 354.59),
    ("M8", 0.0023, 230.95),
    ("MA2", 0.0109, 40.94),
    ("MB2", 0.0124, 102.00),
    ("MF", 0.0105, 175.38),
    ("MI2", 0.0856, 105.03),
    ("MKS", 0.0077, 172.83),
    ("MM", 0.0044, 201.00),
    ("MN4", 0.0193, 60.46),
    ("MS4", 0.0326, 181.85),
    ("MSF", 0.0031, 24.19),
    ("MSQ", 0.0013, 256.38),
    ("MTM", 0.0011, 143.76),
    ("N2", 0.4169, 90.64),
    ("N4", 0.0029, 9.53),
    ("NI2", 0.0778, 86.61),
    ("O1", 0.0659, 327.88),
    ("OO1", 0.0013, 211.82),
    ("P1", 0.0225, 63.64),
    ("Q1", 0.0204, 281.38),
    ("R2", 0.0055, 156.94),
    ("S1", 0.0080, 11.52),
    ("S2", 0.7487, 148.26),
    ("S3", 0.0031, 149.57),
    ("S4", 0.0022, 289.50),
    ("SA", 0.0492, 322.97),
    ("SSA", 0.0201, 99.81),
    ("T2", 0.0418, 138.37),
];

/// (jour, heure, minute en UTC+1, pleine mer ?, hauteur)
const REF: &[(i64, i64, i64, bool, f64)] = &[
    (7, 3, 36, true, 6.39), (7, 9, 57, false, 1.99), (7, 15, 56, true, 6.33), (7, 22, 16, false, 1.97),
    (8, 4, 15, true, 6.52), (8, 10, 37, false, 1.90), (8, 16, 34, true, 6.39), (8, 22, 54, false, 1.94),
    (9, 4, 52, true, 6.60), (9, 11, 14, false, 1.84), (9, 17, 10, true, 6.40), (9, 23, 29, false, 1.94),
    (10, 5, 27, true, 6.63), (10, 11, 50, false, 1.84), (10, 17, 44, true, 6.37), (11, 0, 4, false, 1.98),
    (11, 6, 1, true, 6.59), (11, 12, 25, false, 1.88), (11, 18, 18, true, 6.29), (12, 0, 38, false, 2.07),
    (12, 6, 36, true, 6.50), (12, 13, 0, false, 1.97), (12, 18, 53, true, 6.16), (13, 1, 13, false, 2.19),
    (13, 7, 11, true, 6.36), (13, 13, 35, false, 2.10), (13, 19, 27, true, 6.00),
];

/// 2026-12-01T00:00Z en secondes Unix.
const DEC_1_2026: i64 = 1_796_083_200;

fn utc(day: i64, h: i64, m: i64) -> i64 { DEC_1_2026 + (day - 1) * 86_400 + (h - 1) * 3600 + m * 60 }

#[test]
fn brest_matches_official_table() {
    let p = Predictor::new(4.14, BREST.iter().map(|&(n, a, ph)| Constituent { name: n.into(), amplitude: a, phase: ph }).collect());
    let ev = p.extrema(utc(7, 0, 0), 7 * 86_400);
    let (mut max_dt, mut max_dh) = (0i64, 0f64);
    for &(d, h, m, high, height) in REF {
        let t = utc(d, h, m);
        let e = ev.iter().filter(|e| e.high == high).min_by_key(|e| (e.time - t).abs()).unwrap();
        max_dt = max_dt.max((e.time - t).abs() / 60);
        max_dh = max_dh.max((e.height - height).abs());
    }
    println!("écart max : {max_dt} min, {max_dh:.2} m");
    assert!(max_dt <= 10, "écart horaire {max_dt} min");
    assert!(max_dh <= 0.10, "écart de hauteur {max_dh} m");
}

#[test]
fn bad_step_returns_empty() {
    let p = Predictor::new(0.0, vec![]);
    assert!(p.series(0, 3600, 0).is_empty());
}
