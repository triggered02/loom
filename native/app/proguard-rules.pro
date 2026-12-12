# Keep Markwon / reflection-heavy bits if minification is ever enabled.
-keep class io.noties.markwon.** { *; }
-keep class org.commonmark.** { *; }
-dontwarn org.commonmark.**
