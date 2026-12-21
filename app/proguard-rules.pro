# Keep data models and ViewModel constructors for R8 release optimization
-keep class com.signalmonitor.app.model.** { *; }
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
