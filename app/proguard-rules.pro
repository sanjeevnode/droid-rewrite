# Rewrite uses org.json and HttpURLConnection only; no reflection-based serialization.
# Keep line numbers out of release builds' stack traces shown to nobody; no extra rules needed.
-dontwarn org.jetbrains.annotations.**
