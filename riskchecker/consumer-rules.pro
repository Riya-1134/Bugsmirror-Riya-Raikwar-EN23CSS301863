# Rules that travel inside the AAR and are applied when the HOST app runs R8 (minify).
# Keep the library's public classes and their public members so host code can still call them
# and so data-class property names stay readable.
-keep public class com.example.riskchecker.* {
    public *;
}
