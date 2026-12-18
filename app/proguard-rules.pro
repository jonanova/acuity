# Acuity/Upmix Trainer ProGuard/R8 Rules
# Generated for Stage 1 (P2.4)

# ===============================
# Kotlinx Serialization
# ===============================
-keep class kotlinx.serialization.** { *; }
-keep @kotlinx.serialization.Serializable class * { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
# Keep companion objects for serializers
-keepclassmembers class * {
    companion object *;
}

# ===============================
# AndroidX DataStore
# ===============================
-keep class androidx.datastore.** { *; }
-keep interface androidx.datastore.** { *; }
-keep class androidx.datastore.preferences.** { *; }
-keep class androidx.datastore.preferences.rxjava3.** { *; }
-keep class androidx.datastore.core.** { *; }
-keep class androidx.datastore.migrations.** { *; }
-keep class androidx.datastore.handlers.** { *; }

# ===============================
# RxJava3
# ===============================
-keep class io.reactivex.rxjava3.** { *; }
-keep interface io.reactivex.rxjava3.** { *; }
-dontwarn io.reactivex.rxjava3.**

# ===============================
# Compose Compiler Generated Code
# ===============================
# Keep $stable and $stable annotations
-keep class * {
    @androidx.compose.runtime.Stable *;
    @androidx.compose.runtime.Immutable *;
}

# Keep @Composable functions
-keep @androidx.compose.runtime.Composable class * { *; }
-keep @androidx.compose.runtime.Composable *;

# Keep remember/derivedStateOf internals
-keep class androidx.compose.runtime.** { *; }

# ===============================
# Kotlin Coroutines
# ===============================
-keep class kotlinx.coroutines.** { *; }
-keep interface kotlinx.coroutines.** { *; }
-keepclassmembers class * {
    @kotlinx.coroutines.** *;
}

# ===============================
# App Specific: AudioEngine
# ===============================
-keep class com.upmixtrainer.app.audio.AudioEngine { *; }
-keep class com.upmixtrainer.app.audio.AudioEngine$** { *; }

# ===============================
# App Specific: TrainerStore
# ===============================
-keep interface com.upmixtrainer.training.TrainerStore { *; }
-keep class com.upmixtrainer.app.media.DataStoreTrainerStore { *; }
-keep class com.upmixtrainer.app.media.DataStoreTrainerStoreFactory { *; }
-keep class com.upmixtrainer.training.TrainerSettings { *; }
-keep class com.upmixtrainer.training.TrainingStatistics { *; }
-keep class com.upmixtrainer.training.SessionSummary { *; }
-keep class com.upmixtrainer.training.ListeningProfile { *; }
-keep class com.upmixtrainer.training.ListeningProfile$* { *; }

# ===============================
# App Specific: DSP
# ===============================
-keep class com.upmixtrainer.dsp.BinauralRenderer { *; }
-keep class com.upmixtrainer.dsp.HrtfProvider { *; }
-keep class com.upmixtrainer.dsp.HrtfSet { *; }
-keep class com.upmixtrainer.dsp.VbapHrirInterpolator { *; }
-keep class com.upmixtrainer.dsp.SofaHrtfParser { *; }
-keep class com.upmixtrainer.dsp.BinauralAmbienceEffect { *; }
-keep class com.upmixtrainer.dsp.BinauralCentreEffect { *; }
-keep class com.upmixtrainer.dsp.BinauralSurroundDelayEffect { *; }

# ===============================
# App Specific: Training
# ===============================
-keep class com.upmixtrainer.training.CategoryRegistry { *; }
-keep class com.upmixtrainer.training.Exercise { *; }
-keep class com.upmixtrainer.training.Question { *; }
-keep class com.upmixtrainer.training.QuestionPresentation { *; }
-keep class com.upmixtrainer.training.SessionConfig { *; }
-keep class com.upmixtrainer.training.SessionPlan { *; }
-keep class com.upmixtrainer.training.FocusPlan { *; }
-keep class com.upmixtrainer.training.TrainingSessionController { *; }
-keep class com.upmixtrainer.training.MaterialReference { *; }
-keep class com.upmixtrainer.training.MaterialPool { *; }

# ===============================
# App Specific: Media
# ===============================
-keep class com.upmixtrainer.media.MaterialCatalog { *; }
-keep class com.upmixtrainer.media.BuiltInTrackProvider { *; }
-keep class com.upmixtrainer.media.BuiltInTrackSelectionStore { *; }
-keep class com.upmixtrainer.app.media.CsvExporter { *; }
-keep class com.upmixtrainer.app.media.AudioFileDecoder { *; }
-keep class com.upmixtrainer.app.media.LocalFileProvider { *; }

# ===============================
# UI Components (Compose)
# ===============================
-keep class com.upmixtrainer.app.ui.** { *; }
-keep class com.upmixtrainer.app.ui.components.** { *; }
-keep class com.upmixtrainer.app.ui.screens.** { *; }
-keep class com.upmixtrainer.app.ui.theme.** { *; }

# Keep ViewModels
-keep class com.upmixtrainer.app.ui.screens.TrainingViewModel { *; }
-keep class com.upmixtrainer.app.ui.screens.StartScreen { *; }
-keep class com.upmixtrainer.app.ui.screens.PreferencesScreen { *; }
-keep class com.upmixtrainer.app.ui.screens.ProgressScreen { *; }
-keep class com.upmixtrainer.app.ui.screens.ManualScreen { *; }

# ===============================
# OkHttp / Okio (if used)
# ===============================
-dontwarn okhttp3.**
-dontwarn okio.**

# ===============================
# General: Prevent stripping of enums
# ===============================
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ===============================
# General: Keep Parcelable implementations
# ===============================
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# ===============================
# General: Keep Serializable
# ===============================
-keep class * implements java.io.Serializable { *; }

# ===============================
# General: Keep annotation processors
# ===============================
-keep @interface * { *; }

# ===============================
# Optimization: Allow shrinking but keep debugging info
# ===============================
-keepattributes SourceFile,LineNumberTable,LocalVariableTable,LocalVariableTypeTable
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes EnclosingMethod
-keepattributes InnerClasses

# ===============================
# Don't warn about missing classes (common with optional deps)
# ===============================
-dontwarn kotlinx.coroutines.debug.**
-dontwarn kotlin.jvm.internal.**
-dontwarn java.lang.invoke.**