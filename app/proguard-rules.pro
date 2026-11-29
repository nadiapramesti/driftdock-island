# Services and receivers are referenced from the manifest; AGP keeps them automatically.
-keepattributes SourceFile,LineNumberTable

# Glance creates widget action callbacks by class name.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
-keep class com.nadiapramesti.driftdockisland.widget.** { *; }
