# Preserve line numbers and source file names for readable local crash traces
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Keep kotlinx.serialization classes and generated serializers (Navigation routes & BackupPayload)
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
    @kotlinx.serialization.Serializable <methods>;
}
-keep,includedescriptorclasses class de.lunacycle.app.navigation.**$$serializer { *; }
-keepclassmembers class de.lunacycle.app.navigation.** {
    *** Companion;
}
-keep,includedescriptorclasses class de.lunacycle.core.domain.backup.**$$serializer { *; }
-keepclassmembers class de.lunacycle.core.domain.backup.** {
    *** Companion;
}
-keep,includedescriptorclasses class de.lunacycle.core.domain.model.**$$serializer { *; }
-keepclassmembers class de.lunacycle.core.domain.model.** {
    *** Companion;
}

# Keep WorkManager worker constructors (invoked via reflection by WorkManager)
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Room database/DAO generated implementations if accessed reflectively
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
