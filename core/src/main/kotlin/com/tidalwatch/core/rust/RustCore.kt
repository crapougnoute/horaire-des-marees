package com.tidalwatch.core.rust

/**
 * Pont JNI vers le cœur de calcul Rust (dossier rust/, bibliothèque libmarees.so) : marées, soleil, lune.
 * Si la bibliothèque est absente (tests JVM sans compilation Rust), le calcul Kotlin équivalent prend le relais.
 * Temps : secondes pour les marées, millisecondes pour l'astronomie (comme le code Kotlin d'origine).
 */
internal object RustCore {
    val available: Boolean = runCatching { System.loadLibrary("marees") }.isSuccess

    /** Calcul par Rust si la bibliothèque est chargée ; les tests le désactivent pour comparer avec Kotlin. */
    @Volatile
    var enabled: Boolean = available

    /** Valeur renvoyée par [sunEvent] pour un jour ou une nuit polaire. */
    const val NONE = Long.MIN_VALUE

    /** [instant (s), hauteur (m), 1 = pleine mer / 0 = basse mer] × n. */
    @JvmStatic external fun extrema(names: Array<String>, amps: DoubleArray, phases: DoubleArray, meanLevel: Double, from: Long, span: Long): DoubleArray?

    /** Hauteurs aux instants from, from+step… jusqu'à from+span inclus. */
    @JvmStatic external fun series(names: Array<String>, amps: DoubleArray, phases: DoubleArray, meanLevel: Double, from: Long, span: Long, step: Long): DoubleArray?

    @JvmStatic external fun nextPhaseTime(fromMs: Long, targetDeg: Double): Long

    @JvmStatic external fun sunEvent(noonMs: Long, lat: Double, lon: Double, rising: Boolean): Long

    /** 20 valeurs, NaN = absent : voir photo_day dans rust/src/astro.rs. */
    @JvmStatic external fun photoDay(startMs: Long, endMs: Long, lat: Double, lon: Double): DoubleArray?

    /** [début, fin] en ms, ou tableau vide. */
    @JvmStatic external fun darkSky(fromMs: Long, toMs: Long, lat: Double, lon: Double): LongArray?

    /** Catalogue mondial (texte UTF-8 décompressé) : [en-tête des constantes, codes pays…], ou null. */
    @JvmStatic external fun catalogLoad(text: ByteArray): Array<String>?

    @JvmStatic external fun catalogCountries(codes: Array<String>, names: Array<String>)

    /** Ids préfixés de « 1 » (le nom commence par la recherche) ou « 0 ». */
    @JvmStatic external fun catalogSearch(query: String, limit: Int): Array<String>?

    /** « id\tdistance_km » ou null. */
    @JvmStatic external fun catalogNearest(lat: Double, lon: Double): String?

    @JvmStatic external fun catalogLine(id: String): String?
}
