# Keep AndroidManifest components cleanly (AGP also generates rules automatically)
-keep public class vn.licham.widget.MainActivity
-keep public class vn.licham.widget.Widget2x1
-keep public class vn.licham.widget.Widget4x1
-keep public class vn.licham.widget.Widget4x2
-keep public class vn.licham.widget.Widget4x3
-keep public class vn.licham.widget.ReminderReceiver
-keep public class vn.licham.widget.BootReceiver
-keep public class vn.licham.widget.InternalRefreshReceiver

# Keep resources looked up dynamically via Resources.getIdentifier in Renderer/Fx
-keepclassmembers class vn.licham.widget.R$id {
    public static <fields>;
}
-keepclassmembers class vn.licham.widget.R$drawable {
    public static <fields>;
}

# Remove verbose logging in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
