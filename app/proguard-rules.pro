# Keep application-specific R8 rules here only when runtime reflection requires them.
# The current app uses direct references for its Termux and Compose entry points.

# Keep the Termux renderer field used by the PTY system-font verification.
-keepclassmembers class com.termux.view.TerminalRenderer {
    android.graphics.Typeface mTypeface;
    android.graphics.Paint mTextPaint;
}
