-keep public class com.example.coloros17icon.ui.MainActivity
-keep public class com.example.coloros17icon.ui.GlassWidgetConfigActivity
-keep public class com.example.coloros17icon.core.apply.LaunchTrampolineActivity
-keep public class com.example.coloros17icon.core.apply.GlassIconWidgetProvider
-keep public class com.example.coloros17icon.core.apply.GlassFolderWidgetProvider
-keep public class com.example.coloros17icon.core.apply.GlassSlateWidgetProvider
-keep public class com.example.coloros17icon.core.apply.GlassNotificationListener
-keep public class com.example.coloros17icon.core.apps.NewAppInstallReceiver
-keep public class com.example.coloros17icon.ui.preview.IconPreviewCanvasView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}
-keepclasseswithmembers class * extends android.view.View {
    public <init>(android.content.Context, android.util.AttributeSet);
}
