# Keep AndroidManifest components cleanly
-keep public class vn.licham.widget.MainActivity
-keep public class vn.licham.widget.Widget2x1
-keep public class vn.licham.widget.Widget4x1
-keep public class vn.licham.widget.Widget4x2
-keep public class vn.licham.widget.Widget4x3
-keep public class vn.licham.widget.WidgetLock
-keep public class vn.licham.widget.ReminderReceiver
-keep public class vn.licham.widget.BootReceiver
-keep public class vn.licham.widget.InternalRefreshReceiver
-keep public class vn.licham.widget.DailyTickReceiver

# Remove verbose logging in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
