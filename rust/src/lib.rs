//! Cœur de calcul des marées en Rust, exposé à l'application Android par JNI
//! (objet Kotlin com.tidalwatch.core.rust.RustCore).

pub mod astro;
pub mod predictor;

use jni::objects::{JClass, JDoubleArray, JObjectArray, JString};
use jni::sys::{jboolean, jdouble, jdoubleArray, jlong, jlongArray};
use jni::JNIEnv;
use predictor::{Constituent, Predictor};

fn build(env: &mut JNIEnv, names: &JObjectArray, amps: &JDoubleArray, phases: &JDoubleArray, mean: f64) -> jni::errors::Result<Predictor> {
    let n = env.get_array_length(names)? as usize;
    let mut a = vec![0.0; n];
    let mut p = vec![0.0; n];
    env.get_double_array_region(amps, 0, &mut a)?;
    env.get_double_array_region(phases, 0, &mut p)?;
    let mut ks = Vec::with_capacity(n);
    for i in 0..n {
        let o = env.get_object_array_element(names, i as i32)?;
        let name: String = env.get_string(&JString::from(o))?.into();
        ks.push(Constituent { name, amplitude: a[i], phase: p[i] });
    }
    Ok(Predictor::new(mean, ks))
}

fn to_java(env: &mut JNIEnv, v: &[f64]) -> jni::errors::Result<jdoubleArray> {
    let out = env.new_double_array(v.len() as i32)?;
    env.set_double_array_region(&out, 0, v)?;
    Ok(out.into_raw())
}

/// Une erreur JNI laisse une exception Java en attente : on renvoie null, Kotlin la verra.
fn or_null(r: jni::errors::Result<jdoubleArray>) -> jdoubleArray { r.unwrap_or(std::ptr::null_mut()) }

/// Extrema à plat : [instant (s), hauteur (m), 1 = pleine mer / 0 = basse mer] × n.
#[no_mangle]
pub extern "system" fn Java_com_tidalwatch_core_rust_RustCore_extrema<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, names: JObjectArray<'l>, amps: JDoubleArray<'l>, phases: JDoubleArray<'l>,
    mean: jdouble, from: jlong, span: jlong,
) -> jdoubleArray {
    let r = build(&mut env, &names, &amps, &phases, mean).and_then(|p| {
        let flat: Vec<f64> = p.extrema(from, span).iter()
            .flat_map(|e| [e.time as f64, e.height, if e.high { 1.0 } else { 0.0 }]).collect();
        to_java(&mut env, &flat)
    });
    or_null(r)
}

/// Hauteurs (m) aux instants from, from+step, … jusqu'à from+span inclus.
#[no_mangle]
pub extern "system" fn Java_com_tidalwatch_core_rust_RustCore_series<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, names: JObjectArray<'l>, amps: JDoubleArray<'l>, phases: JDoubleArray<'l>,
    mean: jdouble, from: jlong, span: jlong, step: jlong,
) -> jdoubleArray {
    let r = build(&mut env, &names, &amps, &phases, mean).and_then(|p| to_java(&mut env, &p.series(from, span, step)));
    or_null(r)
}

#[no_mangle]
pub extern "system" fn Java_com_tidalwatch_core_rust_RustCore_nextPhaseTime(_e: JNIEnv, _c: JClass, from: jlong, target: jdouble) -> jlong {
    astro::next_phase_time(from, target)
}

/// Long.MIN_VALUE (RustCore.NONE) : jour ou nuit polaire.
#[no_mangle]
pub extern "system" fn Java_com_tidalwatch_core_rust_RustCore_sunEvent(
    _e: JNIEnv, _c: JClass, noon: jlong, lat: jdouble, lon: jdouble, rising: jboolean,
) -> jlong {
    astro::sun_event(noon, lat, lon, rising != 0).unwrap_or(i64::MIN)
}

#[no_mangle]
pub extern "system" fn Java_com_tidalwatch_core_rust_RustCore_photoDay(
    mut env: JNIEnv, _c: JClass, start: jlong, end: jlong, lat: jdouble, lon: jdouble,
) -> jdoubleArray {
    let v = astro::photo_day(start, end, lat, lon);
    or_null(to_java(&mut env, &v))
}

#[no_mangle]
pub extern "system" fn Java_com_tidalwatch_core_rust_RustCore_darkSky(
    env: JNIEnv, _c: JClass, from: jlong, to: jlong, lat: jdouble, lon: jdouble,
) -> jlongArray {
    let v: Vec<i64> = astro::dark_sky(from, to, lat, lon).map_or(vec![], |(a, b)| vec![a, b]);
    let r = env.new_long_array(v.len() as i32).and_then(|out| {
        env.set_long_array_region(&out, 0, &v)?;
        Ok(out.into_raw())
    });
    r.unwrap_or(std::ptr::null_mut())
}
