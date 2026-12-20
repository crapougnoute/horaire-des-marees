# Aucune réflexion ni sérialisation dans l'application : les règles par défaut d'Android suffisent.
# Room, WorkManager et Compose fournissent leurs propres règles (consumer rules).

# Cœur Rust (libmarees.so) : les fonctions JNI sont liées par le nom de la classe et des méthodes.
-keep class com.tidalwatch.core.rust.RustCore { native <methods>; }
